// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import java.text.Normalizer

/** The accents and other marks that Unicode decomposition splits off their base letter. */
private val COMBINING_MARKS = Regex("\\p{Mn}+")

/**
 * Strips diacritics so that "Éclair" becomes "Eclair". Shared by sectioning and search so both
 * agree on what a letter is.
 */
internal fun foldAccents(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(COMBINING_MARKS, "")
