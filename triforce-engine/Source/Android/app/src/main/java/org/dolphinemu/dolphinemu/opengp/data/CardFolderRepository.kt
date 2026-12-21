package org.dolphinemu.dolphinemu.opengp.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.dolphinemu.dolphinemu.opengp.model.MarioCardInfo
import org.dolphinemu.dolphinemu.utils.DirectoryInitialization
import org.json.JSONObject
import java.io.File
import java.util.zip.CRC32

class CardFolderRepository(private val context: Context) {
    private val trackSize = 69
    private val trackCount = 3
    private val totalCardBytes = trackSize * trackCount

    companion object {
        // Process-wide lock so MainActivity and EmulationActivity never race on tricard_*.bin
        private val slotLock = Any()
        private const val SLOT_STATE_FILE = ".slot_state"
    }

    private data class SlotState(
        val owner: String = "",
        val syncedAtMs: Long = 0L,
        val syncedCrc32: Long = -1L,
        val waitingForCreate: Boolean = false
    )

    private fun crc32Of(bytes: ByteArray): Long =
        CRC32().apply { update(bytes) }.value

    private fun userRoot(): File =
        if (DirectoryInitialization.areDolphinDirectoriesReady()) {
            File(DirectoryInitialization.getUserDirectory())
        } else {
            DirectoryInitialization.getUserDirectoryPath(context) ?: context.filesDir
        }

    private fun rootBase(): File = File(userRoot(), "Triforce")

    private fun gcBase(): File = File(userRoot(), "GC")

    private fun folderFor(gameId: String): File =
        File(rootBase(), "cards/$gameId").apply { mkdirs() }

    private fun slotStateFile(gameId: String): File =
        File(folderFor(gameId), SLOT_STATE_FILE)

    private fun readSlotState(gameId: String): SlotState {
        val file = slotStateFile(gameId)
        if (!file.isFile) return SlotState()
        return runCatching {
            val obj = JSONObject(file.readText())
            SlotState(
                owner = obj.optString("owner", ""),
                syncedAtMs = obj.optLong("syncedAtMs", 0L),
                syncedCrc32 = if (obj.has("syncedCrc32")) obj.optLong("syncedCrc32", -1L) else -1L,
                waitingForCreate = obj.optBoolean("waitingForCreate", false)
            )
        }.getOrDefault(SlotState())
    }

    private fun writeSlotState(gameId: String, state: SlotState) {
        runCatching {
            val obj = JSONObject().apply {
                put("owner", state.owner)
                put("syncedAtMs", state.syncedAtMs)
                put("syncedCrc32", state.syncedCrc32)
                put("waitingForCreate", state.waitingForCreate)
            }
            slotStateFile(gameId).writeText(obj.toString())
        }
    }

    private fun triforceIdsForGame(gameId: String): List<String> = when (gameId.uppercase()) {
        "GGPE02", "GNLE82" -> listOf("GNLE82", "GGPE02")
        "GGPE01" -> listOf("GGPE01")
        else -> listOf(gameId)
    }

    private fun newestDolphinCardFile(gameId: String): File? {
        val triforceDir = rootBase()
        return triforceIdsForGame(gameId)
            .map { File(triforceDir, "tricard_$it.bin") }
            .filter { it.isFile && it.length() > 0L }
            .maxByOrNull { it.lastModified() }
    }

