// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

/** How much of the device's photos Tessera may read. */
enum class PhotoAccess {
    /** No access. */
    None,

    /** Only the photos the user selected (Android 14 and newer); the MediaStore returns just those. */
    Partial,

    /** All photos. */
    Full,
}

/*
 * Permission names as plain strings: the constants of android.Manifest.permission need a newer API
 * level than the minimum, and these rules should not depend on the framework.
 */
private const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
private const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
private const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"

/** First API level with the granular media permissions. */
private const val TIRAMISU = 33

/** First API level with partial photo access. */
private const val UPSIDE_DOWN_CAKE = 34

/** The runtime permissions to ask for photo access on a device running API level [sdk]. */
fun photoPermissions(sdk: Int): Array<String> = when {
    sdk >= UPSIDE_DOWN_CAKE ->
        arrayOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED)
    sdk >= TIRAMISU -> arrayOf(READ_MEDIA_IMAGES)
    else -> arrayOf(READ_EXTERNAL_STORAGE)
}

/**
 * The access the permissions allow on API level [sdk].
 *
 * @param granted whether a permission is currently granted.
 */
fun photoAccess(sdk: Int, granted: (String) -> Boolean): PhotoAccess = when {
    sdk >= UPSIDE_DOWN_CAKE -> when {
        granted(READ_MEDIA_IMAGES) -> PhotoAccess.Full
        granted(READ_MEDIA_VISUAL_USER_SELECTED) -> PhotoAccess.Partial
        else -> PhotoAccess.None
    }
    photoPermissions(sdk).all(granted) -> PhotoAccess.Full
    else -> PhotoAccess.None
}
