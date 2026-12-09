// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Reads image addresses from the MediaStore. Queries are blocking; call them off the main thread.
 * With partial photo access the MediaStore returns only the photos the user selected, so nothing
 * here needs to know about it.
 */
class MediaStorePhotos(context: Context) : PhotoIndex {

    private val resolver: ContentResolver = context.contentResolver

    override fun recent(limit: Int): List<String> =
        query(selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?", args = arrayOf("$CAMERA_PATH%"), limit = limit)
            .map { it.uri }

    override fun inFolder(bucketId: Long, limit: Int): List<String> =
        query(selection = "${MediaStore.Images.Media.BUCKET_ID} = ?", args = arrayOf(bucketId.toString()), limit = limit)
            .map { it.uri }

    /** Every photo folder with a cover and a count, newest first. */
    fun folders(): List<PhotoFolder> = groupFolders(query(selection = null, args = null, limit = null))

    /**
     * Emits once per change of the device's images (a photo taken, deleted or scanned in). The
     * observer is registered only while the flow is collected, so nothing runs when nobody listens.
     * Changes often come in bursts; debounce the result.
     */
    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(IMAGES, true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    /** The images matching [selection] and [args], newest first, at most [limit] if given. */
    private fun query(selection: String?, args: Array<String>?, limit: Int?): List<PhotoRow> {
        val extras = Bundle().apply {
            selection?.let { putString(ContentResolver.QUERY_ARG_SQL_SELECTION, it) }
            args?.let { putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, it) }
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.Images.Media.DATE_ADDED))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            limit?.let { putInt(ContentResolver.QUERY_ARG_LIMIT, it) }
        }
        // A denied permission or a vanished provider means no photos, not a crash.
        return runCatching {
            resolver.query(IMAGES, PROJECTION, extras, null)?.use { cursor ->
                val rows = ArrayList<PhotoRow>()
                val id = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val bucketId = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
                val bucketName = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    rows += PhotoRow(
                        bucketId = cursor.getLong(bucketId),
                        bucketName = cursor.getString(bucketName).orEmpty(),
                        uri = ContentUris.withAppendedId(IMAGES, cursor.getLong(id)).toString(),
                    )
                }
                rows
            }.orEmpty()
        }.getOrDefault(emptyList())
    }

    private companion object {
        /** Where the camera stores photos. */
        const val CAMERA_PATH = "DCIM/"

        val IMAGES = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

        val PROJECTION = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
        )
    }
}
