// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.colorthemes.ColorMath
import me.ax4w.tessera.colorthemes.Hsv

/** Hue of the last of the hue strip's stops; the strip wraps back to red. */
private const val MAX_HUE = 360f

/** Hue degrees between the stops of the hue strip. */
private const val HUE_STOP = 60

/** Slider positions of saturation and brightness, shown as percent. */
private const val PERCENT = 100f

/**
 * A dialog for choosing one color: a large sample, sliders for hue, saturation and brightness (each
 * track showing where it leads), and the hex code, which can be typed or pasted. The sliders
 * and the hex code follow each other.
 *
 * @param title what the color is for, e.g. "Background".
 * @param initial the color the dialog starts with.
 * @param onDismiss called when the dialog is cancelled.
 * @param onPick called with the chosen color when the user taps Done.
 */
@Composable
internal fun ColorPickerDialog(title: String, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    var hsv by rememberSaveable(stateSaver = HsvSaver) { mutableStateOf(ColorMath.toHsv(initial)) }
    var hex by rememberSaveable { mutableStateOf(ColorMath.toHex(initial)) }
    val color = ColorMath.fromHsv(hsv)
    val hexValid = ColorMath.parseHex(hex) != null
    val fromSliders = { new: Hsv ->
        hsv = new
        hex = ColorMath.toHex(ColorMath.fromHsv(new))
    }
    val swatchDescription = stringResource(R.string.color_picker_swatch, ColorMath.toHex(color))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(Color(color), RoundedCornerShape(16.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .semantics { contentDescription = swatchDescription },
                )
                PickerSlider(
                    label = stringResource(R.string.color_picker_hue),
                    valueText = stringResource(R.string.color_picker_degrees, hsv.hue.roundToInt()),
                    value = hsv.hue,
                    range = 0f..MAX_HUE,
                    strip = (0..MAX_HUE.toInt() step HUE_STOP).map { hue(it.toFloat()) },
                    onChange = { fromSliders(hsv.copy(hue = it)) },
                )
                PickerSlider(
                    label = stringResource(R.string.color_picker_saturation),
                    valueText = stringResource(R.string.settings_percent, (hsv.saturation * PERCENT).roundToInt()),
                    value = hsv.saturation,
                    range = 0f..1f,
                    strip = listOf(
                        Color(ColorMath.fromHsv(hsv.copy(saturation = 0f))),
                        Color(ColorMath.fromHsv(hsv.copy(saturation = 1f))),
                    ),
                    onChange = { fromSliders(hsv.copy(saturation = it)) },
                )
                PickerSlider(
                    label = stringResource(R.string.color_picker_brightness),
                    valueText = stringResource(R.string.settings_percent, (hsv.value * PERCENT).roundToInt()),
                    value = hsv.value,
                    range = 0f..1f,
                    strip = listOf(Color.Black, Color(ColorMath.fromHsv(hsv.copy(value = 1f)))),
                    onChange = { fromSliders(hsv.copy(value = it)) },
                )
                OutlinedTextField(
                    value = hex,
                    onValueChange = { typed ->
                        hex = typed
                        ColorMath.parseHex(typed)?.let { hsv = ColorMath.toHsv(it) }
                    },
                    label = { Text(stringResource(R.string.color_picker_hex)) },
                    isError = !hexValid,
                    supportingText = if (hexValid) {
                        null
                    } else {
                        { Text(stringResource(R.string.color_picker_hex_invalid)) }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(color) }, enabled = hexValid) { Text(stringResource(R.string.color_picker_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.color_theme_dialog_cancel)) }
        },
    )
}

/** Height of a picker slider's gradient track. */
private val TRACK_HEIGHT = 12.dp

/**
 * One of the picker's sliders: its name and value above a slider whose track is a gradient of the
 * colors it moves through. Reports every move, so the sample follows the finger.
 *
 * @param strip the colors along the track, from start to end.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    strip: List<Color>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge)
        }
        val state = remember(range) { SliderState(value = value, steps = 0, trackRange = range) }
        // Follows a value set from outside too, such as a typed hex code.
        LaunchedEffect(value) { state.value = value }
        Slider(
            state = state,
            onValueChange = {
                state.value = it
                onChange(it)
            },
            track = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(TRACK_HEIGHT)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(strip))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
            },
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = valueText
            },
        )
    }
}

/** The fully saturated, fully bright color of [degrees] on the hue wheel. */
private fun hue(degrees: Float): Color = Color(ColorMath.fromHsv(Hsv(degrees, 1f, 1f)))

/** Keeps the picker's [Hsv] across configuration changes. */
private val HsvSaver = listSaver<Hsv, Float>(
    save = { listOf(it.hue, it.saturation, it.value) },
    restore = { Hsv(it[0], it[1], it[2]) },
)
