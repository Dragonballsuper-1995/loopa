package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ExpressivePalette
import com.example.model.ThemeMode
import com.example.ui.components.paletteLabel
import com.example.ui.components.themeModeLabel
import com.example.ui.theme.LoopaExpressiveText
import com.example.ui.theme.LoopaThemeTokens
import com.example.ui.theme.paletteSwatchPreview
import com.example.ui.theme.segmentedItemShape
import com.example.viewmodel.LoopaUiState
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: LoopaUiState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onPaletteChange: (ExpressivePalette) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onOfflineSimulationChange: (Boolean) -> Unit,
    onFlushSync: () -> Unit,
    onBuildJsonExport: () -> Pair<String, Int>,
    onBuildCsvExport: () -> Pair<String, Int>,
    onImportRawPayload: (String) -> Unit,
    onStatusMessage: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val expressive = LoopaThemeTokens.expressive
    val prefs = uiState.themePreferences
    val sync = uiState.syncState
    var pendingExportFormat by remember { mutableStateOf("json") }

    // Zero-Permission Storage Access Framework (SAF) Export Launcher
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val (payload, count) = if (pendingExportFormat == "csv") onBuildCsvExport() else onBuildJsonExport()
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                }
                onStatusMessage(context.getString(R.string.settings_export_success, count))
            }.onFailure { err ->
                onStatusMessage(context.getString(R.string.settings_portability_error, err.message ?: "IO"))
            }
        }
    }

    // Zero-Permission Storage Access Framework (SAF) Import Launcher
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                onImportRawPayload(raw)
            }.onFailure { err ->
                onStatusMessage(context.getString(R.string.settings_portability_error, err.message ?: "IO"))
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // Editorial Header
        item(key = "settings_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_header_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.settings_section_theme),
                    style = LoopaExpressiveText.MonoMetaLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 1. INTERACTIVE MINI-PHONE COLOR WORLD STUDIO (Screenshot 4 Inspired!)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "mini_phone_color_worlds") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.settings_palette_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(ExpressivePalette.entries, key = { it.name }) { palette ->
                        val selected = !prefs.useDynamicColor && prefs.palette == palette
                        val (stageColor, pillColor, accentColor) = paletteSwatchPreview(palette)

                        Surface(
                            onClick = { onPaletteChange(palette) },
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .width(126.dp)
                                .then(
                                    if (selected) Modifier.border(
                                        width = 3.dp,
                                        color = expressive.activePillBg,
                                        shape = RoundedCornerShape(26.dp),
                                    ) else Modifier,
                                )
                                .testTag("palette_swatch_${palette.name.lowercase()}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // Mini-Phone Screen Mockup showing live World Colors!
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(116.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(stageColor)
                                        .padding(10.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        // Mini pills strip
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .height(12.dp)
                                                    .width(34.dp)
                                                    .clip(CircleShape)
                                                    .background(pillColor),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .height(12.dp)
                                                    .width(24.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White),
                                            )
                                        }

                                        // Mini editorial block + accent deck card
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(accentColor),
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .height(14.dp)
                                                    .width(52.dp)
                                                    .clip(CircleShape)
                                                    .background(pillColor.copy(alpha = 0.85f)),
                                            )
                                            if (selected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = paletteLabel(palette),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Appearance Mode + System Dynamic Color
        item(key = "theme_controls") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_theme_mode_label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = prefs.themeMode == mode
                            Surface(
                                onClick = { onThemeModeChange(mode) },
                                shape = CircleShape,
                                color = if (selected) expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainerLowest,
                                contentColor = if (selected) expressive.onActivePill else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 46.dp)
                                    .testTag("theme_mode_${mode.name.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = themeModeLabel(mode),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_dynamic_color_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(R.string.settings_dynamic_color_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = prefs.useDynamicColor,
                                onCheckedChange = onDynamicColorChange,
                                modifier = Modifier.testTag("settings_dynamic_color_switch"),
                            )
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 2. REALTIME CLOUD SYNC & LWW QUEUE
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "sync_section") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = expressive.breathingBg,
                contentColor = expressive.onBreathing,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (sync.isOfflineSimulated) Icons.Default.CloudOff else Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = expressive.deckHeroBg,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (sync.isOfflineSimulated) R.string.settings_sync_offline
                                    else R.string.settings_sync_online,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = expressive.onBreathing,
                            )
                            Text(
                                text = pluralStringResource(
                                    R.plurals.pending_ops_count,
                                    sync.pendingOperationsCount,
                                    sync.pendingOperationsCount,
                                ),
                                style = LoopaExpressiveText.MonoMetaLabel,
                                color = expressive.breathingWave,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_sync_queue_toggle),
                                style = MaterialTheme.typography.titleSmall,
                                color = expressive.onBreathing,
                            )
                            Text(
                                text = stringResource(R.string.settings_sync_queue_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = expressive.onBreathing.copy(alpha = 0.72f),
                            )
                        }
                        Switch(
                            checked = sync.isOfflineSimulated,
                            onCheckedChange = onOfflineSimulationChange,
                            modifier = Modifier.testTag("settings_offline_toggle"),
                        )
                    }

                    Button(
                        onClick = onFlushSync,
                        enabled = !sync.isSyncing,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_flush_sync_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_sync_now))
                    }

                    Text(
                        text = stringResource(R.string.settings_backend_adapter_subtitle),
                        style = LoopaExpressiveText.MonoMetaLabel,
                        color = expressive.onBreathing.copy(alpha = 0.65f),
                    )
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 3. ZERO-PERMISSION 1-CLICK DATA PORTABILITY (SAF)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "portability_section") {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_section_portability),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                PortabilityRow(
                    title = stringResource(R.string.settings_export_json),
                    subtitle = stringResource(R.string.settings_export_json_sub),
                    icon = Icons.Default.Download,
                    shape = segmentedItemShape(0, 3),
                    testTag = "settings_export_json",
                    onClick = {
                        pendingExportFormat = "json"
                        createDocumentLauncher.launch("loopa-watchlist.json")
                    },
                )
                PortabilityRow(
                    title = stringResource(R.string.settings_export_csv),
                    subtitle = stringResource(R.string.settings_export_csv_sub),
                    icon = Icons.Default.Download,
                    shape = segmentedItemShape(1, 3),
                    testTag = "settings_export_csv",
                    onClick = {
                        pendingExportFormat = "csv"
                        createDocumentLauncher.launch("loopa-watchlist.csv")
                    },
                )
                PortabilityRow(
                    title = stringResource(R.string.settings_import_file),
                    subtitle = stringResource(R.string.settings_import_file_sub),
                    icon = Icons.Default.UploadFile,
                    shape = segmentedItemShape(2, 3),
                    testTag = "settings_import_file",
                    onClick = {
                        openDocumentLauncher.launch(arrayOf("application/json", "text/*", "application/xml", "*/*"))
                    },
                )
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 4. ACCESSIBILITY & GLOBAL LOCALIZATION READINESS
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "a11y_section") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_section_a11y),
                        style = MaterialTheme.typography.titleMedium,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_reduced_motion_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(R.string.settings_reduced_motion_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.reducedMotion,
                            onCheckedChange = onReducedMotionChange,
                            modifier = Modifier.testTag("settings_reduced_motion_switch"),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_locale_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_locale_subtitle,
                                    Locale.getDefault().displayName,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortabilityRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    shape: RoundedCornerShape,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
