// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.media

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests when a session's cover shows at once, waits to settle, or changes nothing ([nextCoverStep]). */
class NextCoverStepTest {

    private fun cover(item: String, art: String? = "300x300") = CoverOffer(item, art, standIn = false, isPicture = true)

    private fun link(item: String) = CoverOffer(item, "content://$item", standIn = true, isPicture = false)

    private fun seeThrough(item: String, art: String = "840x840/see-through") =
        CoverOffer(item, art, standIn = true, isPicture = true)

    /** Coming home, the first cover read shows at once, whatever it is. */
    @Test
    fun theFirstCoverShowsAtOnce() {
        assertEquals(CoverStep.Show, nextCoverStep(shown = null, waiting = null, incoming = link("A")))
    }

    @Test
    fun theSameCoverSentAgainChangesNothing() {
        assertEquals(CoverStep.Ignore, nextCoverStep(cover("A"), null, cover("A")))
    }

    /** A new cover for the item shown (the app sends a better one) shows at once. */
    @Test
    fun aNewCoverForTheItemShownShowsAtOnce() {
        assertEquals(CoverStep.Show, nextCoverStep(cover("A"), null, cover("A", "640x640")))
    }

    /** Next, then previous within the wait: the item shown came back, so the next one must not show later. */
    @Test
    fun theItemShownComingBackDropsTheOneWaiting() {
        assertEquals(CoverStep.StopWaiting, nextCoverStep(cover("A"), waiting = cover("B"), incoming = cover("A")))
    }

    @Test
    fun theNextItemsProperCoverSettles() {
        assertEquals(CoverStep.Settle, nextCoverStep(cover("A"), null, cover("B")))
    }

    /** Spotify's link and its see-through placeholder record wait for the real cover. */
    @Test
    fun theNextItemsStandInsWait() {
        assertEquals(CoverStep.Wait, nextCoverStep(cover("A"), null, link("B")))
        assertEquals(CoverStep.Wait, nextCoverStep(cover("A"), null, seeThrough("B")))
    }

    /** The real cover after the placeholder settles, even at the placeholder's size. */
    @Test
    fun aProperCoverAfterAStandInOfTheSameSizeSettles() {
        val placeholder = seeThrough("B", "840x840/see-through")
        assertEquals(CoverStep.Settle, nextCoverStep(cover("A"), placeholder, cover("B", "840x840")))
    }

    /** A picture beats a waiting link, without restarting the wait. */
    @Test
    fun aStandInPictureTakesAWaitingLinksPlace() {
        assertEquals(CoverStep.Swap, nextCoverStep(cover("A"), link("B"), seeThrough("B")))
    }

    /** A stand-in never replaces a proper cover waiting to settle. */
    @Test
    fun aStandInAfterAProperCoverIsIgnored() {
        assertEquals(CoverStep.Ignore, nextCoverStep(cover("A"), cover("B"), seeThrough("B")))
        assertEquals(CoverStep.Ignore, nextCoverStep(cover("A"), cover("B"), link("B")))
    }

    /** The waiting cover sent again doesn't start the wait over. */
    @Test
    fun theWaitingCoverSentAgainChangesNothing() {
        assertEquals(CoverStep.Ignore, nextCoverStep(cover("A"), cover("B"), cover("B")))
    }

    /** A session dropping its item, or a next item without any cover, shows that at once. */
    @Test
    fun noItemOrNoCoverShowsAtOnce() {
        assertEquals(CoverStep.Show, nextCoverStep(cover("A"), cover("B"), incoming = null))
        assertEquals(CoverStep.Show, nextCoverStep(cover("A"), null, cover("B", art = null)))
    }
}
