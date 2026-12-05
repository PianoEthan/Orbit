package com.qx.orbit.bili.util

private const val SCOPED_STORAGE_SDK = 29
private const val ALBUM_DIRECTORY = "Orbit"

/**
 * Describes how a downloaded image should be inserted into the system gallery.
 *
 * Kept free of Android framework types so the storage decisions can be unit tested.
 */
internal data class ImageSavePlan(
    val displayName: String,
    val mimeType: String,
    val relativePath: String?,
    val pending: Boolean,
    val needsLegacyPermission: Boolean,
)

/**
 * On scoped storage the album is addressed with a relative path and the entry stays
 * pending until the bytes are copied, so a failed download never shows up as an
 * empty image. Before Android 10 the legacy media store has neither column and the
 * caller must hold WRITE_EXTERNAL_STORAGE.
 */
internal fun imageSavePlan(
    displayName: String,
    mimeType: String,
    sdkInt: Int,
    picturesDirectory: String,
): ImageSavePlan {
    val scopedStorage = sdkInt >= SCOPED_STORAGE_SDK
    return ImageSavePlan(
        displayName = displayName,
        mimeType = mimeType,
        relativePath = if (scopedStorage) "$picturesDirectory/$ALBUM_DIRECTORY" else null,
        pending = scopedStorage,
        needsLegacyPermission = !scopedStorage,
    )
}

/** Whether the inserted entry has to be published by clearing IS_PENDING. */
internal fun imageSaveFinalizesPending(sdkInt: Int): Boolean = sdkInt >= SCOPED_STORAGE_SDK
