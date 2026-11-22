// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Where the photo slideshow takes its photos from.
 *
 * Stored as JSON (see [encode] and [decode]); each case has a stable [SerialName] because the name
 * is written to disk.
 */
@Serializable
sealed interface PhotoSource {

    /** The newest camera photos, those stored under `DCIM/`. The default. */
    @Serializable
    @SerialName("recent")
    data object Recent : PhotoSource

    /**
     * One photo folder (a MediaStore bucket) the user picked.
     *
     * @property bucketId the MediaStore bucket id.
     * @property name the folder's display name, shown in the settings.
     */
    @Serializable
    @SerialName("folder")
    data class Folder(val bucketId: Long, val name: String) : PhotoSource

    companion object {

        private val json = Json { ignoreUnknownKeys = true }

        /** [source] as the string kept in the settings. */
        fun encode(source: PhotoSource): String = json.encodeToString(serializer(), source)

        /** The source stored as [text]; [Recent] if it is missing, unknown (e.g. from a newer build) or damaged. */
        fun decode(text: String?): PhotoSource {
            if (text == null) return Recent
            return try {
                json.decodeFromString(serializer(), text)
            } catch (_: SerializationException) {
                Recent
            } catch (_: IllegalArgumentException) {
                Recent
            }
        }
    }
}
