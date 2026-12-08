package caib.charge.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/** Shared with the real Row: drawing must never invent a second set of tab positions. */
internal object SakuDockLayoutTokens {
    val Height = 80.dp
    val CapsuleHeight = 64.dp
    val ActionSize = 56.dp
    val ActionGap = 12.dp
    val OuterPadding = 12.dp
    val CapsulePadding = 4.dp
    val ItemHorizontalPadding = 2.dp
    val ItemVerticalPadding = 4.dp
}

internal object LiquidDockMotionTokens {
    const val HeadMillis = 240
    const val TailMillis = 320
    const val TailDelayMillis = 40
    const val MaximumStretch = 0.6f
}

/**
 * One shared, purely decorative droplet. The existing tabs keep all input and selection
 * ownership; navigation does not wait for this animation. Logical tab coordinates let
 * current size/direction changes map directly to the real Row without layout state.
 */
@Composable
internal fun Modifier.liquidDockSelection(
    selectedTab: SakuBottomTab,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
): Modifier {
    val head = remember { Animatable(selectedTab.ordinal.toFloat()) }
    val tail = remember { Animatable(selectedTab.ordinal.toFloat()) }
    val path = remember { Path() }
    val density = LocalDensity.current
    val sideInset = with(density) { SakuDockLayoutTokens.ItemHorizontalPadding.toPx() }
    val verticalInset = with(density) { SakuDockLayoutTokens.ItemVerticalPadding.toPx() }

    LaunchedEffect(selectedTab) {
        val target = selectedTab.ordinal.toFloat()
        // No first-layout/reselection replay. Retargeting cancels both old jobs and
        // animateTo continues from their current values, without snapping to an old tab.
        coroutineScope {
            if (head.value != target) launch {
                head.animateTo(target, tween(LiquidDockMotionTokens.HeadMillis, easing = FastOutSlowInEasing))
            }
            if (tail.value != target) launch {
                tail.animateTo(target, tween(
                    LiquidDockMotionTokens.TailMillis,
                    delayMillis = LiquidDockMotionTokens.TailDelayMillis,
                    easing = FastOutSlowInEasing,
                ))
            }
        }
    }

    return drawBehind {
        val slotWidth = size.width / SakuBottomTab.entries.size
        val baseWidth = slotWidth - 2f * sideInset
        val baseHeight = size.height - 2f * verticalInset
        if (baseWidth <= 0f || baseHeight <= 0f) return@drawBehind

        val headX = dockCenter(head.value, slotWidth, size.width, layoutDirection)
        val tailX = dockCenter(tail.value, slotWidth, size.width, layoutDirection)
        val distance = abs(headX - tailX)
        val maximumStretch = baseWidth * LiquidDockMotionTokens.MaximumStretch
        val stretch = min(distance, maximumStretch)
        val deformation = (stretch / maximumStretch).coerceIn(0f, 1f)
        val width = baseWidth + stretch
        val centerX = (headX + tailX) * 0.5f
        val left = centerX - width * 0.5f
        val right = centerX + width * 0.5f
        val resting = distance == 0f
        if (!resting) path.liquidCapsule(
            left = left,
            right = right,
            centerY = size.height * 0.5f,
            radiusX = min(baseWidth, baseHeight) * 0.5f,
            radiusY = baseHeight * 0.5f,
            deformation = deformation,
            headIsRight = headX >= tailX,
        )

        // The action lives outside this clipped Surface; the droplet stays continuous.
        drawMarker(path, color, left, width, baseHeight, resting)
    }
}

/** A settled droplet is just an ellipse/capsule; do not rebuild its cubic path. */
private fun DrawScope.drawMarker(path: Path, color: Color, left: Float, width: Float, height: Float, resting: Boolean) {
    if (resting) drawRoundRect(
        color = color,
        topLeft = Offset(left, (size.height - height) * 0.5f),
        size = Size(width, height),
        cornerRadius = CornerRadius(min(width, height) * 0.5f),
    ) else drawPath(path, color)
}

private fun dockCenter(position: Float, slotWidth: Float, width: Float, direction: LayoutDirection): Float {
    val bounded = position.coerceIn(0f, (SakuBottomTab.entries.size - 1).toFloat())
    val logical = (bounded + 0.5f) * slotWidth
    return if (direction == LayoutDirection.Rtl) width - logical else logical
}

/** Reuse one Path; cubic elliptical caps and a shallow neck make the stretch fluid. */
private fun Path.liquidCapsule(
    left: Float,
    right: Float,
    centerY: Float,
    radiusX: Float,
    radiusY: Float,
    deformation: Float,
    headIsRight: Boolean,
) {
    val headScale = 1f - 0.04f * deformation
    val tailScale = 1f - 0.22f * deformation
    val leftScale = if (headIsRight) tailScale else headScale
    val rightScale = if (headIsRight) headScale else tailScale
    val lx = radiusX * leftScale
    val ly = radiusY * leftScale
    val rx = radiusX * rightScale
    val ry = radiusY * rightScale
    val lc = left + lx
    val rc = right - rx
    val middle = (lc + rc) * 0.5f
    val span = rc - lc
    val neck = min(ly, ry) * (1f - 0.2f * deformation)
    val kappa = 0.55228475f
    reset()
    moveTo(lc, centerY - ly)
    cubicTo(lc + span * 0.3f, centerY - ly, middle - span * 0.15f, centerY - neck, middle, centerY - neck)
    cubicTo(middle + span * 0.15f, centerY - neck, rc - span * 0.3f, centerY - ry, rc, centerY - ry)
    cubicTo(rc + rx * kappa, centerY - ry, right, centerY - ry * kappa, right, centerY)
    cubicTo(right, centerY + ry * kappa, rc + rx * kappa, centerY + ry, rc, centerY + ry)
    cubicTo(rc - span * 0.3f, centerY + ry, middle + span * 0.15f, centerY + neck, middle, centerY + neck)
    cubicTo(middle - span * 0.15f, centerY + neck, lc + span * 0.3f, centerY + ly, lc, centerY + ly)
    cubicTo(lc - lx * kappa, centerY + ly, left, centerY + ly * kappa, left, centerY)
    cubicTo(left, centerY - ly * kappa, lc - lx * kappa, centerY - ly, lc, centerY - ly)
    close()
}
