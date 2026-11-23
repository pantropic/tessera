// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.backup

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/** A typed value of one DataStore preference; one case per type DataStore Preferences can hold. */
sealed interface SettingValue {
    /** A boolean preference. */
    data class Bool(val value: Boolean) : SettingValue

    /** An int preference. */
    data class IntValue(val value: Int) : SettingValue

    /** A long preference. */
    data class LongValue(val value: Long) : SettingValue

    /** A float preference. */
    data class FloatValue(val value: Float) : SettingValue

    /** A double preference. */
    data class DoubleValue(val value: Double) : SettingValue

    /** A string preference. */
    data class Text(val value: String) : SettingValue

    /** A string set preference. */
    data class TextSet(val values: Set<String>) : SettingValue
}

/** One preference by its persisted key name; the type travels with the [value]. */
data class BackupSetting(val key: String, val value: SettingValue)

/**
 * Every entry of these preferences, in key order. Generic on purpose: a setting added later is
 * backed up without touching the backup code. Values of a type this build does not know are left out.
 */
fun Preferences.toBackupSettings(): List<BackupSetting> =
    asMap().mapNotNull { (key, value) ->
        val typed = when (value) {
            is Boolean -> SettingValue.Bool(value)
            is Int -> SettingValue.IntValue(value)
            is Long -> SettingValue.LongValue(value)
            is Float -> SettingValue.FloatValue(value)
            is Double -> SettingValue.DoubleValue(value)
            is String -> SettingValue.Text(value)
            is Set<*> -> SettingValue.TextSet(value.filterIsInstance<String>().toSet())
            else -> null
        }
        typed?.let { BackupSetting(key.name, it) }
    }.sortedBy { it.key }

/** Writes these entries into [preferences] under their key names and types; the caller clears first if it replaces. */
fun List<BackupSetting>.applyTo(preferences: MutablePreferences) {
    for ((name, value) in this) {
        when (value) {
            is SettingValue.Bool -> preferences[booleanPreferencesKey(name)] = value.value
            is SettingValue.IntValue -> preferences[intPreferencesKey(name)] = value.value
            is SettingValue.LongValue -> preferences[longPreferencesKey(name)] = value.value
            is SettingValue.FloatValue -> preferences[floatPreferencesKey(name)] = value.value
            is SettingValue.DoubleValue -> preferences[doublePreferencesKey(name)] = value.value
            is SettingValue.Text -> preferences[stringPreferencesKey(name)] = value.value
            is SettingValue.TextSet -> preferences[stringSetPreferencesKey(name)] = value.values
        }
    }
}
