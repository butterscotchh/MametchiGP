package org.dolphinemu.dolphinemu.opengp.model

enum class DiscStatus {
    Verified,
    UnsupportedRelease,
    UnsupportedGame,
    UnsupportedChdCd,
    NeedsParentChd,
    InvalidFormat,
    ReadError
}

data class DiscInspectionResult(
    val status: DiscStatus,
    val displayName: String,
    val uriString: String,
    val fileSizeBytes: Long,
    val isChd: Boolean,
    val gameId: String,
    val resolvedGameId: String?,
    val dolSha1: String,
    val detectedRelease: String,
    val detectedBuilt: String,
    val message: String,
    val verifiedAtEpochMs: Long = System.currentTimeMillis()
) {
    val isPlayable: Boolean get() = status == DiscStatus.Verified
}

data class RegisteredGameImage(
    val gameId: String,
    val displayName: String,
    val uriString: String,
    val fileSizeBytes: Long,
    val isChd: Boolean,
    val dolSha1: String,
    val verified: Boolean,
    val statusMessage: String,
    val updatedAtEpochMs: Long
)
