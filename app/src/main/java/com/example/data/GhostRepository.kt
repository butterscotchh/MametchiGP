package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.GameCatalog
import com.example.model.GhostRunInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class GhostRepository(private val context: Context) {
    private val headerBytes = 32
    private val frameBytes = 16

    private fun folderFor(gameId: String): File =
        File(context.filesDir, "user/ghosts/$gameId").apply { mkdirs() }

    suspend fun listGhosts(gameId: String): List<GhostRunInfo> = withContext(Dispatchers.IO) {
        val dir = folderFor(gameId)
        val files = dir.listFiles { f -> f.isFile && f.extension.equals("bin", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
        files.mapNotNull { file -> parseGhostFile(gameId, file) }
    }

    suspend fun saveRecordedRun(
        gameId: String,
        courseNumber: Int,
        characterId: Int,
        timeMs: Long,
        frameCount: Int
    ): Result<GhostRunInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(folderFor(gameId), "course_${courseNumber}_best.bin")
            val existing = if (file.exists()) parseGhostFile(gameId, file) else null
            if (existing != null && existing.timeMs <= timeMs) {
                return@runCatching existing
            }
            val safeFrames = frameCount.coerceIn(60, 1800)
            val total = ByteArray(headerBytes + safeFrames * frameBytes)
            val bb = ByteBuffer.wrap(total).order(ByteOrder.BIG_ENDIAN)
            // 32-byte OpenGP ghost header: magic "OPGP" (4), course (4), character (4), kart (4), timeMs (8), frameCount (4), reserved (4)
            bb.put('O'.code.toByte())
            bb.put('P'.code.toByte())
            bb.put('G'.code.toByte())
            bb.put('P'.code.toByte())
            bb.putInt(courseNumber)
            bb.putInt(characterId)
            bb.putInt(0)
            bb.putLong(timeMs)
            bb.putInt(safeFrames)
            bb.putInt(0)
            // Write sample 16-byte input frames (steer, gas, brake floats + flags)
            for (f in 0 until safeFrames) {
                val base = headerBytes + f * frameBytes
                val fb = ByteBuffer.wrap(total, base, frameBytes).order(ByteOrder.BIG_ENDIAN)
                fb.putFloat(0f)
                fb.putFloat(1f)
                fb.putFloat(0f)
                fb.putInt(if (f > 180) 1 else 0)
            }
            file.writeBytes(total)
            parseGhostFile(gameId, file) ?: error("Failed to read written ghost.")
        }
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
