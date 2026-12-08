package caib.charge.ui.components

import android.graphics.BlendMode
import android.graphics.LinearGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

/** Record only the bottom sampling band; the sibling Dock stays outside this layer. */
@Composable
internal fun Modifier.dockBackdrop(
    enabled: Boolean,
    navigationBottomPx: Int,
    state: DockBackdropState = remember { DockBackdropState() },
): Modifier {
    if (!enabled) return this
    val layer = rememberGraphicsLayer()
    val cache = remember(MaterialTheme.colorScheme) { DockBackdropEffectCache() }
    SideEffect { state.invalidate() }
    // Cache the page's composited pixels, not just its display list. A sibling Dock
    // animation can then reuse the result without evaluating the backdrop filter.
    return nestedScroll(state).graphicsLayer(
        compositingStrategy = CompositingStrategy.Offscreen,
    ).drawWithContent {
        val revision = state.revision
        val bandTop = (size.height - navigationBottomPx - (SakuDockLayoutTokens.Height.value + 24f) * density).coerceAtLeast(0f)
        // Three blur radii above the fade retain real neighbouring pixels at its edge.
        val sampleTop = (bandTop - 48f * density).coerceAtLeast(0f).toInt()
        // Blur is low-frequency content: a quarter-resolution surface cuts its pixel
        // area to 1/16. The original page and sibling Dock remain full resolution.
        val sampleScale = 0.25f
        val bandSize = IntSize(ceil(size.width * sampleScale).toInt(), ceil((size.height - sampleTop) * sampleScale).toInt())
        if (bandSize.width <= 0 || bandSize.height <= 0) {
            drawContent()
            return@drawWithContent
        }
        layer.clip = true
        layer.renderEffect = cache.effect(bandSize.height.toFloat(), (bandTop - sampleTop) * sampleScale, density * sampleScale, revision)
        layer.record(size = bandSize) {
            scale(sampleScale, sampleScale, Offset.Zero) {
                translate(top = -sampleTop.toFloat()) { this@drawWithContent.drawContent() }
            }
        }
        drawContent()
        translate(top = sampleTop.toFloat()) {
            scale(1f / sampleScale, 1f / sampleScale, Offset.Zero) { drawLayer(layer) }
        }
    }
}

@Stable
internal class DockBackdropState : NestedScrollConnection {
    var revision by mutableIntStateOf(0)
        private set
    fun invalidate() { revision++ }
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed != Offset.Zero) invalidate()
        return Offset.Zero
    }
}

/** Renew the native input on changes, but keep the idle graph and bounded surface. */
private class DockBackdropEffectCache {
    private var lastHeight = Float.NaN
    private var lastFadeTop = Float.NaN
    private var lastDensity = Float.NaN
    private var cached: androidx.compose.ui.graphics.RenderEffect? = null
    private var lastRevision = -1

    fun effect(height: Float, fadeTop: Float, density: Float, revision: Int): androidx.compose.ui.graphics.RenderEffect? {
        if (height <= 0f) return null
        if (lastHeight == height && lastFadeTop == fadeTop && lastDensity == density && lastRevision == revision) {
            return cached
        }
        val mask = RenderEffect.createShaderEffect(LinearGradient(
            0f, fadeTop, 0f, height,
            android.graphics.Color.TRANSPARENT, android.graphics.Color.BLACK, Shader.TileMode.CLAMP,
        ))
        val blur = RenderEffect.createBlurEffect(16f * density, 16f * density, Shader.TileMode.CLAMP)
        cached = RenderEffect.createBlendModeEffect(blur, mask, BlendMode.DST_IN).asComposeRenderEffect()
        lastHeight = height
        lastFadeTop = fadeTop
        lastDensity = density
        lastRevision = revision
        return cached
    }
}
