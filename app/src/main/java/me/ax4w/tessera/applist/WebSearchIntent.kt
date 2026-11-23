// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import android.content.Intent
import androidx.core.net.toUri

/** The intent that opens the [webSearchUrl] results page for [query] in the default browser. */
internal fun webSearchIntent(query: String): Intent =
    Intent(Intent.ACTION_VIEW, webSearchUrl(query).toUri())
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
