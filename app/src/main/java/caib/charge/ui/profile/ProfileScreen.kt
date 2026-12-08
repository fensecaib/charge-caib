package caib.charge.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.testTag
import caib.charge.ui.components.CaibTextButton
import caib.charge.ui.components.CaibCard
import caib.charge.ui.components.SakuTopBar
import caib.charge.BuildConfig
import caib.charge.domain.model.CaibThemeMode
import caib.charge.domain.model.CsvExportScope
import caib.charge.ui.theme.accentIconColor
import caib.charge.ui.theme.caibIsDark
import caib.charge.ui.theme.hairlineColor
import caib.charge.ui.theme.mutedColor
import caib.charge.ui.theme.statusDotColor
import java.io.Serializable
import java.time.YearMonth

private enum class ExportScopeChoice { CURRENT_MONTH, CURRENT_YEAR, ALL }

private data class CsvExportRequest(val choice: ExportScopeChoice, val month: YearMonth) : Serializable {
    fun fileName(): String {
        val suffix = when (choice) {
            ExportScopeChoice.CURRENT_MONTH -> month.toString()
            ExportScopeChoice.CURRENT_YEAR -> month.year.toString()
            ExportScopeChoice.ALL -> "全部"
        }
        return "彩笔记账_$suffix.csv"
    }

    fun scope(): CsvExportScope = when (choice) {
        ExportScopeChoice.CURRENT_MONTH -> CsvExportScope.Month(month.year, month.monthValue)
        ExportScopeChoice.CURRENT_YEAR -> CsvExportScope.Year(month.year)
        ExportScopeChoice.ALL -> CsvExportScope.All
    }
}

internal data class FontLicenseContent(
    val notice: String,
    val license: String? = null,
)

