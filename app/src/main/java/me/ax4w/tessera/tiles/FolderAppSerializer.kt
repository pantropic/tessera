// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import me.ax4w.tessera.apps.AppKey

/**
 * How a [FolderApp] is written to disk. Folders held only apps at first, so the app has a field of its
 * own and a shortcut sits in another; exactly one of them is set. The other fields are [FolderApp]'s.
 *
 * @property app the app, or null for a pinned shortcut.
 * @property shortcut the pinned shortcut, or null for an app (also in layouts from before shortcuts).
 */
@Serializable
private data class StoredFolderApp(
    val app: AppKey? = null,
    val size: TileSize = TileSize.Medium,
    val photoSlideshow: Boolean? = null,
    val origin: GridOrigin? = null,
    val clockFace: Boolean? = null,
    val shortcut: TileKind.Shortcut? = null,
    val color: TileColorChoice? = null,
)

/**
 * Reads and writes a [FolderApp] as a [StoredFolderApp], so the rest of the app never sees a child that is
 * neither app nor shortcut.
 */
internal object FolderAppSerializer : KSerializer<FolderApp> {

    private val stored = StoredFolderApp.serializer()

    override val descriptor: SerialDescriptor = stored.descriptor

    override fun serialize(encoder: Encoder, value: FolderApp) = encoder.encodeSerializableValue(
        stored,
        StoredFolderApp(value.app, value.size, value.photoSlideshow, value.origin, value.clockFace, value.shortcut, value.color),
    )

    override fun deserialize(decoder: Decoder): FolderApp {
        val child = decoder.decodeSerializableValue(stored)
        val kind = child.shortcut ?: child.app?.let(TileKind::App) ?: throw SerializationException("Folder child without app or shortcut")
        return FolderApp(kind, child.size, child.photoSlideshow, child.origin, child.clockFace, child.color)
    }
}
