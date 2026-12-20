package org.dolphinemu.dolphinemu.opengp.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.dolphinemu.dolphinemu.opengp.model.MarioCardInfo
import org.dolphinemu.dolphinemu.utils.DirectoryInitialization
import java.io.File

class CardFolderRepository(private val context: Context) {
    private val trackSize = 69
    private val trackCount = 3
    private val totalCardBytes = trackSize * trackCount

    private fun userRoot(): File =
        if (DirectoryInitialization.areDolphinDirectoriesReady()) {
            File(DirectoryInitialization.getUserDirectory())
        } else {
            File(DirectoryInitialization.getUserDirectoryPath(context) ?: context.filesDir)
        }

    private fun rootBase(): File = File(userRoot(), "Triforce")

    private fun gcBase(): File = File(userRoot(), "GC")

    private fun folderFor(gameId: String): File =
        File(rootBase(), "cards/$gameId").apply { mkdirs() }

    private fun triforceIdsForGame(gameId: String): List<String> = when (gameId.uppercase()) {
        "GGPE02", "GNLE82" -> listOf("GNLE82", "GGPE02")
        "GGPE01" -> listOf("GGPE01")
        else -> listOf(gameId)
    }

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

    fun syncActiveCardToDolphinBlocking(gameId: String, heldName: String) {
        val triforceDir = rootBase().apply { mkdirs() }
        val gcDir = gcBase()
        val ids = triforceIdsForGame(gameId)
        val source = if (heldName.isNotBlank() && validName(heldName)) {
            File(folderFor(gameId), "$heldName.bin")
        } else {
            null
        }
        if (source == null || !source.isFile) {
            ids.forEach { id ->
                File(triforceDir, "tricard_$id.bin").takeIf { it.exists() }?.delete()
                File(gcDir, "tricard_$id.bin").takeIf { it.exists() }?.delete()
            }
            return
        }
        val bytes = runCatching { source.readBytes() }.getOrNull() ?: return
        ids.forEach { id ->
            runCatching {
                File(triforceDir, "tricard_$id.bin").writeBytes(bytes)
            }
            File(gcDir, "tricard_$id.bin").takeIf { it.exists() }?.delete()
        }
    }

    suspend fun syncActiveCardToDolphin(gameId: String, heldName: String) =
        withContext(Dispatchers.IO) {
            syncActiveCardToDolphinBlocking(gameId, heldName)
        }

    suspend fun syncCardBackFromDolphin(gameId: String, heldName: String) =
        withContext(Dispatchers.IO) {
            if (heldName.isBlank() || !validName(heldName)) return@withContext
            val target = File(folderFor(gameId), "$heldName.bin")
            val targetTime = if (target.exists()) target.lastModified() else 0L
            val triforceDir = rootBase()
            val newest = triforceIdsForGame(gameId)
                .map { File(triforceDir, "tricard_$it.bin") }
                .filter { it.isFile && it.length() > 0L }
                .maxByOrNull { it.lastModified() }
                ?: return@withContext
            if (newest.lastModified() > targetTime) {
                runCatching { target.writeBytes(newest.readBytes()) }
            }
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

    suspend fun deleteCard(
        gameId: String,
        name: String,
        alsoRemoveDolphinSlot: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (!validName(name)) return@withContext false
        val file = File(folderFor(gameId), "$name.bin")
        val deleted = !file.exists() || file.delete()
        if (alsoRemoveDolphinSlot) {
            syncActiveCardToDolphinBlocking(gameId, "")
        }
        deleted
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
                syncActiveCardToDolphinBlocking(gameId, finalName)
                finalName
            }
        }

    suspend fun exportCard(gameId: String, name: String, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(folderFor(gameId), "$name.bin")
                if (!file.exists()) error("Card \"$name\" has not been written yet.")
                val bytes = file.readBytes()
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    out.write(bytes)
                } ?: error("Could not open export destination.")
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
