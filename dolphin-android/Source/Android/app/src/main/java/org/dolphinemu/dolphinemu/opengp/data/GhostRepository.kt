package org.dolphinemu.dolphinemu.opengp.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.dolphinemu.dolphinemu.opengp.model.GameCatalog
import org.dolphinemu.dolphinemu.opengp.model.GhostRunInfo
import org.dolphinemu.dolphinemu.utils.DirectoryInitialization
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class GhostRepository(private val context: Context) {
    private val headerBytes = 32
    private val frameBytes = 16

    private fun rootBase(): File =
        if (DirectoryInitialization.areDolphinDirectoriesReady()) {
            File(DirectoryInitialization.getUserDirectory(), "Triforce")
        } else {
            File(DirectoryInitialization.getUserDirectoryPath(context) ?: context.filesDir, "Triforce")
        }

    private fun folderFor(gameId: String): File =
        File(rootBase(), "ghosts/$gameId").apply { mkdirs() }

    suspend fun listGhosts(gameId: String): List<GhostRunInfo> = withContext(Dispatchers.IO) {
        val dir = folderFor(gameId)
        val files = dir.listFiles { f -> f.isFile && f.extension.equals("bin", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
        files.mapNotNull { file -> parseGhostFile(gameId, file) }
    }

    suspend fun importGhost(gameId: String, uri: Uri, fileName: String): Result<GhostRunInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read ghost file.")
                if (bytes.size < headerBytes) {
                    error("Ghost file is too short (${bytes.size} bytes).")
                }
                val clean = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .let { if (it.endsWith(".bin", true)) it else "$it.bin" }
                val target = File(folderFor(gameId), clean)
                target.writeBytes(bytes)
                parseGhostFile(gameId, target) ?: error("Could not parse ghost header.")
            }
        }

    suspend fun exportGhost(gameId: String, fileName: String, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(folderFor(gameId), fileName)
                if (!file.exists()) error("Ghost file not found.")
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    out.write(file.readBytes())
                } ?: error("Could not open export destination.")
            }
        }

    suspend fun deleteGhost(gameId: String, fileName: String): Boolean = withContext(Dispatchers.IO) {
        val file = File(folderFor(gameId), fileName)
        !file.exists() || file.delete()
    }

    private fun parseGhostFile(gameId: String, file: File): GhostRunInfo? {
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (bytes.size < headerBytes) return null
        val bb = ByteBuffer.wrap(bytes, 0, headerBytes).order(ByteOrder.BIG_ENDIAN)
        val magic = String(bytes, 0, 4, Charsets.US_ASCII)
        val courseNumber: Int
        val charId: Int
        val timeMs: Long
        val frames: Int
        if (magic == "OPGP") {
            courseNumber = bb.getInt(4)
            charId = bb.getInt(8)
            timeMs = bb.getLong(16)
            frames = bb.getInt(24)
        } else {
            courseNumber = bb.getInt(0).coerceIn(0, 15)
            charId = bb.getInt(4).coerceIn(0, 12)
            timeMs = bb.getLong(12).coerceIn(10_000L, 600_000L)
            frames = (bytes.size - headerBytes) / frameBytes
        }
        val charName = GameCatalog.charactersForGame(gameId).getOrNull(charId)?.name ?: "Mario"
        return GhostRunInfo(
            gameId = gameId,
            fileName = file.name,
            courseNumber = courseNumber,
            courseName = GameCatalog.courseName(gameId, courseNumber),
            characterName = charName,
            kartName = "Standard",
            timeMs = timeMs,
            frameCount = frames,
            lastModifiedMs = file.lastModified()
        )
    }
}
