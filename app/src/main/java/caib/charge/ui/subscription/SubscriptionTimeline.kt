package caib.charge.ui.subscription

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import caib.charge.domain.model.SubscriptionInspection
import caib.charge.domain.model.SubscriptionProject
import caib.charge.domain.model.SubscriptionStatus
import kotlin.math.roundToInt

internal fun subscriptionTotalDuration(info: SubscriptionInspection): String =
    "总时长 ${info.subscribedDays} 天 · ${info.timelinePeriods.size} 期"

@Composable
internal fun SubscriptionProgress(info: SubscriptionInspection, project: SubscriptionProject) {
    val quiet = info.status == SubscriptionStatus.STOPPED || info.status == SubscriptionStatus.EXPIRED
    val colors = rememberSubscriptionAppearanceColors(project.appearance, quiet)
    if (info.timelinePeriods.size == 1) {
        val value = rememberPeriodProgress(project.id, info.currentPeriod?.id, info.progress)
        LinearProgressIndicator(
            progress = { value.value },
            modifier = Modifier.fillMaxWidth().height(4.dp).semantics {
                contentDescription = "当前周期已过 ${(info.progress * 100).toInt()}%"
            },
            color = colors.progress,
            trackColor = colors.track,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    } else if (info.timelinePeriods.size > 1 && info.subscribedDays > 0L) {
        val currentProgress = if (info.activePeriodIndex >= 0) {
            rememberPeriodProgress(project.id, info.currentPeriod?.id, info.progress)
        } else null
        val neutral = MaterialTheme.colorScheme.onSurfaceVariant
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TimelineTrack(info, colors, neutral, currentProgress)
            TimelineLegend(info, colors.progress, neutral)
        }
    }
}

@Composable
private fun rememberPeriodProgress(projectId: Long, periodId: Long?, target: Float): State<Float> {
    var appeared by rememberSaveable(projectId, periodId) { mutableStateOf(false) }
    val value = remember(projectId, periodId) { Animatable(if (appeared) target else 0f) }
    LaunchedEffect(value, target) {
        appeared = true
        value.animateTo(target, tween(360))
    }
    return value.asState()
}

@Composable
private fun TimelineTrack(
    info: SubscriptionInspection,
    colors: SubscriptionAppearanceColors,
    neutral: Color,
    currentProgress: State<Float>?,
) {
    val elapsed = info.elapsedSubscribedDays
    val subscribed = info.subscribedDays
    Spacer(
        Modifier.fillMaxWidth().height(4.dp).testTag("subscription-timeline")
            .semantics {
                contentDescription = "订阅总进度，已过 $elapsed 天，共 $subscribed 天"
                progressBarRangeInfo = ProgressBarRangeInfo(elapsed.toFloat() / subscribed, 0f..1f)
            }
            .drawWithCache {
                if (info.totalDays <= 0L || size.width <= 0f) return@drawWithCache onDrawBehind { }
                val pixelsPerDay = size.width / info.totalDays
                val separator = 1.dp.toPx()
                val completedCount = info.completedCount
                val activeIndex = info.activePeriodIndex
                val centerY = size.height / 2
                val completed = Path()
                val scheduled = Path()
                val gaps = Path()
                val activeTrack = Path()
                var activeBounds: Rect? = null
                var previousEnd = 0f
                info.timelinePeriods.forEachIndexed { index, period ->
                    // Quantization bounds the emitted path geometry by the available physical pixels.
                    val start = (period.startDay * pixelsPerDay).roundToInt().toFloat()
                    val end = (period.endDay * pixelsPerDay).roundToInt().toFloat()
                    if (start > previousEnd) {
                        gaps.moveTo(previousEnd, centerY)
                        gaps.lineTo(start, centerY)
                    }
                    previousEnd = end
                    if (end > start) {
                        val inset = if (end - start >= separator * 4) separator else 0f
                        val left = if (index == 0) start else start + inset
                        val right = if (index == info.timelinePeriods.lastIndex) end else end - inset
                        when {
                            index < completedCount -> completed.addPill(left, 0f, right, size.height)
                            index == activeIndex -> {
                                activeBounds = Rect(left, 0f, right, size.height)
                                activeTrack.addPill(left, 0f, right, size.height)
                            }
                            else -> scheduled.addPill(left, size.height / 4, right, size.height * .75f)
                        }
                    }
                }
                val gapStyle = gapStroke()
                val outline = Stroke(width = 2.dp.toPx())
                val direction = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                onDrawBehind {
                    scale(scaleX = direction, scaleY = 1f) {
                        drawPath(completed, neutral)
                        drawPath(scheduled, neutral)
                        drawPath(gaps, neutral, style = gapStyle)
                        activeBounds?.let { bounds ->
                            val fraction = (currentProgress?.value ?: 0f).coerceIn(0f, 1f)
                            drawPath(activeTrack, colors.track)
                            clipPath(activeTrack) {
                                drawRect(colors.progress, bounds.topLeft, Size(bounds.width * fraction, bounds.height))
                                drawPath(activeTrack, colors.progress, style = outline)
                            }
                        }
                    }
                }
            },
    )
}

private fun Path.addPill(left: Float, top: Float, right: Float, bottom: Float) {
    val radius = minOf(right - left, bottom - top) / 2
    addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(radius)))
}

private fun Density.gapStroke() = Stroke(
    width = 1.dp.toPx(),
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())),
)

private enum class TimelineLegendMark { COMPLETED, CURRENT, SCHEDULED, GAP }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineLegend(info: SubscriptionInspection, current: Color, neutral: Color) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (info.completedCount > 0) LegendItem("已结束 ${info.completedCount} 期", TimelineLegendMark.COMPLETED, neutral)
        if (info.activePeriodIndex >= 0) LegendItem("第 ${info.currentIndex} 期进行中", TimelineLegendMark.CURRENT, current)
        if (info.queuedCount > 0) LegendItem("待开始 ${info.queuedCount} 期", TimelineLegendMark.SCHEDULED, neutral)
        if (info.gapDays > 0) LegendItem("空档 ${info.gapDays} 天", TimelineLegendMark.GAP, neutral)
    }
}

@Composable
private fun LegendItem(label: String, mark: TimelineLegendMark, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(10.dp, 4.dp).drawWithCache {
            val gaps = if (mark == TimelineLegendMark.GAP) gapStroke() else null
            val shape = Path().apply {
                when (mark) {
                    TimelineLegendMark.GAP -> {
                        val centerY = size.height / 2
                        moveTo(0f, centerY)
                        lineTo(size.width, centerY)
                    }
                    TimelineLegendMark.SCHEDULED -> addPill(0f, size.height / 4, size.width, size.height * .75f)
                    else -> addPill(0f, 0f, size.width, size.height)
                }
            }
            val outline = Stroke(width = 2.dp.toPx())
            onDrawBehind {
                when {
                    gaps != null -> drawPath(shape, color, style = gaps)
                    mark == TimelineLegendMark.CURRENT -> clipPath(shape) {
                        val start = if (layoutDirection == LayoutDirection.Rtl) size.width / 2 else 0f
                        drawRect(color, topLeft = Offset(start, 0f), size = Size(size.width / 2, size.height))
                        drawPath(shape, color, style = outline)
                    }
                    else -> drawPath(shape, color)
                }
            }
        })
        Text(label, fontSize = 9.5.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