@Composable
fun ProfileScreen(
    recordCount: Long,
    recordDays: Long,
    onManageCategories: () -> Unit,
    onImportUri: (Uri) -> Unit,
    onExportUri: (Uri, CsvExportScope) -> Unit,
    modifier: Modifier = Modifier,
    currentMonth: YearMonth = YearMonth.now(),
    themeMode: CaibThemeMode = CaibThemeMode.SYSTEM,
    onThemeModeChange: (CaibThemeMode) -> Unit = {},
    bottomContentPadding: Dp = 16.dp,
) {
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var showMigration by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var exportScope by rememberSaveable { mutableStateOf(ExportScopeChoice.CURRENT_MONTH) }
    var pendingExport by rememberSaveable { mutableStateOf<CsvExportRequest?>(null) }
    val context = LocalContext.current
    val fontLicenseContent = remember(context) { loadFontLicenseContent(context) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportUri) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val request = pendingExport
        pendingExport = null
        if (uri != null && request != null) onExportUri(uri, request.scope())
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SakuTopBar(title = "我的", subtitle = "数据只保存在这台设备")
        LazyColumn(
            modifier = Modifier.weight(1f).testTag("profile_list"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp, 16.dp, bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item {
            CaibCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Stat("记录", recordCount.toString(), "笔", Modifier.weight(1f))
                    Stat("坚持", recordDays.toString(), "天", Modifier.weight(1f))
                    Stat("存储", "本地", "离线", Modifier.weight(1f), showStatusDot = true)
                }
            }
        }
        item { SectionTitle("应用设置") }
        item {
            SettingsCard {
                SettingRow(Icons.Rounded.Palette, "外观", themeMode.displayLabel()) {
                    showAppearanceDialog = true
                }
                SettingsDivider()
                SettingRow(Icons.Rounded.Category, "分类管理", "添加、排序和归档分类", onClick = onManageCategories)
                SettingsDivider()
                SettingRow(Icons.Rounded.SwapHoriz, "数据迁移", "复制迁移码，按日期覆盖导入") { showMigration = true }
                SettingsDivider()
                SettingRow(Icons.Rounded.FileUpload, "导入 CSV", "预览、去重后批量导入") {
                    importLauncher.launch(
                        arrayOf(
                            "text/*",
                            "application/csv",
                            "application/vnd.ms-excel",
                            "application/octet-stream"
                        )
                    )
                }
                SettingsDivider()
                SettingRow(Icons.Rounded.FileDownload, "导出 CSV", "按月、年或全部导出") { showExportDialog = true }
            }
        }
        item { SectionTitle("后续版本") }
        item {
            SettingsCard {
                SettingRow(Icons.Rounded.Savings, "预算", "按月或分类设定预算", enabled = false, badge = "后续版本")
                SettingsDivider()
                SettingRow(Icons.Rounded.NotificationsOff, "记账提醒", "定时提醒记录当日收支", enabled = false, badge = "后续版本")
                SettingsDivider()
                SettingRow(Icons.Rounded.CloudOff, "云同步", "多设备加密同步数据", enabled = false, badge = "后续版本")
            }
        }
        item { SectionTitle("关于") }
        item {
            SettingsCard {
                SettingRow(Icons.Rounded.Security, "隐私", "无账号、无网络权限、无自动备份", enabled = false)
                SettingsDivider()
                SettingRow(Icons.Rounded.Info, "版本与开源许可", "彩笔记账 ${BuildConfig.VERSION_NAME} · 查看第三方许可") {
                    showLicenses = true
                }
            }
        }
        }
    }

    if (showMigration) {
        caib.charge.ui.settings.MigrationDialog(onDismiss = { showMigration = false })
    }
    if (showAppearanceDialog) {
        ThemeModeDialog(
            selectedMode = themeMode,
            onModeSelected = onThemeModeChange,
            onDismiss = { showAppearanceDialog = false },
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            shape = RoundedCornerShape(10.dp),
            title = { Text("选择导出范围") },
            text = {
                Column(Modifier.selectableGroup()) {
                    ExportScopeChoice.entries.forEach { scope ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = exportScope == scope,
                                    role = Role.RadioButton,
                                    onClick = { exportScope = scope },
                                )
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = exportScope == scope, onClick = null)
                            Text(
                                when (scope) {
                                    ExportScopeChoice.CURRENT_MONTH -> "${currentMonth.monthValue} 月账单"
                                    ExportScopeChoice.CURRENT_YEAR -> "${currentMonth.year} 年账单"
                                    ExportScopeChoice.ALL -> "全部账单"
                                },
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                CaibTextButton(onClick = {
                    val request = CsvExportRequest(exportScope, currentMonth)
                    pendingExport = request
                    showExportDialog = false
                    exportLauncher.launch(request.fileName())
                }) { Text("创建文件") }
            },
            dismissButton = { CaibTextButton(onClick = { showExportDialog = false }) { Text("取消") } }
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            shape = RoundedCornerShape(10.dp),
            title = { Text("版本与开源许可") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("彩笔记账 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    Text("AndroidX / Jetpack Compose / Room / Hilt：Apache License 2.0")
                    Text("Kotlin 与 kotlinx.coroutines：Apache License 2.0")
                    Text(fontLicenseContent.notice)
                    fontLicenseContent.license?.let { license ->
                        Text(license, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("本应用不包含第三方图表库，图表由 Compose Canvas 绘制。")
                }
            },
            confirmButton = {
                CaibTextButton(onClick = { showLicenses = false }) { Text("知道了") }
            }
        )
    }
}

@Composable
private fun ThemeModeDialog(
    selectedMode: CaibThemeMode,
    onModeSelected: (CaibThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(10.dp),
        title = { Text("外观") },
        text = {
            Column {
                CaibThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("theme_mode_${mode.name}")
                            .selectable(
                                selected = mode == selectedMode,
                                role = Role.RadioButton,
                                onClick = { onModeSelected(mode) },
                            )
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == selectedMode, onClick = null)
                        Text(mode.displayLabel(), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            CaibTextButton(onClick = onDismiss) { Text("完成") }
        },
    )
}

private fun CaibThemeMode.displayLabel(): String = when (this) {
    CaibThemeMode.SYSTEM -> "跟随系统"
    CaibThemeMode.LIGHT -> "浅色"
    CaibThemeMode.DARK -> "深色"
}

@Composable
private fun Stat(
    label: String,
    value: String,
    suffix: String,
    modifier: Modifier = Modifier,
    showStatusDot: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, hairlineColor()),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (showStatusDot) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .background(statusDotColor(), CircleShape)
                    )
                }
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                itemVerticalAlignment = Alignment.Bottom,
            ) {
                Text(value, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(
                    suffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    val isDark = MaterialTheme.colorScheme.caibIsDark
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!isDark) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
            )
        }
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    CaibCard(modifier = Modifier.fillMaxWidth()) { Column { content() } }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 66.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    badge: String? = null,
    onClick: () -> Unit = {}
) {
    val isDark = MaterialTheme.colorScheme.caibIsDark
    val tint = if (enabled) accentIconColor() else mutedColor(lightAlpha = 0.55f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            color = if (enabled && !isDark) MaterialTheme.colorScheme.primaryContainer else tint.copy(alpha = 0.14f),
            border = if (enabled && !isDark) BorderStroke(1.dp, hairlineColor()) else null,
            shape = CircleShape
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(9.dp)) }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (badge != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        } else if (enabled) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "打开$title", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
