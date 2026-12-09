package caib.charge.ui.subscription

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import caib.charge.domain.model.SubscriptionInspection
import caib.charge.domain.model.SubscriptionProject
import kotlin.math.roundToInt

private enum class ColorAction { CLOSED, REVEALED }
private const val EditIconColor = "编辑图标色"

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SwipeableSubscriptionCard(
    project: SubscriptionProject,
    info: SubscriptionInspection,
    enabled: Boolean,
    isRevealed: Boolean,
    onReveal: () -> Unit,
    onClose: () -> Unit,
    onOpen: () -> Unit,
    onEditColor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionWidth = 88.dp
    val actionPixels = with(LocalDensity.current) { actionWidth.toPx() }
    val anchors = remember(actionPixels) {
        DraggableAnchors {
            ColorAction.CLOSED at 0f
            ColorAction.REVEALED at -actionPixels
        }
    }
    val drag = remember(project.id) { AnchoredDraggableState(ColorAction.CLOSED, anchors) }
    val reveal by rememberUpdatedState(onReveal)
    val close by rememberUpdatedState(onClose)
    SideEffect { drag.updateAnchors(anchors) }
    LaunchedEffect(drag) {
        snapshotFlow { drag.settledValue }.collect {
            if (it == ColorAction.REVEALED) reveal() else close()
        }
    }
    LaunchedEffect(drag, isRevealed, enabled) {
        if (!enabled) drag.snapTo(ColorAction.CLOSED)
        else if (!isRevealed && drag.settledValue == ColorAction.REVEALED) drag.animateTo(ColorAction.CLOSED)
    }
    val actionClickable = enabled && isRevealed && drag.settledValue == ColorAction.REVEALED
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().testTag("subscription-swipe-${project.id}")
            .clip(RoundedCornerShape(10.dp))
            .anchoredDraggable(drag, Orientation.Horizontal, enabled = enabled),
    ) {
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
            val action = Modifier.width(actionWidth).fillMaxHeight()
            Column(
                action.then(
                    if (actionClickable) Modifier.testTag("subscription-edit-color-${project.id}")
                        .clickable(role = Role.Button, onClick = onEditColor)
                    else Modifier,
                ).background(scheme.primaryContainer),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Palette, null, Modifier.size(20.dp), tint = scheme.onPrimaryContainer)
                // Only expose a button label when the action can actually be reached.
                Text(EditIconColor, color = scheme.onPrimaryContainer, style = MaterialTheme.typography.labelSmall,
                    modifier = if (actionClickable) Modifier else Modifier.clearAndSetSemantics {})
            }
        }
        SubscriptionListCard(
            project, info,
            onClick = { if (isRevealed) onClose() else onOpen() },
            modifier = Modifier.offset {
                IntOffset(drag.requireOffset().roundToInt(), 0)
            }.then(if (enabled) Modifier.semantics {
                customActions = listOf(CustomAccessibilityAction(EditIconColor) { onEditColor(); true })
            } else Modifier),
        )
    }
}
