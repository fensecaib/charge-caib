package caib.charge.ui.detail

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material3.Surface
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import caib.charge.ui.components.CaibTextButton
import caib.charge.domain.model.EntryDateLimits
import caib.charge.ui.components.CategoryIcon
import caib.charge.ui.components.SakuCard
import caib.charge.ui.components.SakuSegmentedControl
import caib.charge.ui.components.SakuTopBar
import caib.charge.ui.components.EntryMotionTokens
import caib.charge.ui.model.UiCategory
import caib.charge.ui.model.UiDetailFilter
import caib.charge.ui.model.UiEntryType
import caib.charge.ui.model.UiLedgerEntry
import caib.charge.ui.model.UiPeriodSummary
import caib.charge.ui.theme.CaibPink
import caib.charge.ui.theme.CaibYellow
import caib.charge.ui.theme.accentIconColor
import caib.charge.ui.theme.caibIsDark
import caib.charge.ui.theme.categoryContainerColor
import caib.charge.ui.theme.categoryContentColor
import caib.charge.ui.theme.expenseColor
import caib.charge.ui.theme.expenseContentColor
import caib.charge.ui.theme.incomeColor
import caib.charge.ui.theme.incomeContentColor
import caib.charge.ui.util.formatDay
import caib.charge.ui.util.formatMoney
import caib.charge.ui.util.formatMonth
import caib.charge.ui.util.formatSignedMoney
import java.time.LocalDate
import java.time.YearMonth

private val DetailDayHeaderHeight = 36.dp
private val DetailDayHeaderAccentWidth = 4.dp
private val DetailLedgerRowHeight = 48.dp
private val DetailCategoryHotspotWidth = 84.dp
private val DetailCategoryBadgeHeight = 28.dp
private val DetailAmountHotspotWidth = 108.dp
private val DetailAmountAutoSize = TextAutoSize.StepBased(
    minFontSize = 11.sp,
    maxFontSize = 14.sp,
    stepSize = 1.sp,
)

