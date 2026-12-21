package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.MarioCardInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class CardFolderRepository(private val context: Context) {
    private val trackSize = 69
    private val trackCount = 3
    private val totalCardBytes = trackSize * trackCount

    private fun folderFor(gameId: String): File =
        File(context.filesDir, "user/cards/$gameId").apply { mkdirs() }

    private fun resolveDisplayName(uri: Uri, fallback: String): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull()
        return queried?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun validName(name: String): Boolean {
        if (name.isBlank() || name == "." || name == "..") return false
        if (name.endsWith('.') || name.endsWith(' ')) return false
        return name.none { it == '/' || it == '\\' || it.code < 0x20 || it in "<>:\"|?*" }
    }

    fun cardExists(gameId: String, name: String): Boolean {
        if (!validName(name)) return false
        return File(folderFor(gameId), "$name.bin").isFile
    }

    suspend fun listCards(gameId: String, heldName: String, inserted: Boolean = false): List<MarioCardInfo> =
        withContext(Dispatchers.IO) {
            val dir = folderFor(gameId)
            val files = dir.listFiles { f -> f.isFile && f.extension.equals("bin", ignoreCase = true) }
                ?.sortedBy { it.nameWithoutExtension.lowercase() }
                ?: emptyList()

            val result = files.mapNotNull { file ->
                val name = file.nameWithoutExtension
                if (!validName(name)) return@mapNotNull null
                val bytes = runCatching { file.readBytes() }.getOrElse { ByteArray(0) }
                MarioCardInfo(
                    gameId = gameId,
                    name = name,
                    existsOnDisk = true,
                    sizeBytes = bytes.size.toLong(),
                    lastModifiedMs = file.lastModified(),
                    track1Preview = formatTrackPreview(bytes, 0),
                    track2Preview = formatTrackPreview(bytes, 1),
                    track3Preview = formatTrackPreview(bytes, 2),
                    inserted = inserted && name == heldName
                )
            }.toMutableList()

            if (heldName.isNotBlank() && validName(heldName) && result.none { it.name == heldName }) {
                result.add(
                    0,
                    MarioCardInfo(
                        gameId = gameId,
                        name = heldName,
                        existsOnDisk = false,
                        inserted = false
                    )
                )
            }
            result
        }

    suspend fun unusedName(gameId: String): String = withContext(Dispatchers.IO) {
        val dir = folderFor(gameId)
        var index = 1
        while (File(dir, "Card $index.bin").exists()) {
            index++
        }
        "Card $index"
    }

    suspend fun dispenseCardFile(
        gameId: String,
        name: String,
        playerTag: String = "OPENGP",
        overwrite: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (!validName(name)) return@withContext false
        val file = File(folderFor(gameId), "$name.bin")
        if (file.exists() && !overwrite) return@withContext true
        val data = ByteArray(totalCardBytes) { 0x20 }
        val tagBytes = "${gameId}_${playerTag.take(8)}".toByteArray(Charsets.US_ASCII)
        tagBytes.copyInto(data, destinationOffset = 0, endIndex = minOf(tagBytes.size, trackSize))
        val t2 = "CRP1231LR_OPEN_GP_CARD".toByteArray(Charsets.US_ASCII)
        t2.copyInto(data, destinationOffset = trackSize, endIndex = minOf(t2.size, trackSize))
        val t3 = "COINS:0000_RACES:0001".toByteArray(Charsets.US_ASCII)
        t3.copyInto(data, destinationOffset = trackSize * 2, endIndex = minOf(t3.size, trackSize))
        runCatching { file.writeBytes(data) }.isSuccess
    }

    suspend fun renameCard(gameId: String, oldName: String, newName: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!validName(oldName) || !validName(newName) || oldName == newName) return@withContext false
            val dir = folderFor(gameId)
            val src = File(dir, "$oldName.bin")
            val dst = File(dir, "$newName.bin")
            if (!src.exists() || dst.exists()) return@withContext false
            src.renameTo(dst)
        }

    suspend fun deleteCard(gameId: String, name: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!validName(name)) return@withContext false
            val file = File(folderFor(gameId), "$name.bin")
            !file.exists() || file.delete()
        }

    suspend fun importCard(gameId: String, uri: Uri, preferredName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read selected card file.")
                if (bytes.isEmpty() || bytes.size > 4096) {
                    error("Invalid Mario Card file size (${bytes.size} bytes).")
                }
                val realDisplayName = resolveDisplayName(uri, preferredName)
                val cleanBase = realDisplayName.substringBeforeLast('.').trim().ifBlank { unusedName(gameId) }
                val finalName = if (validName(cleanBase) && !File(folderFor(gameId), "$cleanBase.bin").exists()) {
                    cleanBase
                } else {
                    unusedName(gameId)
                }
                File(folderFor(gameId), "$finalName.bin").writeBytes(bytes)
                finalName
            }
        }

    suspend fun exportCard(gameId: String, name: String, destinationUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!validName(name)) error("Invalid card name \"$name\".")
                val file = File(folderFor(gameId), "$name.bin")
                if (!file.exists()) error("Card \"$name\" has not been saved yet.")
                val bytes = file.readBytes()
                if (bytes.isEmpty()) error("Card \"$name\" is empty.")
                val stream = runCatching {
                    context.contentResolver.openOutputStream(destinationUri, "wt")
                }.getOrNull() ?: context.contentResolver.openOutputStream(destinationUri)
                    ?: error("Could not open export destination.")
                stream.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                bytes.size
            }
        }

    private fun formatTrackPreview(bytes: ByteArray, trackIndex: Int): String {
        val start = trackIndex * trackSize
        if (bytes.size <= start) return "Empty"
        val end = minOf(bytes.size, start + trackSize)
        val ascii = StringBuilder()
        for (i in start until end) {
            val b = bytes[i].toInt() and 0xFF
            if (b in 0x20..0x7E) ascii.append(b.toChar()) else ascii.append('.')
        }
        return ascii.toString().trimEnd('.').trim().ifEmpty { "Binary (${end - start}B)" }
    }
}
