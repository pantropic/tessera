// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * The hinge angle in degrees (0 closed, 180 flat) while the launcher is started, or null on phones
 * without a hinge sensor and before the first reading. The sensor reports only when the angle
 * changes, and nothing listens while the launcher is not on screen.
 */
@Composable
fun rememberHingeAngle(): State<Float?> {
    val context = LocalContext.current
    val angle = remember { mutableStateOf<Float?>(null) }
    LifecycleStartEffect(context) {
        val sensors = context.getSystemService(SensorManager::class.java)
        val hinge = sensors?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                angle.value = event.values.firstOrNull()
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        if (hinge != null) sensors.registerListener(listener, hinge, SensorManager.SENSOR_DELAY_UI)
        onStopOrDispose {
            sensors?.unregisterListener(listener)
            angle.value = null
        }
    }
    return angle
}

/** Blur radius where the hinge blur is at full strength. */
private val MAX_HINGE_BLUR = 28.dp

/**
 * Draws a layer blurred from one edge with the strength [blurAmount] gives each point (see
 * `HingeSweep.kt`). On Android 13 and newer a shader varies the blur across the layer; Android 12 has
 * no runtime shaders, so there the whole layer gets the blur its middle would have.
 *
 * One instance can serve several layers as long as only one of them is blurred at a time (the cover
 * screen and the extra grid never are: they are never on screen together).
 */
internal class HingeBlur {

    private val sweep = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) SweepShaders() else null

    /**
     * Blurs [layer] behind [front], or not at all for a null front.
     *
     * @param fromRight whether the blur is strongest at the layer's right edge (else its left edge).
     */
    fun applyTo(layer: GraphicsLayerScope, front: Float?, fromRight: Boolean) {
        if (front == null) {
            layer.renderEffect = null
            return
        }
        val radius = with(layer) { MAX_HINGE_BLUR.toPx() }
        layer.renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && sweep != null) {
            sweep.effect(layer.size.width, layer.size.height, radius, front, fromRight)
        } else {
            val even = radius * blurAmount(0.5f, front)
            if (even < 0.5f) null else RenderEffect.createBlurEffect(even, even, android.graphics.Shader.TileMode.CLAMP)
        }?.asComposeRenderEffect()
    }

    /** The two passes of the varying blur: across, then down, each a [SWEEP_BLUR] shader. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private class SweepShaders {
        private val across = RuntimeShader(SWEEP_BLUR)
        private val down = RuntimeShader(SWEEP_BLUR)

        /** A new effect for the current values; shaders are configured first, effects copy them. */
        fun effect(width: Float, height: Float, radius: Float, front: Float, fromRight: Boolean): RenderEffect {
            fun RuntimeShader.pass(dx: Float, dy: Float): RenderEffect {
                setFloatUniform("size", width, height)
                setFloatUniform("direction", dx, dy)
                setFloatUniform("maxRadius", radius)
                setFloatUniform("front", front)
                setFloatUniform("softness", BLUR_SOFTNESS)
                setFloatUniform("fromRight", if (fromRight) 1f else 0f)
                return RenderEffect.createRuntimeShaderEffect(this, "content")
            }
            return RenderEffect.createChainEffect(down.pass(0f, 1f), across.pass(1f, 0f))
        }
    }
}

/** Remembers a [HingeBlur]. */
@Composable
internal fun rememberHingeBlur(): HingeBlur = remember { HingeBlur() }

/**
 * One pass of a Gaussian blur whose radius changes across the layer: [blurAmount] of the pixel's
 * position behind `front`, times `maxRadius`. Run once across and once down; both passes use the
 * pixel's own radius, which keeps the result smooth because the radius only changes slowly.
 */
private const val SWEEP_BLUR = """
uniform shader content;
uniform float2 size;
uniform float2 direction;
uniform float maxRadius;
uniform float front;
uniform float softness;
uniform float fromRight;

half4 main(float2 coord) {
    float position = fromRight > 0.5 ? (size.x - coord.x) / size.x : coord.x / size.x;
    float radius = maxRadius * clamp((front - position) / softness, 0.0, 1.0);
    if (radius < 0.5) return content.eval(coord);
    float sigma = radius / 2.0;
    half4 sum = content.eval(coord);
    float total = 1.0;
    for (int i = 1; i <= 12; i++) {
        float d = radius * float(i) / 12.0;
        float w = exp(-0.5 * d * d / (sigma * sigma));
        float2 ahead = clamp(coord + direction * d, float2(0.0), size - 1.0);
        float2 behind = clamp(coord - direction * d, float2(0.0), size - 1.0);
        sum += (content.eval(ahead) + content.eval(behind)) * half(w);
        total += 2.0 * w;
    }
    return sum / half(total);
}
"""
