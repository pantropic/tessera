// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import me.ax4w.tessera.ui.rememberReducedMotion

/**
 * The user's [ExpressiveMotion] choice, provided at the root of the launcher UI. Off by default, so
 * screens outside the launcher (and previews) keep the standard motion.
 */
val LocalExpressiveMotion = compositionLocalOf { ExpressiveMotion() }

/**
 * The intensity [effect] animates with right now, or null when it keeps the standard Material
 * motion: expressive motion is off, the effect is switched off, or the user turned animations off
 * in the system settings (springs would only jump to their end then).
 */
@Composable
fun expressiveIntensity(effect: ExpressiveEffect): MotionIntensity? {
    val choice = LocalExpressiveMotion.current.intensityFor(effect) ?: return null
    return choice.takeUnless { rememberReducedMotion() }
}

/**
 * A spring with this intensity's damping: it overshoots its target and settles back, the more so
 * the higher the intensity. [stiffness] sets the pace (see [Spring]'s constants).
 */
fun <T> MotionIntensity.spring(stiffness: Float = Spring.StiffnessMediumLow, visibilityThreshold: T? = null): SpringSpec<T> =
    spring(dampingRatio = dampingRatio, stiffness = stiffness, visibilityThreshold = visibilityThreshold)

/** [MotionIntensity.spring] for this intensity, or [standard] when there is none (the effect is off). */
fun <T> MotionIntensity?.springOr(standard: FiniteAnimationSpec<T>, stiffness: Float = Spring.StiffnessMediumLow): FiniteAnimationSpec<T> =
    this?.spring(stiffness) ?: standard

/** Stiffness of a folder's spring: quicker than the standard spatial spring, so opening feels snappy. */
private const val FOLDER_STIFFNESS = 900f

/**
 * The spring of an opening folder at this intensity: fast, one overshoot and back (see
 * [folderDampingRatio]). Shared by the panel, the tiles it pushes down and its apps popping in, so
 * they move as one.
 */
fun <T> MotionIntensity.folderSpring(): SpringSpec<T> = spring(dampingRatio = folderDampingRatio(this), stiffness = FOLDER_STIFFNESS)

/** Speed of a [pop] at [MotionIntensity.Lively], in scale units per second. */
private const val POP_VELOCITY = 1.6f

/**
 * Gives this scale (resting at 1) a kick, so it swells and wobbles back to 1 on [intensity]'s
 * spring: a "pop" that acknowledges something just happened, such as search opening.
 */
suspend fun Animatable<Float, AnimationVector1D>.pop(intensity: MotionIntensity) {
    animateTo(1f, intensity.spring(Spring.StiffnessMedium), initialVelocity = POP_VELOCITY * intensity.amplitude)
}