@Composable
fun DetailScreen(
    filter: UiDetailFilter,
    entries: List<UiLedgerEntry>,
    categories: List<UiCategory>,
    summary: UiPeriodSummary,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onTypeFilter: (UiEntryType?) -> Unit,
    onCategoryFilter: (String?) -> Unit,
    onEntryClick: (UiLedgerEntry) -> Unit,
    modifier: Modifier = Modifier,
    onPeriodPickerRequest: (() -> Unit)? = null,
    onCategoryHotspotClick: (UiLedgerEntry) -> Unit = onEntryClick,
    onInfoHotspotClick: (UiLedgerEntry) -> Unit = onEntryClick,
    onAmountHotspotClick: (UiLedgerEntry, Rect) -> Unit = { entry, _ -> onEntryClick(entry) },
    onDeleteRequest: ((UiLedgerEntry) -> Unit)? = null,
    recentlyCreatedEntryId: Long? = null,
    onInsertAnimationFinished: (Long) -> Unit = {},
    today: LocalDate = LocalDate.now(),
    bottomContentPadding: Dp = 16.dp,
) {
    val grouped = remember(entries) {
        entries.groupBy { it.date }.toList().sortedByDescending { it.first }
    }
    val listState = rememberLazyListState()
    val filterSelectionKey = "${filter.month}|${filter.type?.name.orEmpty()}|${filter.categoryId.orEmpty()}"
    var appliedFilterSelectionKey by rememberSaveable { mutableStateOf(filterSelectionKey) }
    var longPressedEntry by remember { mutableStateOf<UiLedgerEntry?>(null) }
    var deleteCandidate by remember { mutableStateOf<UiLedgerEntry?>(null) }

    LaunchedEffect(filterSelectionKey) {
        if (filterSelectionKey != appliedFilterSelectionKey) {
            listState.scrollToItem(0)
            appliedFilterSelectionKey = filterSelectionKey
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DetailTopBar(
            filter = filter,
            canPrevious = filter.month > YearMonth.from(EntryDateLimits.MIN_DATE),
            canNext = filter.month < YearMonth.from(today),
            onPrevious = onPreviousMonth,
            onNext = onNextMonth,
            onPeriodPickerRequest = onPeriodPickerRequest,
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("detail_list"),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 6.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "summary") {
                CompactSummaryCard(summary = summary)
            }
            item(key = "filters") {
                CompactFilterRow(
                    filter = filter,
                    categories = categories,
                    onTypeFilter = onTypeFilter,
                    onCategoryFilter = onCategoryFilter
                )
            }
            if (entries.isEmpty()) {
                item(key = "empty") { EmptyDetailState() }
            } else {
                items(grouped, key = { "day-${it.first}" }) { (date, dayEntries) ->
                    DayLedgerCard(
                        date = date,
                        entries = dayEntries,
                        onCategoryClick = onCategoryHotspotClick,
                        onInfoClick = onInfoHotspotClick,
                        onAmountClick = onAmountHotspotClick,
                        onLongClick = { longPressedEntry = it },
                        recentlyCreatedEntryId = recentlyCreatedEntryId,
                        onInsertAnimationFinished = onInsertAnimationFinished,
                    )
                }
            }
        }
    }

    longPressedEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { longPressedEntry = null },
            shape = RoundedCornerShape(10.dp),
            title = { Text("${entry.categoryName} · ${formatSignedMoney(entry.amountCents, entry.type == UiEntryType.INCOME)}") },
            text = { Text("修改会打开完整账目页；删除后仍可通过底部提示撤销。") },
            confirmButton = {
                Row {
                    CaibTextButton(onClick = {
                        longPressedEntry = null
                        onEntryClick(entry)
                    }) { Text("修改") }
                    if (onDeleteRequest != null) {
                        CaibTextButton(onClick = {
                            longPressedEntry = null
                            deleteCandidate = entry
                        }) { Text("删除", color = expenseContentColor()) }
                    }
                }
            },
            dismissButton = {
                CaibTextButton(onClick = { longPressedEntry = null }) { Text("取消") }
            }
        )
    }

    deleteCandidate?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            shape = RoundedCornerShape(10.dp),
            title = { Text("删除这笔账目？") },
            text = { Text("删除后可在底部提示中立即撤销。") },
            confirmButton = {
                CaibTextButton(
                    modifier = Modifier.testTag("confirm_delete_entry"),
                    onClick = {
                        deleteCandidate = null
                        onDeleteRequest?.invoke(entry)
                    },
                ) { Text("确认删除", color = expenseContentColor()) }
            },
            dismissButton = {
                CaibTextButton(onClick = { deleteCandidate = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun DetailTopBar(
    filter: UiDetailFilter,
    canPrevious: Boolean,
    canNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPeriodPickerRequest: (() -> Unit)?,
) {
    val periodLabel = formatMonth(filter.month)
    SakuTopBar(
        title = "明细",
        actions = {
            IconButton(onClick = onPrevious, enabled = canPrevious, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一个月")
            }
            if (onPeriodPickerRequest != null) {
                val isDark = MaterialTheme.colorScheme.caibIsDark
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("detail_period_picker")
                        .semantics {
                            role = Role.Button
                            contentDescription = "选择月份：$periodLabel"
                        }
                        .clickable(onClick = onPeriodPickerRequest),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDark) Color.Transparent else MaterialTheme.colorScheme.surface,
                        border = if (isDark) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.height(34.dp).padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                periodLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Icon(
                                Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = accentIconColor(),
                            )
                        }
                    }
                }
            } else {
                Text(
                    periodLabel,
                    modifier = Modifier.testTag("detail_period_label"),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onNext, enabled = canNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "下一个月")
            }
        }
    )
}

