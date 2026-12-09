// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.expressiveIntensity
import me.ax4w.tessera.motion.sliderBulge
import me.ax4w.tessera.motion.sliderLetterScale
import me.ax4w.tessera.motion.sliderLetterShiftDp
import me.ax4w.tessera.motion.spring

/** Width of the slider beside the list: enough for a thumb to find it, little taken from the rows. */
internal val LETTER_SLIDER_WIDTH = 24.dp

/** Height of one letter's slot, in multiples of the letters' text size: packed, but each one still easy to land on. */
private const val SLOT_PER_TEXT_SIZE = 2.2f

/** Size of the bubble showing the letter under the thumb. */
private val BUBBLE_SIZE = 56.dp

/** Gap between the bubble and the slider, so the thumb never covers it. */
private val BUBBLE_GAP = 24.dp

/** Size of the glyph for Tessera's own tiles section. */
private val GLYPH_SIZE = 12.dp

/** Share of a letter's slot its text may take up, so neighbours never touch. */
private const val TEXT_SHARE = 0.75f

/**
 * The app list's letter slider (as in Niagara): the sections that have entries ([sections]), packed one above
 * the other, centered down the list's end edge. Touching it and sliding jumps the list along ([onSection]) as the thumb
 * passes each letter, with a light tick; a bubble beside the thumb shows the letter it is on. With
 * expressive motion ([ExpressiveEffect.LetterSlider]) the letters around the thumb bulge out in a wave.
 *
 * The thumb is taken anywhere along the list's edge, so the letters needn't be hit exactly. Letters
 * keep a compact slot that grows with the font size; only when they wouldn't fit the height do the
 * slots (and letters) shrink, so many sections or a large font never overflow. Screen readers get one
 * adjustable element that steps through the sections.
 *
 * @param current the section at the top of the list now, highlighted while the slider rests.
 * @param onSlideStart called as a thumb touches the slider, before the first jump.
 */
@Composable
internal fun LetterSlider(
    sections: List<SectionId>,
    current: SectionId?,
    onSection: (SectionId) -> Unit,
    onSlideStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val intensity = expressiveIntensity(ExpressiveEffect.LetterSlider)
    val currentSections by rememberUpdatedState(sections)
    val currentOnSection by rememberUpdatedState(onSection)
    val currentOnSlideStart by rememberUpdatedState(onSlideStart)
    var sliderHeight by remember { mutableIntStateOf(0) }
    var areaHeight by remember { mutableIntStateOf(0) }
    // Where the thumb is (pixels from the top), kept after it lifts so the wave can settle where it was.
    var touchY by remember { mutableFloatStateOf(0f) }
    var touching by remember { mutableStateOf(false) }
    var touchedIndex by remember { mutableStateOf<Int?>(null) }
    val wave by animateFloatAsState(
        targetValue = if (touching && intensity != null) 1f else 0f,
        animationSpec = intensity?.spring() ?: snap(),
        label = "letterSliderWave",
    )
    val currentIndex = sections.indexOf(current).takeIf { it >= 0 }
    val shownIndex = if (touching) touchedIndex else currentIndex

    /** Follows a thumb at [areaY], measured in the whole touch area, which the letters sit centered in. */
    fun slideTo(areaY: Float) {
        val y = areaY - (areaHeight - sliderHeight) / 2f
        touchY = y
        val index = sliderSlotAt(y, sliderHeight.toFloat(), currentSections.size) ?: return
        if (index != touchedIndex) {
            touchedIndex = index
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            currentOnSection(currentSections[index])
        }
    }

    val description = stringResource(R.string.applist_letter_slider)
    val shownName = shownIndex?.let { sections.getOrNull(it) }?.let { sectionName(it) }
    val letterSize = MaterialTheme.typography.labelSmall.fontSize
    // The whole height beside the list takes the thumb, not just the letters: above them is the first, below the last.
    BoxWithConstraints(
        modifier
            .width(LETTER_SLIDER_WIDTH)
            .fillMaxHeight()
            .onSizeChanged { areaHeight = it.height }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Everything the thumb does here is the slider's: never a list scroll or a page swipe.
                    down.consume()
                    touching = true
                    touchedIndex = null
                    currentOnSlideStart()
                    slideTo(down.position.y)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        slideTo(change.position.y)
                    }
                    touching = false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val packedHeight = with(density) { letterSize.toDp() } * SLOT_PER_TEXT_SIZE * sections.size
        Box(
            Modifier
                .fillMaxWidth()
                .height(min(packedHeight, maxHeight))
                .onSizeChanged { sliderHeight = it.height }
                .clearAndSetSemantics {
                    contentDescription = description
                    shownName?.let { stateDescription = it }
                    if (sections.size > 1) {
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = (currentIndex ?: 0).toFloat(),
                            range = 0f..(sections.size - 1).toFloat(),
                            steps = (sections.size - 2).coerceAtLeast(0),
                        )
                        setProgress { value ->
                            sections.getOrNull(value.roundToInt())?.let(onSection)
                            true
                        }
                    }
                },
        ) {
            if (sections.isEmpty()) return@Box
            val slot = with(density) { (sliderHeight.toFloat() / sections.size).toDp() }
            val textSize = with(density) {
                min(slot * TEXT_SHARE, LETTER_SLIDER_WIDTH * TEXT_SHARE).toSp()
            }.let { if (it < letterSize) it else letterSize }
            val towardsList = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f
            val count = sections.size

            // Read where the thumb is only while drawing and placing (below), so sliding never recomposes the letters.
            fun thumbSlot(): Float = if (sliderHeight > 0) touchY / sliderHeight * count - 0.5f else 0f
            Column(Modifier.fillMaxWidth().fillMaxHeight()) {
                sections.forEachIndexed { index, id ->
                    val highlighted = index == shownIndex
                    val color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .graphicsLayer {
                                if (intensity == null || wave == 0f) return@graphicsLayer
                                val bulge = sliderBulge(index - thumbSlot()) * wave
                                val scale = sliderLetterScale(bulge, intensity)
                                scaleX = scale
                                scaleY = scale
                                translationX = towardsList * sliderLetterShiftDp(bulge, intensity) * this.density
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        when (id) {
                            SectionId.Tiles -> Icon(
                                painter = painterResource(R.drawable.ic_applist_tiles),
                                contentDescription = null,
                                modifier = Modifier.size(min(GLYPH_SIZE, slot)),
                                tint = color,
                            )
                            is SectionId.Letter -> Text(
                                text = id.letter.toString(),
                                color = color,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = textSize, lineHeight = textSize),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            val bubbleSection = touchedIndex?.takeIf { touching }?.let { sections.getOrNull(it) }
            if (bubbleSection != null) {
                val bubbleX = with(density) { (BUBBLE_SIZE + BUBBLE_GAP).toPx() }
                SectionChip(
                    id = bubbleSection,
                    onClick = null,
                    size = BUBBLE_SIZE,
                    // Placed beside the slider, over the list, without taking any room in the slider.
                    modifier = Modifier.layout { measurable, _ ->
                        val bubble = measurable.measure(Constraints())
                        layout(0, 0) {
                            val bubbleY = (touchY - bubble.height / 2f).roundToInt()
                            bubble.placeRelative(
                                -bubbleX.roundToInt(),
                                bubbleY.coerceIn(0, (sliderHeight - bubble.height).coerceAtLeast(0)),
                            )
                        }
                    },
                )
            }
        }
    }
}
