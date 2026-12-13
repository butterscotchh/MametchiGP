package org.dolphinemu.dolphinemu.opengp.model

data class MarioCardInfo(
    val gameId: String,
    val name: String,
    val existsOnDisk: Boolean,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val track1Preview: String = "",
    val track2Preview: String = "",
    val track3Preview: String = "",
    val inserted: Boolean = false
)

data class GhostRunInfo(
    val gameId: String,
    val fileName: String,
    val courseNumber: Int,
    val courseName: String,
    val characterName: String,
    val kartName: String,
    val timeMs: Long,
    val frameCount: Int,
    val lastModifiedMs: Long
) {
    val formattedTime: String
        get() = formatRaceTime(timeMs)
}

fun formatRaceTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val minutes = safe / 60_000L
    val seconds = (safe / 1_000L) % 60L
    val millis = safe % 1_000L
    return String.format(java.util.Locale.US, "%d'%02d\"%03d", minutes, seconds, millis)
}