    private fun deleteDolphinSlotFiles(gameId: String) {
        val triforceDir = rootBase()
        val gcDir = gcBase()
        triforceIdsForGame(gameId).forEach { id ->
            File(triforceDir, "tricard_$id.bin").takeIf { it.exists() }?.delete()
            File(gcDir, "tricard_$id.bin").takeIf { it.exists() }?.delete()
        }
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

    private fun unusedNameBlocking(gameId: String): String {
        val dir = folderFor(gameId)
        var index = 1
        while (File(dir, "Card $index.bin").exists()) {
            index++
        }
        return "Card $index"
    }

    fun currentSlotOwner(gameId: String): String = synchronized(slotLock) {
        readSlotState(gameId).owner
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
        synchronized(slotLock) { unusedNameBlocking(gameId) }
    }

    suspend fun dispenseCardFile(
        gameId: String,
        name: String,
        playerTag: String = "OPENGP",
        overwrite: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        synchronized(slotLock) {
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
    }

    /**
     * Saves Dolphin's tricard_<id>.bin back ONLY to the recorded slot owner in `.slot_state`.
     * Never writes Card 2's bytes into Card 1 when the user switches cards.
     * If the game created a new card while starting from "No card" (owner == ""), auto-saves
     * it under an unused name and returns that new card's name.
     */
    fun syncSlotBackToOwnerBlocking(gameId: String): String? = synchronized(slotLock) {
        val state = readSlotState(gameId)
        val newest = newestDolphinCardFile(gameId) ?: return@synchronized null
        val newestTime = newest.lastModified()
        val bytes = runCatching { newest.readBytes() }.getOrNull() ?: return@synchronized null
        if (bytes.isEmpty()) return@synchronized null
        val newestCrc = crc32Of(bytes)
        val unchangedByTimeAndCrc = newestTime <= state.syncedAtMs &&
            state.syncedCrc32 >= 0L &&
            newestCrc == state.syncedCrc32
        if (unchangedByTimeAndCrc && !state.waitingForCreate) {
            return@synchronized null
        }

        return@synchronized if (state.owner.isNotBlank() && validName(state.owner)) {
            val target = File(folderFor(gameId), "${state.owner}.bin")
            val wrote = runCatching { target.writeBytes(bytes) }.isSuccess
            if (wrote) {
                writeSlotState(
                    gameId,
                    SlotState(
                        owner = state.owner,
                        syncedAtMs = newestTime,
                        syncedCrc32 = newestCrc,
                        waitingForCreate = false
                    )
                )
                if (state.waitingForCreate) state.owner else null
            } else {
                null
            }
        } else {
            // Game created a brand new card while starting from "No card" -> auto-save it
            val autoName = unusedNameBlocking(gameId)
            val target = File(folderFor(gameId), "$autoName.bin")
            val wrote = runCatching { target.writeBytes(bytes) }.isSuccess
            if (wrote) {
                writeSlotState(
                    gameId,
                    SlotState(
                        owner = autoName,
                        syncedAtMs = newestTime,
                        syncedCrc32 = newestCrc,
                        waitingForCreate = false
                    )
                )
                autoName
            } else {
                null
            }
        }
    }

    suspend fun syncSlotBackToOwner(gameId: String): String? =
        withContext(Dispatchers.IO) { syncSlotBackToOwnerBlocking(gameId) }

    /**
     * Atomically:
     * 1. Flushes any updated Dolphin tricard_*.bin back to its TRUE old owner (or auto-saves if from "No card").
     * 2. Loads `newHeldName.bin` into Dolphin's slot (or clears the slot if blank or waiting for in-game creation).
     * 3. Records `.slot_state` with the exact new owner and write timestamp.
     *
     * Returns an auto-saved card name if flushing the old slot created a new card from "No card".
     */
    fun switchActiveCardBlocking(
        gameId: String,
        newHeldName: String,
        allowSyncOldBack: Boolean = true
    ): String? = synchronized(slotLock) {
        val autoSaved = if (allowSyncOldBack) syncSlotBackToOwnerBlocking(gameId) else null

        if (newHeldName.isBlank() || !validName(newHeldName)) {
            deleteDolphinSlotFiles(gameId)
            writeSlotState(gameId, SlotState(owner = "", syncedAtMs = 0L, waitingForCreate = false))
            return@synchronized autoSaved
        }

        val source = File(folderFor(gameId), "$newHeldName.bin")
        if (!source.isFile) {
            // Blank uncreated card slot: clear tricard_*.bin so the game offers "Create Magnetic Card"
            // and tag owner = newHeldName so the newly written file saves straight into newHeldName.bin.
            deleteDolphinSlotFiles(gameId)
            writeSlotState(gameId, SlotState(owner = newHeldName, syncedAtMs = 0L, waitingForCreate = true))
            return@synchronized autoSaved
        }

        val bytes = runCatching { source.readBytes() }.getOrNull() ?: return@synchronized autoSaved
        val triforceDir = rootBase().apply { mkdirs() }
        val gcDir = gcBase()
        var maxWrittenTime = 0L
        triforceIdsForGame(gameId).forEach { id ->
            val target = File(triforceDir, "tricard_$id.bin")
            runCatching {
                target.writeBytes(bytes)
                if (target.lastModified() > maxWrittenTime) {
                    maxWrittenTime = target.lastModified()
                }
            }
            File(gcDir, "tricard_$id.bin").takeIf { it.exists() }?.delete()
        }
        writeSlotState(
            gameId,
            SlotState(
                owner = newHeldName,
                syncedAtMs = maxWrittenTime,
                syncedCrc32 = crc32Of(bytes),
                waitingForCreate = false
            )
        )
        autoSaved
    }

    suspend fun switchActiveCard(
        gameId: String,
        newHeldName: String,
        allowSyncOldBack: Boolean = true
    ): String? = withContext(Dispatchers.IO) {
        switchActiveCardBlocking(gameId, newHeldName, allowSyncOldBack)
    }

    suspend fun renameCard(gameId: String, oldName: String, newName: String): Boolean =
        withContext(Dispatchers.IO) {
            synchronized(slotLock) {
                if (!validName(oldName) || !validName(newName) || oldName == newName) return@withContext false
                val dir = folderFor(gameId)
                val src = File(dir, "$oldName.bin")
                val dst = File(dir, "$newName.bin")
                if (!src.exists() || dst.exists()) return@withContext false
                val renamed = src.renameTo(dst)
                if (renamed) {
                    val state = readSlotState(gameId)
                    if (state.owner == oldName) {
                        writeSlotState(gameId, state.copy(owner = newName))
                    }
                }
                renamed
            }
        }

    suspend fun deleteCard(
        gameId: String,
        name: String,
        alsoRemoveDolphinSlot: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        synchronized(slotLock) {
            if (!validName(name)) return@withContext false
            val file = File(folderFor(gameId), "$name.bin")
            val deleted = !file.exists() || file.delete()
            val state = readSlotState(gameId)
            if (alsoRemoveDolphinSlot || state.owner == name) {
                deleteDolphinSlotFiles(gameId)
                writeSlotState(gameId, SlotState(owner = "", syncedAtMs = 0L, waitingForCreate = false))
            }
            deleted
        }
    }

    suspend fun importCard(gameId: String, uri: Uri, preferredName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read selected card file.")
                if (bytes.isEmpty() || bytes.size > 4096) {
                    error("Invalid Mario Card file size (${bytes.size} bytes).")
                }
                synchronized(slotLock) {
                    // Preserve any unsaved progress in the previous Dolphin slot before importing
                    syncSlotBackToOwnerBlocking(gameId)
                    val realDisplayName = resolveDisplayName(uri, preferredName)
                    val cleanBase = realDisplayName.substringBeforeLast('.').trim().ifBlank { unusedNameBlocking(gameId) }
                    val finalName = if (validName(cleanBase) && !File(folderFor(gameId), "$cleanBase.bin").exists()) {
                        cleanBase
                    } else {
                        unusedNameBlocking(gameId)
                    }
                    File(folderFor(gameId), "$finalName.bin").writeBytes(bytes)
                    finalName
                }
            }
        }

    suspend fun exportCard(gameId: String, name: String, destinationUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!validName(name)) error("Invalid card name \"$name\".")
                synchronized(slotLock) {
                    syncSlotBackToOwnerBlocking(gameId)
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
