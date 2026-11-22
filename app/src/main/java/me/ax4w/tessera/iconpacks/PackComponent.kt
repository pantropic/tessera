// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

/**
 * An app activity as an icon pack names it: package and fully qualified class.
 *
 * Kept free of Android types so the parsing can be unit-tested; convert with
 * [android.content.ComponentName] at the edges.
 */
data class PackComponent(val packageName: String, val className: String) {

    companion object {
        private const val WRAPPER_PREFIX = "ComponentInfo"

        /**
         * Parses a component as written in `appfilter.xml`: `ComponentInfo{pkg/cls}`, or leniently
         * `pkg/cls`, with stray whitespace and missing braces. A class starting with a dot
         * (`.Main`) is relative to the package. Returns null when there is no package or class.
         */
        fun parse(raw: String?): PackComponent? {
            var text = raw?.trim() ?: return null
            if (text.startsWith(WRAPPER_PREFIX)) text = text.removePrefix(WRAPPER_PREFIX)
            text = text.trim().removePrefix("{").removeSuffix("}").trim()
            val slash = text.indexOf('/')
            if (slash <= 0) return null
            val packageName = text.substring(0, slash).trim()
            val rawClass = text.substring(slash + 1).trim()
            if (packageName.isEmpty() || rawClass.isEmpty() || rawClass == ".") return null
            val className = if (rawClass.startsWith(".")) packageName + rawClass else rawClass
            return PackComponent(packageName, className)
        }
    }
}
