package com.hitgum.feileme.feature.home

import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

// Cache both programs so the normal orb never pays for neighbor sampling.
internal class WaterDots {
    private var renderer: DotShader? = null
    private var transition: DotShader? = null
    private var failed = false
    private var transitionFailed = false

    fun draw(
        scope: DrawScope, ink: Color, pitch: Float, fill: Float, flat: Float,
        downX: Float, downY: Float, inPlane: Float, towardBack: Float,
        height: Float, wave: Float, amplitude: Float, angle: Float,
        lightX: Float, lightY: Float, lightZ: Float, bubbles: IntArray
    ): Boolean {
        if (failed || (flat > 0f && transitionFailed) || Build.VERSION.SDK_INT < 33 ||
            !scope.drawContext.canvas.nativeCanvas.isHardwareAccelerated) return false
        return try {
            val dots = if (flat > 0f) {
                transition ?: DotShader(TransitionDotSource).also { transition = it }
            } else {
                renderer ?: DotShader(DotSource).also { renderer = it }
            }
            val shader = dots.shader
            shader.setColorUniform("ink", ink.toArgb())
            shader.setFloatUniform("geometry", scope.center.x, scope.center.y, pitch, fill)
            if (flat > 0f) shader.setFloatUniform("flatness", flat)
            shader.setFloatUniform("gravity", downX, downY, inPlane, towardBack)
            shader.setFloatUniform("water", height, wave, amplitude, angle)
            shader.setFloatUniform("lightDir", lightX, lightY, lightZ)
            shader.setFloatUniform("bubbles", bubbles[0].toFloat(), bubbles[1].toFloat(),
                bubbles[2].toFloat(), bubbles[3].toFloat())
            shader.setFloatUniform("lastBubble", bubbles[4].toFloat())
            scope.drawRect(dots.brush)
            true
        } catch (failure: RuntimeException) {
            if (flat > 0f) {
                transitionFailed = true
                transition = null
            } else {
                failed = true
                renderer = null
                transition = null
            }
            Log.w("WaterDots", "Using Canvas for this orb", failure)
            false
        }
    }
}

@RequiresApi(33)
private class DotShader(source: String) {
    val shader = RuntimeShader(source)
    val brush = ShaderBrush(shader)
}

// Sample the same sphere as WaterOrb at each cell's center. Pixel distance
// controls only edge coverage, so each dot has one uniform light and water level.
private const val DotProgram = """
layout(color) uniform half4 ink;
uniform float4 geometry;
uniform float4 gravity;
uniform float4 water;
uniform float3 lightDir;
uniform float4 bubbles;
uniform float lastBubble;

float dotAlpha(float2 grid, float2 cell) {
    float pitch = geometry.z;
    float2 p = (cell + 0.5) * (2.0 / $Grid.0) - 1.0;
    float z2 = 1.0 - dot(p, p);
    float distancePx = length(grid - cell - 0.5) * pitch;
    float growth = 0.2 * flatness;
    if (z2 <= 0.0 || distancePx > pitch * (0.42 + growth) + 0.5) return 0.0;
    float z = sqrt(z2);
    float fill = geometry.w;
    float wet = fill;
    if (fill > 0.0 && fill < 1.0) {
        float x = p.x * gravity.y - p.y * gravity.x;
        float down = dot(p, gravity.xy) * gravity.z;
        float h = water.x + water.y * sin(x * 1.5707963) + water.z *
            (0.82 * sin(x * 4.4 + water.w * 3.0) + 0.38 * sin(x * 7.4 - water.w * 2.0));
        wet = clamp(0.5 + (down - h) / max(2.0 / $Grid.0, 2.0 * abs(gravity.w) * z), 0.0, 1.0);
    }
    float surface = 4.0 * wet * (1.0 - wet);
    float radius = pitch * (0.26 + 0.12 * wet + 0.035 * z + 0.035 * surface + growth);
    float coverage = clamp(radius - distancePx + 0.5, 0.0, 1.0);
    float glint = pow(max(0.0, dot(lightDir, float3(p, z))), 18.0);
    float shell = 0.11 + 0.16 * (1.0 - z) + 0.25 * glint;
    float liquid = 0.73 + 0.26 * z - 0.28 * glint;
    float opacity = mix(shell, liquid, wet) + (0.15 + 0.07 * gravity.w) * surface;
    float id = cell.x * $Grid.0 + cell.y;
    if (fill >= 0.1 && wet >= 0.95 && (id == lastBubble || id == bubbles.x ||
        id == bubbles.y || id == bubbles.z || id == bubbles.w)) opacity = 0.32;
    return coverage * clamp(opacity, 0.0, 1.0) * (1.0 - flatness) * float(ink.a);
}

half4 main(float2 pixel) {
    float2 grid = (pixel - geometry.xy) / geometry.z + float2($Grid.0 * 0.5);
    float2 cell = floor(grid);
    float a = dotAlpha(grid, cell);
    // As the dots grow, a pixel can also touch the nearest horizontal,
    // vertical and diagonal neighbors. All share one color, so combine alpha.
    if (flatness > 0.0) {
        float2 delta = fract(grid) - 0.5;
        float2 stepToEdge = sign(delta);
        float reach = 0.42 + 0.2 * flatness + 0.5 / geometry.z;
        bool x = 1.0 - abs(delta.x) < reach;
        bool y = 1.0 - abs(delta.y) < reach;
        if (x) a += (1.0 - a) * dotAlpha(grid, cell + float2(stepToEdge.x, 0.0));
        if (y) a += (1.0 - a) * dotAlpha(grid, cell + float2(0.0, stepToEdge.y));
        if (x && y) a += (1.0 - a) * dotAlpha(grid, cell + stepToEdge);
    }
    half alpha = half(a);
    return half4(ink.rgb * alpha, alpha);
}
"""

internal const val DotSource = "const float flatness = 0.0;\n" + DotProgram
internal const val TransitionDotSource = "uniform float flatness;\n" + DotProgram
