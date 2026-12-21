package com.hitgum.feileme

import android.graphics.RuntimeShader
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import com.hitgum.feileme.feature.home.DotSource
import com.hitgum.feileme.feature.home.TransitionDotSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WaterShaderTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun growingDotsBlendAcrossCellEdgesAndFadeOut() {
        val shader = RuntimeShader(TransitionDotSource).apply {
            setColorUniform("ink", android.graphics.Color.WHITE)
            setFloatUniform("geometry", .5f, .5f, 16f, 1f)
            setFloatUniform("gravity", 0f, 1f, 1f, 0f)
            setFloatUniform("water", -1f, 0f, 0f, 0f)
            setFloatUniform("lightDir", 0f, 0f, -1f)
            setFloatUniform("bubbles", 1f, 2f, 3f, 4f)
            setFloatUniform("lastBubble", 5f)
        }
        val progress = mutableFloatStateOf(0f)
        val brush = ShaderBrush(shader)
        compose.setContent {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(40.dp).testTag("dots")) {
                    drawRect(Color.Black)
                    shader.setFloatUniform("flatness", progress.floatValue)
                    drawRect(brush)
                }
            }
        }
        // White on black exposes coverage in the red channel of the hardware frame.
        fun sample(value: Float): PixelMap {
            compose.runOnIdle { progress.floatValue = value }
            return compose.onNodeWithTag("dots").captureToImage().toPixelMap()
        }
        // Pixel (0,8) is halfway between two dots. Each contributes ~0.99 * 0.25
        // at 75% progress, so source-over gives ~0.434 rather than ~0.247.
        assertEquals(0f, sample(0f)[0, 8].red, .01f)
        val overlap = sample(.75f)
        assertEquals(.434f, overlap[0, 8].red, .01f)
        assertEquals(.247f, overlap[8, 8].red, .01f)
        assertEquals(0f, sample(1f)[8, 8].red, .01f)
    }

    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun dotShaderCompilesAndAcceptsFrameUniforms() {
        RuntimeShader(DotSource).apply {
            setColorUniform("ink", 0xff415f91.toInt())
            setFloatUniform("geometry", 320f, 320f, 16f, .5f)
            setFloatUniform("gravity", 0f, 1f, 1f, 0f)
            setFloatUniform("water", 0f, .1f, .05f, 1f)
            setFloatUniform("lightDir", 0f, 0f, 1f)
            setFloatUniform("bubbles", 1f, 2f, 3f, 4f)
            setFloatUniform("lastBubble", 5f)
        }
    }
}
