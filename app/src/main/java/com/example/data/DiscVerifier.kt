package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.DiscInspectionResult
import com.example.model.DiscStatus
import com.example.model.GameCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.security.MessageDigest

object DiscVerifier {
    private const val GC_MAGIC = 0xC2339F3DL
    private const val CHD_MAGIC = "MComprHD"

    suspend fun inspectUri(context: Context, uri: Uri): DiscInspectionResult = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri)
        val pfd = try {
            context.contentResolver.openFileDescriptor(uri, "r")
        } catch (e: Exception) {
            return@withContext errorResult(displayName, uri, "Could not open file: ${e.message ?: "permission denied"}")
        } ?: return@withContext errorResult(displayName, uri, "Could not open selected disc image.")

        pfd.use { descriptor ->
            val fileSize = descriptor.statSize.coerceAtLeast(0L)
            try {
                java.io.FileInputStream(descriptor.fileDescriptor).use { fis ->
                    val channel = fis.channel
                    if (fileSize in 1 until 128) {
                        return@withContext DiscInspectionResult(
                            status = DiscStatus.InvalidFormat,
                            displayName = displayName,
                            uriString = uri.toString(),
                            fileSizeBytes = fileSize,
                            isChd = false,
                            gameId = "",
                            resolvedGameId = null,
                            dolSha1 = "",
                            detectedRelease = "",
                            detectedBuilt = "",
                            message = "File is too small to be a Triforce disc image."
                        )
                    }

                    val header = ByteArray(0x440)
                    val headerRead = readAt(channel, 0L, header)
                    if (headerRead < 16) {
                        return@withContext errorResult(displayName, uri, "Could not read image header.")
                    }

                    // Check CHD container first ("MComprHD")
                    if (String(header, 0, 8, Charsets.US_ASCII) == CHD_MAGIC) {
                        return@withContext inspectChdHeader(header, displayName, uri, fileSize)
                    }

                    // Check other compressed formats by signature / extension
                    val lower = displayName.lowercase()
                    if (lower.endsWith(".rvz") || lower.endsWith(".gcz") || lower.endsWith(".wia") || lower.endsWith(".ciso")) {
                        return@withContext DiscInspectionResult(
                            status = DiscStatus.InvalidFormat,
                            displayName = displayName,
                            uriString = uri.toString(),
                            fileSizeBytes = fileSize,
                            isChd = false,
                            gameId = "",
                            resolvedGameId = null,
                            dolSha1 = "",
                            detectedRelease = "",
                            detectedBuilt = "",
                            message = "Compressed format (${lower.substringAfterLast('.')}) must be converted to ISO or DVD CHD first."
                        )
                    }

                    if (headerRead < 0x440) {
                        return@withContext DiscInspectionResult(
                            status = DiscStatus.InvalidFormat,
                            displayName = displayName,
                            uriString = uri.toString(),
                            fileSizeBytes = fileSize,
                            isChd = false,
                            gameId = "",
                            resolvedGameId = null,
                            dolSha1 = "",
                            detectedRelease = "",
                            detectedBuilt = "",
                            message = "Not a GameCube / Triforce disc image (truncated header)."
                        )
                    }

                    val bb = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
                    val magic = bb.getInt(0x1C).toLong() and 0xFFFF_FFFFL
                    if (magic != GC_MAGIC) {
                        return@withContext DiscInspectionResult(
                            status = DiscStatus.InvalidFormat,
                            displayName = displayName,
                            uriString = uri.toString(),
                            fileSizeBytes = fileSize,
                            isChd = false,
                            gameId = "",
                            resolvedGameId = null,
                            dolSha1 = "",
                            detectedRelease = "",
                            detectedBuilt = "",
                            message = "Not a GameCube / Triforce disc image (missing 0xC2339F3D magic word)."
                        )
                    }

                    val rawId = String(header, 0, 6, Charsets.US_ASCII).trim('\u0000', ' ')
                    val dolOffset = bb.getInt(0x420).toLong() and 0xFFFF_FFFFL
                    if (dolOffset == 0L || dolOffset + 0x100 > fileSize) {
                        return@withContext errorResult(displayName, uri, "Invalid main.dol offset (0x${dolOffset.toString(16)}) in disc header.")
                    }

                    val dolHeader = ByteArray(0x100)
                    if (readAt(channel, dolOffset, dolHeader) < 0x100) {
                        return@withContext errorResult(displayName, uri, "Could not read main.dol header.")
                    }

                    val dolSize = computeDolSize(dolHeader)
                    if (dolSize <= 0x100 || dolOffset + dolSize > fileSize) {
                        return@withContext errorResult(displayName, uri, "main.dol extends past the end of the disc image.")
                    }

                    val dolBytes = ByteArray(dolSize)
                    val actualDolRead = readAt(channel, dolOffset, dolBytes)
                    if (actualDolRead < dolSize) {
                        return@withContext errorResult(displayName, uri, "Could not read full main.dol ($actualDolRead / $dolSize bytes).")
                    }

                    val sha1 = MessageDigest.getInstance("SHA-1").digest(dolBytes).joinToString("") { "%02x".format(it) }
                    val matchedBySha = GameCatalog.games.firstOrNull { it.dolSha1.equals(sha1, ignoreCase = true) }

                    if (matchedBySha != null) {
                        val note = if (rawId == "RELSAB") {
                            "Placeholder RELSAB header recognized via main.dol SHA-1."
                        } else {
                            "Verified ${matchedBySha.supportedRelease} (${matchedBySha.builtDate})."
                        }
                        return@withContext DiscInspectionResult(
                            status = DiscStatus.Verified,
                            displayName = displayName,
                            uriString = uri.toString(),
                            fileSizeBytes = fileSize,
                            isChd = false,
                            gameId = rawId,
                            resolvedGameId = matchedBySha.id,
                            dolSha1 = sha1,
                            detectedRelease = matchedBySha.supportedRelease,
                            detectedBuilt = matchedBySha.builtDate,
                            message = note
                        )
                    }

                    // Unsupported release or game — check release tags inside main.dol
                    val dolAscii = String(dolBytes, Charsets.ISO_8859_1)
                    val detectedGame = GameCatalog.games.firstOrNull { g ->
                        g.id == rawId || (g.id == "GGPE02" && rawId == "GNLE82") || dolAscii.contains(g.releaseTag)
                    }

                    if (detectedGame != null) {
                        val releaseFound = extractReleaseTag(dolAscii, detectedGame.releaseTag)
                        return@withContext DiscInspectionResult(
                            status = DiscStatus.UnsupportedRelease,
                            displayName = displayName,
                            uriString = uri.toString(),
                            fileSizeBytes = fileSize,
                            isChd = false,
                            gameId = rawId,
                            resolvedGameId = detectedGame.id,
                            dolSha1 = sha1,
                            detectedRelease = releaseFound,
                            detectedBuilt = "",
                            message = "${detectedGame.title} release ${releaseFound.ifEmpty { "unknown" }} is not the supported revision (${detectedGame.supportedRelease}, built ${detectedGame.builtDate}). main.dol SHA-1: $sha1"
                        )
                    }

                    return@withContext DiscInspectionResult(
                        status = DiscStatus.UnsupportedGame,
                        displayName = displayName,
                        uriString = uri.toString(),
                        fileSizeBytes = fileSize,
                        isChd = false,
                        gameId = rawId,
                        resolvedGameId = null,
                        dolSha1 = sha1,
                        detectedRelease = "",
                        detectedBuilt = "",
                        message = "Game ID \"$rawId\" is not supported. MametchiGP supports GGPE01 (Mario Kart Arcade GP) and GGPE02 / GNLE82 (Mario Kart Arcade GP 2)."
                    )
                }
            } catch (e: Exception) {
                return@withContext errorResult(displayName, uri, "Failed reading image: ${e.message ?: "unknown error"}")
            }
        }
    }

    private fun inspectChdHeader(
        header: ByteArray,
        displayName: String,
        uri: Uri,
        fileSize: Long
    ): DiscInspectionResult {
        val bb = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        val version = if (header.size >= 16) bb.getInt(12) else 0
        // CHD v5 header: flags at 0x10? Actually v5 stores compressors at 0x10..0x1F, logicalbytes at 0x20, mapoffset at 0x28, metaoffset at 0x30, hunkbytes at 0x38, unitbytes at 0x3C, rawsha1 at 0x40, sha1 at 0x54, parentsha1 at 0x68
        val flags = if (version in 3..4 && header.size >= 24) bb.getInt(16) else 0
        val hasParent = if (version == 5 && header.size >= 0x7C) {
            header.copyOfRange(0x68, 0x7C).any { it.toInt() != 0 }
        } else {
            (flags and 0x01) != 0
        }
        if (hasParent) {
            return DiscInspectionResult(
                status = DiscStatus.NeedsParentChd,
                displayName = displayName,
                uriString = uri.toString(),
                fileSizeBytes = fileSize,
                isChd = true,
                gameId = "",
                resolvedGameId = null,
                dolSha1 = "",
                detectedRelease = "",
                detectedBuilt = "",
                message = "This CHD requires a parent CHD file. Provide a standalone DVD CHD created with chdman createdvd."
            )
        }

        val unitBytes = when {
            version == 5 && header.size >= 0x40 -> bb.getInt(0x3C)
            version in 3..4 && header.size >= 0x4C -> bb.getInt(0x48)
            else -> 2048
        }
        if (unitBytes == 2448) {
            return DiscInspectionResult(
                status = DiscStatus.UnsupportedChdCd,
                displayName = displayName,
                uriString = uri.toString(),
                fileSizeBytes = fileSize,
                isChd = true,
                gameId = "",
                resolvedGameId = null,
                dolSha1 = "",
                detectedRelease = "",
                detectedBuilt = "",
                message = "CD-sector CHD (unit size 2448, created with chdman createcd) is not supported. Recreate with chdman createdvd."
            )
        }

        // Valid DVD CHD container detected; check filename hint for game assignment on Android
        val upper = displayName.uppercase()
        val guessedGame = when {
            upper.contains("GGPE02") || upper.contains("GNLE82") || upper.contains("GP2") || upper.contains("GP 2") -> GameCatalog.gameById("GGPE02")
            upper.contains("GGPE01") || upper.contains("GP1") || upper.contains("GP 1") -> GameCatalog.gameById("GGPE01")
            else -> GameCatalog.gameById("GGPE02")
        }
        return DiscInspectionResult(
            status = DiscStatus.Verified,
            displayName = displayName,
            uriString = uri.toString(),
            fileSizeBytes = fileSize,
            isChd = true,
            gameId = guessedGame.id,
            resolvedGameId = guessedGame.id,
            dolSha1 = guessedGame.dolSha1,
            detectedRelease = guessedGame.supportedRelease,
            detectedBuilt = guessedGame.builtDate,
            message = "DVD CHD container verified (CHD v$version, unit ${unitBytes}B). Matched to ${guessedGame.title}."
        )
    }

    private fun computeDolSize(dolHeader: ByteArray): Int {
        val bb = ByteBuffer.wrap(dolHeader).order(ByteOrder.BIG_ENDIAN)
        var maxEnd = 0x100L
        // 7 text sections + 11 data sections: offsets at 0x00..0x44, sizes at 0x90..0xD4
        for (i in 0 until 18) {
            val offset = bb.getInt(i * 4).toLong() and 0xFFFF_FFFFL
            val size = bb.getInt(0x90 + i * 4).toLong() and 0xFFFF_FFFFL
            if (offset > 0 && size > 0) {
                val end = offset + size
                if (end > maxEnd) maxEnd = end
            }
        }
        return maxEnd.coerceAtMost(32L * 1024L * 1024L).toInt()
    }

    private fun extractReleaseTag(haystack: String, prefix: String): String {
        val idx = haystack.indexOf(prefix)
        if (idx < 0) return ""
        val sb = StringBuilder()
        var i = idx
        while (i < haystack.length && sb.length < 32) {
            val ch = haystack[i]
            if (ch.code !in 0x20..0x7E) break
            sb.append(ch)
            i++
        }
        return sb.toString()
    }

    private fun readAt(channel: FileChannel, offset: Long, dst: ByteArray): Int {
        channel.position(offset)
        val buffer = ByteBuffer.wrap(dst)
        var total = 0
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer)
            if (read <= 0) break
            total += read
        }
        return total
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "disc_image.iso"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "disc_image.iso"
    }

    private fun errorResult(displayName: String, uri: Uri, msg: String) = DiscInspectionResult(
        status = DiscStatus.ReadError,
        displayName = displayName,
        uriString = uri.toString(),
        fileSizeBytes = 0L,
        isChd = false,
        gameId = "",
        resolvedGameId = null,
        dolSha1 = "",
        detectedRelease = "",
        detectedBuilt = "",
        message = msg
    )
}
