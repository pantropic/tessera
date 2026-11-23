// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.backup

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import me.ax4w.tessera.tiles.TileLayout
import me.ax4w.tessera.tiles.TileLayoutSerializer

/**
 * What a backup file holds: the start screen layout and every setting, plus where it came from.
 *
 * @property formatVersion version of the file format, see [BackupDocument.FORMAT_VERSION].
 * @property appVersion version name of the Tessera that wrote the file; for information only.
 * @property layout the tile layout exactly as the layout store persists it.
 * @property settings every settings entry, generic so settings added later need no change here.
 */
data class Backup(
    val formatVersion: Int,
    val appVersion: String,
    val layout: TileLayout,
    val settings: List<BackupSetting>,
)

/** The result of reading a backup file; nothing is applied until this is a [Readable]. */
sealed interface BackupParse {
    /** A usable backup. */
    data class Readable(val backup: Backup) : BackupParse

    /** Not JSON, not a Tessera backup, or damaged beyond use. */
    data object NotABackup : BackupParse

    /** Written by a newer Tessera whose format this build cannot know. */
    data object TooNew : BackupParse
}

/**
 * Reading and writing the backup file, as pure functions over text.
 *
 * The file is one JSON object: a marker, `formatVersion`, `appVersion`, `layout` (the layout
 * store's own JSON) and `settings` (a list of `{key, type, value}`). Reading is tolerant in the
 * same way as the layout store: unknown tile kinds and unknown setting types are skipped.
 */
object BackupDocument {

    /** The newest format this build reads and the one it writes; raise it when the shape changes incompatibly. */
    const val FORMAT_VERSION = 1

    /** Marks the file as a Tessera backup, so any other JSON is rejected early. */
    private const val MARKER = "tessera-backup"

    private val json = Json { prettyPrint = true }

    /** Writes [layout] and [settings] as a backup document made by app version [appVersion]. */
    fun encode(layout: TileLayout, settings: List<BackupSetting>, appVersion: String): String =
        json.encodeToString(
            JsonElement.serializer(),
            buildJsonObject {
                put("format", MARKER)
                put("formatVersion", FORMAT_VERSION)
                put("appVersion", appVersion)
                put("layout", TileLayoutSerializer.toJson(layout))
                put("settings", JsonArray(settings.mapNotNull(::encodeSetting)))
            },
        )

    /** Reads [text] as a backup document without touching anything; see [BackupParse]. */
    fun decode(text: String): BackupParse {
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return BackupParse.NotABackup
        if ((root["format"] as? JsonPrimitive)?.contentOrNull != MARKER) return BackupParse.NotABackup
        val version = (root["formatVersion"] as? JsonPrimitive)?.intOrNull ?: return BackupParse.NotABackup
        if (version > FORMAT_VERSION) return BackupParse.TooNew
        if (version < 1) return BackupParse.NotABackup
        val layout = (root["layout"] as? JsonObject)?.let(TileLayoutSerializer::fromJson) ?: return BackupParse.NotABackup
        val settings = (root["settings"] as? JsonArray).orEmpty().mapNotNull(::decodeSetting)
        val appVersion = (root["appVersion"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        return BackupParse.Readable(Backup(version, appVersion, layout, settings))
    }

    /** One setting as `{key, type, value}`; null for a value JSON cannot carry (NaN, infinity). */
    private fun encodeSetting(setting: BackupSetting): JsonElement? {
        val (type, value) = when (val v = setting.value) {
            is SettingValue.Bool -> "boolean" to JsonPrimitive(v.value)
            is SettingValue.IntValue -> "int" to JsonPrimitive(v.value)
            is SettingValue.LongValue -> "long" to JsonPrimitive(v.value)
            is SettingValue.FloatValue -> if (v.value.isFinite()) "float" to JsonPrimitive(v.value) else return null
            is SettingValue.DoubleValue -> if (v.value.isFinite()) "double" to JsonPrimitive(v.value) else return null
            is SettingValue.Text -> "string" to JsonPrimitive(v.value)
            is SettingValue.TextSet -> "stringSet" to buildJsonArray { v.values.sorted().forEach { add(JsonPrimitive(it)) } }
        }
        return buildJsonObject {
            put("key", setting.key)
            put("type", type)
            put("value", value)
        }
    }

    /** One setting from its JSON entry, or null if its type is unknown or its value does not fit the type. */
    private fun decodeSetting(element: JsonElement): BackupSetting? {
        val entry = element as? JsonObject ?: return null
        val key = (entry["key"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() } ?: return null
        val type = (entry["type"] as? JsonPrimitive)?.contentOrNull ?: return null
        val value = entry["value"] ?: return null
        val primitive = value as? JsonPrimitive
        val decoded: SettingValue? = when (type) {
            "boolean" -> primitive?.booleanOrNull?.let(SettingValue::Bool)
            "int" -> primitive?.intOrNull?.let(SettingValue::IntValue)
            "long" -> primitive?.longOrNull?.let(SettingValue::LongValue)
            "float" -> primitive?.floatOrNull?.let(SettingValue::FloatValue)
            "double" -> primitive?.doubleOrNull?.let(SettingValue::DoubleValue)
            "string" -> primitive?.takeIf { it.isString }?.content?.let(SettingValue::Text)
            "stringSet" -> (value as? JsonArray)?.let { array ->
                val items = array.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
                if (null in items) null else SettingValue.TextSet(items.filterNotNull().toSet())
            }
            else -> null
        }
        return decoded?.let { BackupSetting(key, it) }
    }
}