@Composable
private fun CompactSummaryCard(summary: UiPeriodSummary) {
    SakuCard(modifier = Modifier.fillMaxWidth().testTag("detail_summary")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.15f)) {
                Text(
                    "本月结余",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    formatMoney(summary.balanceCents),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (summary.balanceCents >= 0) MaterialTheme.colorScheme.onSurface
                    else expenseContentColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                Modifier
                    .padding(horizontal = 8.dp)
                    .width(1.dp)
                    .height(24.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
            SummaryMetric(
                label = "收入",
                cents = summary.incomeCents,
                color = incomeContentColor(),
                modifier = Modifier.weight(0.8f)
            )
            Box(
                Modifier
                    .padding(horizontal = 8.dp)
                    .width(1.dp)
                    .height(24.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
            SummaryMetric(
                label = "支出",
                cents = summary.expenseCents,
                color = expenseContentColor(),
                modifier = Modifier.weight(0.8f)
            )
        }
    }
}

@Composable
private fun SummaryMetric(label: String, cents: Long, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            formatMoney(cents),
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactFilterRow(
    filter: UiDetailFilter,
    categories: List<UiCategory>,
    onTypeFilter: (UiEntryType?) -> Unit,
    onCategoryFilter: (String?) -> Unit
) {
    val typeItems = listOf<UiEntryType?>(null, UiEntryType.EXPENSE, UiEntryType.INCOME)
    val selectedCategory = categories.firstOrNull { it.id == filter.categoryId }
    Row(
        modifier = Modifier.fillMaxWidth().testTag("detail_filters"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SakuSegmentedControl(
            items = typeItems,
            selectedItem = filter.type,
            onItemSelected = onTypeFilter,
            itemLabel = {
                when (it) {
                    UiEntryType.EXPENSE -> "支出"
                    UiEntryType.INCOME -> "收入"
                    null -> "全部"
                }
            },
            modifier = Modifier.weight(1f)
        )
        SakuCard(
            modifier = Modifier.width(112.dp).height(48.dp),
            onClick = {
                val compatible = categories.filter { filter.type == null || it.type == filter.type }
                val currentIndex = compatible.indexOfFirst { it.id == filter.categoryId }
                onCategoryFilter(
                    if (currentIndex + 1 in compatible.indices) compatible[currentIndex + 1].id else null
                )
            }
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.FilterAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = accentIconColor()
                )
                Text(
                    selectedCategory?.name ?: "全部分类",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DayLedgerCard(
    date: LocalDate,
    entries: List<UiLedgerEntry>,
    onCategoryClick: (UiLedgerEntry) -> Unit,
    onInfoClick: (UiLedgerEntry) -> Unit,
    onAmountClick: (UiLedgerEntry, Rect) -> Unit,
    onLongClick: (UiLedgerEntry) -> Unit,
    recentlyCreatedEntryId: Long?,
    onInsertAnimationFinished: (Long) -> Unit,
) {
    val dateLabel = formatDay(date)
    val dayKey = date.toEpochDay()
    val (expense, income) = remember(entries) {
        var expenseTotal = 0L
        var incomeTotal = 0L
        entries.forEach { entry ->
            if (entry.type == UiEntryType.EXPENSE) expenseTotal += entry.amountCents
            else incomeTotal += entry.amountCents
        }
        expenseTotal to incomeTotal
    }
    SakuCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DetailDayHeaderHeight)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .testTag("detail_day_header_$dayKey"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(DetailDayHeaderAccentWidth)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("detail_day_accent_$dayKey"),
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 8.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        dateLabel,
                        modifier = Modifier.weight(0.9f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        buildString {
                            if (income > 0L) append("收 ${formatMoney(income)}")
                            if (income > 0L && expense > 0L) append(" · ")
                            if (expense > 0L) append("支 ${formatMoney(expense)}")
                        },
                        modifier = Modifier.weight(1.35f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            entries.forEachIndexed { index, entry ->
                key(entry.id) {
                    val showDivider = index != entries.lastIndex
                    val categoryClick = { onCategoryClick(entry) }
                    val infoClick = { onInfoClick(entry) }
                    val amountClick = { bounds: Rect -> onAmountClick(entry, bounds) }
                    val longClick = { onLongClick(entry) }
                    if (entry.id == recentlyCreatedEntryId) {
                        AnimatedLedgerHotspotRow(
                            entry = entry,
                            showDivider = showDivider,
                            onCategoryClick = categoryClick,
                            onInfoClick = infoClick,
                            onAmountClick = amountClick,
                            onLongClick = longClick,
                            onInsertAnimationFinished = onInsertAnimationFinished,
                        )
                    } else {
                        LedgerHotspotRowBlock(
                            entry = entry,
                            showDivider = showDivider,
                            onCategoryClick = categoryClick,
                            onInfoClick = infoClick,
                            onAmountClick = amountClick,
                            onLongClick = longClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedLedgerHotspotRow(
    entry: UiLedgerEntry,
    showDivider: Boolean,
    onCategoryClick: () -> Unit,
    onInfoClick: () -> Unit,
    onAmountClick: (Rect) -> Unit,
    onLongClick: () -> Unit,
    onInsertAnimationFinished: (Long) -> Unit,
) {
    var reveal by remember(entry.id) { mutableStateOf(false) }
    var completionSent by remember(entry.id) { mutableStateOf(false) }
    val progress = animateFloatAsState(
        targetValue = if (reveal) 1f else 0f,
        animationSpec = tween(
            durationMillis = EntryMotionTokens.InsertMillis,
            easing = FastOutSlowInEasing,
        ),
        finishedListener = { value ->
            if (value == 1f && !completionSent) {
                completionSent = true
                onInsertAnimationFinished(entry.id)
            }
        },
        label = "detail_entry_insert_${entry.id}",
    )
    LaunchedEffect(entry.id) { reveal = true }
    val contentHeight = DetailLedgerRowHeight + if (showDivider) 1.dp else 0.dp
    val translation = with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.toPx() }
    val highlightColor = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            // Reserve the final row height once; only pixels animate. This avoids recomposing and
            // remeasuring the whole day card on every frame of the 220ms insertion feedback.
            .height(contentHeight)
            .clipToBounds()
            .testTag("detail_entry_insert_container_${entry.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val value = progress.value
                    alpha = value
                    translationY = -translation * (1f - value)
                    scaleX = 0.98f + 0.02f * value
                    scaleY = 0.98f + 0.02f * value
                }
                .drawBehind {
                    drawRect(highlightColor, alpha = 0.18f * (1f - progress.value))
                },
        ) {
            LedgerHotspotRowBlock(
                entry = entry,
                showDivider = showDivider,
                onCategoryClick = onCategoryClick,
                onInfoClick = onInfoClick,
                onAmountClick = onAmountClick,
                onLongClick = onLongClick,
            )
        }
    }
}

@Composable
private fun LedgerHotspotRowBlock(
    entry: UiLedgerEntry,
    showDivider: Boolean,
    onCategoryClick: () -> Unit,
    onInfoClick: () -> Unit,
    onAmountClick: (Rect) -> Unit,
    onLongClick: () -> Unit,
) {
    LedgerHotspotRow(
        entry = entry,
        onCategoryClick = onCategoryClick,
        onInfoClick = onInfoClick,
        onAmountClick = onAmountClick,
        onLongClick = onLongClick,
    )
    if (showDivider) {
        HorizontalDivider(
            modifier = Modifier.padding(start = DetailCategoryHotspotWidth),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LedgerHotspotRow(
    entry: UiLedgerEntry,
    onCategoryClick: () -> Unit,
    onInfoClick: () -> Unit,
    onAmountClick: (Rect) -> Unit,
    onLongClick: () -> Unit
) {
    val amountTint = if (entry.type == UiEntryType.INCOME) incomeColor() else expenseColor()
    val amountContentTint = if (entry.type == UiEntryType.INCOME) incomeContentColor() else expenseContentColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(DetailLedgerRowHeight)
            .testTag("detail_entry_row_${entry.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(DetailCategoryHotspotWidth)
                .fillMaxHeight()
                .testTag("detail_category_hotspot_${entry.id}")
                .semantics {
                    role = Role.Button
                    contentDescription = "修改分类：${entry.categoryName}"
                }
                .combinedClickable(onClick = onCategoryClick, onLongClick = onLongClick)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val badgeShape = RoundedCornerShape(7.dp)
            Row(
                modifier = Modifier
                    .widthIn(max = 72.dp)
                    .height(DetailCategoryBadgeHeight)
                    .clip(badgeShape)
                    .background(categoryContainerColor(entry.categoryColorKey, lightAlpha = 0.10f))
                    .testTag("detail_category_badge_${entry.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("detail_category_icon_container_${entry.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    CategoryIcon(
                        entry.categoryIconKey,
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .testTag("detail_category_icon_${entry.id}"),
                        tint = categoryContentColor(entry.categoryColorKey),
                    )
                }
                Text(
                    entry.categoryName,
                    modifier = Modifier
                        .widthIn(max = 44.dp)
                        .padding(end = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("detail_info_hotspot_${entry.id}")
                .semantics {
                    role = Role.Button
                    contentDescription = if (entry.note.isBlank()) "添加备注" else "修改备注：${entry.note}"
                }
                .combinedClickable(onClick = onInfoClick, onLongClick = onLongClick)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                entry.note.ifBlank { entry.categoryName },
                style = MaterialTheme.typography.labelMedium,
                color = if (entry.note.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        var amountBounds by remember(entry.id) { mutableStateOf(Rect.Zero) }
        Box(
            modifier = Modifier
                .width(DetailAmountHotspotWidth)
                .fillMaxHeight()
                .background(amountTint.copy(alpha = 0.06f))
                .testTag("detail_amount_hotspot_${entry.id}")
                .semantics {
                    role = Role.Button
                    contentDescription = "修改金额与日期：${formatSignedMoney(entry.amountCents, entry.type == UiEntryType.INCOME)}，${entry.date}"
                }
                .onGloballyPositioned { amountBounds = it.boundsInWindow() }
                .combinedClickable(onClick = { onAmountClick(amountBounds) }, onLongClick = onLongClick)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Text(
                formatSignedMoney(entry.amountCents, entry.type == UiEntryType.INCOME),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
                style = MaterialTheme.typography.labelLarge,
                color = amountContentTint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                autoSize = DetailAmountAutoSize,
            )
        }
    }
}

@Composable
private fun EmptyDetailState() {
    val isDark = MaterialTheme.colorScheme.caibIsDark
    SakuCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isDark) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(CaibYellow))
                }
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ListAlt,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = accentIconColor(),
                        )
                    }
                }
                if (!isDark) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(CaibPink))
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("这个月份还没有账目", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "点击记账按钮，记下第一笔收支",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
