// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [permissionOutcome]. */
class PermissionOutcomeTest {

    private val photos = "READ_MEDIA_IMAGES"
    private val selected = "READ_MEDIA_VISUAL_USER_SELECTED"

    /** Any granted permission is a grant, even if the others were refused (partial photo access). */
    @Test
    fun `any grant counts`() {
        assertEquals(PermissionOutcome.Granted, permissionOutcome(mapOf(photos to false, selected to true)) { false })
    }

    /** A refusal with a rationale to show is a plain refusal; the system will ask again. */
    @Test
    fun `refusal with rationale is plain denial`() {
        assertEquals(PermissionOutcome.Denied, permissionOutcome(mapOf(photos to false)) { true })
    }

    /** A refusal without a rationale means the system will not ask again. */
    @Test
    fun `refusal without rationale is permanent`() {
        assertEquals(PermissionOutcome.PermanentlyDenied, permissionOutcome(mapOf(photos to false, selected to false)) { false })
    }

    /** One permission that could still be asked about keeps the refusal plain. */
    @Test
    fun `one rationale keeps it plain`() {
        assertEquals(PermissionOutcome.Denied, permissionOutcome(mapOf(photos to false, selected to false)) { it == selected })
    }

    /** An interrupted request (no results) is not a refusal for good. */
    @Test
    fun `empty result is plain denial`() {
        assertEquals(PermissionOutcome.Denied, permissionOutcome(emptyMap()) { false })
    }
}
