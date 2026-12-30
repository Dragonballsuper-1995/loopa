package com.loopa.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loopa.app.R
import com.loopa.data.ConnectedAccount
import com.loopa.data.TrackerProvider
import com.loopa.data.WebhookEndpoints
import com.loopa.model.ExpressivePalette
import com.loopa.model.ThemeMode
import com.loopa.ui.components.LocalThemeCascadeController
import com.loopa.ui.components.paletteLabel
import com.loopa.ui.components.themeCascadeWave
import com.loopa.ui.components.themeModeLabel
import com.loopa.ui.theme.LoopaExpressiveText
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.PlusJakartaSansFamily
import com.loopa.ui.theme.expressivePressBounce
import com.loopa.ui.theme.paletteSwatchPreview
import com.loopa.ui.theme.segmentedItemShape
import com.loopa.viewmodel.LoopaUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: LoopaUiState,
    onSignIn: (email: String, password: String) -> Unit,
    onSignUp: (email: String, password: String) -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onToggleDuotone: () -> Unit = {},
    onPaletteChange: (ExpressivePalette) -> Unit,
    onBuildJsonExport: () -> Pair<String, Int>,
    onBuildCsvExport: () -> Pair<String, Int>,
    onImportRawPayload: (String) -> Unit,
    onStatusMessage: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    connectedAccounts: Map<TrackerProvider, ConnectedAccount> = emptyMap(),
    syncingTrackerProviders: Set<TrackerProvider> = emptySet(),
    onConnectTrackerToken: (provider: TrackerProvider, token: String, accountId: String?, username: String?, clientId: String?) -> Unit = { _, _, _, _, _ -> },
    onPrepareTrackerOAuthUrl: (provider: TrackerProvider, clientId: String) -> String? = { _, _ -> null },
    onSyncTracker: (TrackerProvider) -> Unit = {},
    onDisconnectTracker: (TrackerProvider) -> Unit = {},
    onBuildWebhookEndpoints: () -> WebhookEndpoints? = { null },
) {
    val context = LocalContext.current
    val ioScope = rememberCoroutineScope()
    val expressive = LoopaThemeTokens.expressive
    val cascadeController = LocalThemeCascadeController.current
    val prefs = uiState.themePreferences
    val sync = uiState.syncState
    var pendingExportFormat by remember { mutableStateOf("json") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var connectDialogProvider by remember { mutableStateOf<TrackerProvider?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            val exportFormat = pendingExportFormat
            ioScope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val (payload, count) = if (exportFormat == "csv") onBuildCsvExport() else onBuildJsonExport()
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(payload.toByteArray(Charsets.UTF_8))
                        }
                        count
                    }
                }
                result.onSuccess { count ->
                    onStatusMessage(context.getString(R.string.settings_export_success, count))
                }.onFailure { err ->
                    onStatusMessage(context.getString(R.string.settings_portability_error, err.message ?: "IO"))
                }
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            ioScope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    }
                }
                result.onSuccess { raw ->
                    onImportRawPayload(raw)
                }.onFailure { err ->
                    onStatusMessage(context.getString(R.string.settings_portability_error, err.message ?: "IO"))
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .background(MaterialTheme.colorScheme.surface)
            .testTag("settings_lazy_column"),
        contentPadding = PaddingValues(
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 84.dp,
            bottom = contentPadding.calculateBottomPadding() + 116.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Open Editorial Header (Syne)
        item(key = "settings_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_header_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 1. SUPABASE CLOUD ACCOUNT & LWW SYNC
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "account_section") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_account_heading),
                        style = LoopaExpressiveText.MonoMetaLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )

                    if (uiState.authEmail != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = uiState.authEmail,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("settings_account_email"),
                            )
                            Text(
                                text = if (sync.isSyncing) {
                                    stringResource(R.string.settings_account_syncing)
                                } else {
                                    pluralStringResource(
                                        R.plurals.pending_ops_count,
                                        sync.pendingOperationsCount,
                                        sync.pendingOperationsCount,
                                    )
                                },
                                style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onSyncNow,
                                enabled = !uiState.isAuthLoading && !sync.isSyncing,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_account_sync_now"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_account_sync_now))
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                enabled = !uiState.isAuthLoading,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_account_sign_out"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_account_sign_out))
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.settings_account_guest_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text(stringResource(R.string.settings_account_email_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_email_input"),
                        )

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text(stringResource(R.string.settings_account_password_hint)) },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = stringResource(
                                            if (passwordVisible) R.string.settings_account_hide_password
                                            else R.string.settings_account_show_password,
                                        ),
                                    )
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_password_input"),
                        )

                        if (uiState.isAuthLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = stringResource(R.string.settings_account_authenticating),
                                    style = LoopaExpressiveText.MonoMetaLabel,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (!uiState.authError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = uiState.authError,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = { onSignIn(emailInput, passwordInput) },
                                enabled = !uiState.isAuthLoading,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_sign_in_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.settings_account_sign_in),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                            lineHeightStyle = LineHeightStyle(
                                                alignment = LineHeightStyle.Alignment.Center,
                                                trim = LineHeightStyle.Trim.Both,
                                            ),
                                        ),
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { onSignUp(emailInput, passwordInput) },
                                enabled = !uiState.isAuthLoading,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_sign_up_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.settings_account_sign_up),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                            lineHeightStyle = LineHeightStyle(
                                                alignment = LineHeightStyle.Alignment.Center,
                                                trim = LineHeightStyle.Trim.Both,
                                            ),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 2. EXPRESSIVE COLOR WORLDS (Palettes, Theme Mode, Dynamic Color, Duotone)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "expressive_color_worlds") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_theme_heading),
                        style = LoopaExpressiveText.MonoMetaLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 18.dp)
                            .semantics { heading() },
                    )

                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                val fadeWidthPx = 28.dp.toPx()
                                if (size.width > fadeWidthPx) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Black, Color.Transparent),
                                            startX = size.width - fadeWidthPx,
                                            endX = size.width,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                            },
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(ExpressivePalette.entries, key = { it.name }) { palette ->
                            val selected = !prefs.useDynamicColor && prefs.palette == palette
                            val (stageColor, pillColor, accentColor) = paletteSwatchPreview(palette)

                            val swatchOriginRef = remember { com.loopa.ui.components.BoundsRef(Offset.Zero) }
                            val swatchInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    if (cascadeController != null) {
                                        cascadeController.trigger(swatchOriginRef.value) {
                                            onPaletteChange(palette)
                                        }
                                    } else {
                                        onPaletteChange(palette)
                                    }
                                },
                                interactionSource = swatchInteraction,
                                shape = RoundedCornerShape(24.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                modifier = Modifier
                                    .width(144.dp)
                                    .onGloballyPositioned { swatchOriginRef.value = it.boundsInRoot().center }
                                    .expressivePressBounce(swatchInteraction, pressedScale = 0.94f)
                                    .themeCascadeWave()
                                    .semantics {
                                        this.selected = selected
                                        this.role = Role.RadioButton
                                    }
                                    .testTag("palette_swatch_${palette.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(108.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(stageColor)
                                            .padding(10.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .height(10.dp)
                                                        .width(32.dp)
                                                        .clip(CircleShape)
                                                        .background(pillColor),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .height(10.dp)
                                                        .width(22.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White),
                                                )
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp)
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
                                                        .height(12.dp)
                                                        .width(48.dp)
                                                        .clip(CircleShape)
                                                        .background(pillColor.copy(alpha = 0.85f)),
                                                )
                                                if (selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                            .border(1.5.dp, Color.White, CircleShape),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(13.dp),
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
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = prefs.themeMode == mode
                            val modeIconRes = when (mode) {
                                ThemeMode.SYSTEM -> R.drawable.ic_ms_brightness_auto
                                ThemeMode.LIGHT -> R.drawable.ic_ms_light_mode
                                ThemeMode.DARK -> R.drawable.ic_ms_dark_mode
                            }
                            val modeOriginRef = remember { com.loopa.ui.components.BoundsRef(Offset.Zero) }
                            val modeInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    if (cascadeController != null) {
                                        cascadeController.trigger(modeOriginRef.value) {
                                            onThemeModeChange(mode)
                                        }
                                    } else {
                                        onThemeModeChange(mode)
                                    }
                                },
                                interactionSource = modeInteraction,
                                shape = CircleShape,
                                color = if (selected) {
                                    expressive.activePillBg
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (selected) {
                                    expressive.onActivePill
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .onGloballyPositioned { modeOriginRef.value = it.boundsInRoot().center }
                                    .expressivePressBounce(modeInteraction, pressedScale = 0.93f)
                                    .semantics {
                                        this.selected = selected
                                        this.role = Role.RadioButton
                                    }
                                    .testTag("theme_mode_${mode.name.lowercase()}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = painterResource(modeIconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = themeModeLabel(mode),
                                        style = TextStyle(
                                            fontFamily = PlusJakartaSansFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            lineHeight = 13.sp,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                            lineHeightStyle = LineHeightStyle(
                                                alignment = LineHeightStyle.Alignment.Center,
                                                trim = LineHeightStyle.Trim.Both,
                                            ),
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = stringResource(R.string.settings_dynamic_color_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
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

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_duotone_posters_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.settings_duotone_posters_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = uiState.duotonePosters,
                                onCheckedChange = { onToggleDuotone() },
                                modifier = Modifier.testTag("settings_duotone_switch"),
                            )
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 3. DATA PORTABILITY (IMPORT & EXPORT)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "portability_section") {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .themeCascadeWave(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_portability_heading),
                        style = LoopaExpressiveText.MonoMetaLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )

                    Text(
                        text = stringResource(R.string.settings_portability_formats_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_portability_netflix_tip),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PortabilityRow(
                            title = stringResource(R.string.settings_export_json),
                            iconRes = R.drawable.ic_ms_download,
                            shape = segmentedItemShape(0, 3),
                            testTag = "settings_export_json",
                            onClick = {
                                pendingExportFormat = "json"
                                createDocumentLauncher.launch("loopa-watchlist.json")
                            },
                        )
                        PortabilityRow(
                            title = stringResource(R.string.settings_export_csv),
                            iconRes = R.drawable.ic_ms_download,
                            shape = segmentedItemShape(1, 3),
                            testTag = "settings_export_csv",
                            onClick = {
                                pendingExportFormat = "csv"
                                createDocumentLauncher.launch("loopa-watchlist.csv")
                            },
                        )
                        PortabilityRow(
                            title = stringResource(R.string.settings_import_file),
                            iconRes = R.drawable.ic_ms_upload_file,
                            shape = segmentedItemShape(2, 3),
                            testTag = "settings_import_file",
                            onClick = {
                                openDocumentLauncher.launch(arrayOf("application/json", "text/*", "application/xml", "*/*"))
                            },
                        )
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 4. CONNECTED TRACKERS, ANIME APIS & MEDIA SERVER WEBHOOKS
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "connected_trackers_section") {
            val providers = TrackerProvider.entries
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .themeCascadeWave()
                    .testTag("settings_connected_trackers_section"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_trackers_heading),
                        style = LoopaExpressiveText.MonoMetaLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )

                    Text(
                        text = stringResource(R.string.settings_trackers_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        providers.forEachIndexed { index, provider ->
                            val account = connectedAccounts[provider]
                            val isConnected = account?.isConnected == true
                            val isSyncing = provider in syncingTrackerProviders
                            val descRes = when (provider) {
                                TrackerProvider.ANILIST -> R.string.settings_tracker_anilist_desc
                                TrackerProvider.MAL -> R.string.settings_tracker_mal_desc
                                TrackerProvider.KITSU -> R.string.settings_tracker_kitsu_desc
                                TrackerProvider.SIMKL -> R.string.settings_tracker_simkl_desc
                                TrackerProvider.TMDB -> R.string.settings_tracker_tmdb_desc
                                TrackerProvider.MEDIA_SERVER_WEBHOOK -> R.string.settings_tracker_webhook_desc
                            }
                            TrackerProviderRow(
                                provider = provider,
                                description = stringResource(descRes),
                                account = account,
                                isConnected = isConnected,
                                isSyncing = isSyncing,
                                shape = segmentedItemShape(index, providers.size),
                                activePillBg = expressive.activePillBg,
                                onActivePill = expressive.onActivePill,
                                onConnectClick = { connectDialogProvider = provider },
                                onSyncClick = { onSyncTracker(provider) },
                                onDisconnectClick = { onDisconnectTracker(provider) },
                                onCopyWebhookClick = {
                                    val endpoints = onBuildWebhookEndpoints()
                                    val url = endpoints?.genericUrl ?: "https://loopa-ai-proxy.workers.dev/api/webhook/scrobble"
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Loopa Webhook URL", url))
                                    onStatusMessage(context.getString(R.string.settings_tracker_webhook_copied))
                                },
                            )
                        }
                    }

                    // Honest Trakt 2025-2026 API limits note
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_trakt_note"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_tracker_trakt_note_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.settings_tracker_trakt_note_body),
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

    connectDialogProvider?.let { targetProvider ->
        TrackerConnectDialog(
            provider = targetProvider,
            onDismiss = { connectDialogProvider = null },
            onSaveToken = { token, accountId, username, clientId ->
                onConnectTrackerToken(targetProvider, token, accountId, username, clientId)
                connectDialogProvider = null
            },
            onLaunchOAuth = { clientId ->
                val url = onPrepareTrackerOAuthUrl(targetProvider, clientId)
                if (url.isNullOrBlank()) {
                    onStatusMessage(context.getString(R.string.settings_tracker_oauth_unconfigured))
                } else {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.onFailure { err ->
                        onStatusMessage(context.getString(R.string.settings_portability_error, err.message ?: "Browser"))
                    }
                    connectDialogProvider = null
                }
            },
        )
    }
}

@Composable
private fun TrackerProviderRow(
    provider: TrackerProvider,
    description: String,
    account: ConnectedAccount?,
    isConnected: Boolean,
    isSyncing: Boolean,
    shape: RoundedCornerShape,
    activePillBg: Color,
    onActivePill: Color,
    onConnectClick: () -> Unit,
    onSyncClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onCopyWebhookClick: () -> Unit,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tracker_row_${provider.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (provider.isWebhook) Icons.Default.Webhook else Icons.Default.Link,
                        contentDescription = null,
                        tint = if (isConnected || provider.isWebhook) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = provider.displayName,
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = account?.username?.takeIf { it.isNotBlank() && isConnected }
                                ?.let { "@$it · $description" }
                                ?: description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                val chipBg = when {
                    provider.isWebhook -> MaterialTheme.colorScheme.secondaryContainer
                    isConnected -> activePillBg
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val chipFg = when {
                    provider.isWebhook -> MaterialTheme.colorScheme.onSecondaryContainer
                    isConnected -> onActivePill
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = CircleShape,
                    color = chipBg,
                    contentColor = chipFg,
                ) {
                    Text(
                        text = stringResource(
                            when {
                                provider.isWebhook -> R.string.settings_tracker_status_webhook_ready
                                isConnected -> R.string.settings_tracker_status_connected
                                else -> R.string.settings_tracker_status_not_connected
                            },
                        ),
                        style = LoopaExpressiveText.MonoMetaLabel.copy(fontSize = 10.sp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        maxLines = 1,
                    )
                }
            }

            if (!account?.lastSyncSummary.isNullOrBlank()) {
                Text(
                    text = account?.lastSyncSummary.orEmpty(),
                    style = LoopaExpressiveText.MonoMetaLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (provider.isWebhook) {
                    OutlinedButton(
                        onClick = onCopyWebhookClick,
                        shape = CircleShape,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("tracker_copy_webhook_${provider.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_tracker_copy_webhook))
                    }
                } else if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnectClick,
                        enabled = !isSyncing,
                        shape = CircleShape,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("tracker_disconnect_${provider.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_tracker_disconnect))
                    }
                    Button(
                        onClick = onSyncClick,
                        enabled = !isSyncing,
                        shape = CircleShape,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("tracker_sync_${provider.id}"),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(
                                if (isSyncing) R.string.settings_tracker_syncing
                                else R.string.settings_tracker_sync_now,
                            ),
                        )
                    }
                } else {
                    Button(
                        onClick = onConnectClick,
                        shape = CircleShape,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("tracker_connect_${provider.id}"),
                    ) {
                        Text(stringResource(R.string.settings_tracker_connect))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerConnectDialog(
    provider: TrackerProvider,
    onDismiss: () -> Unit,
    onSaveToken: (token: String, accountId: String?, username: String?, clientId: String?) -> Unit,
    onLaunchOAuth: (clientId: String) -> Unit,
) {
    var clientIdInput by remember(provider) { mutableStateOf("") }
    var tokenInput by remember(provider) { mutableStateOf("") }
    var usernameInput by remember(provider) { mutableStateOf("") }
    var showToken by remember(provider) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.settings_tracker_dialog_title, provider.displayName),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = provider.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (provider.supportsOAuth) {
                    OutlinedTextField(
                        value = clientIdInput,
                        onValueChange = { clientIdInput = it },
                        label = { Text("OAuth Client ID (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { onLaunchOAuth(clientIdInput.trim()) },
                        enabled = clientIdInput.isNotBlank(),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_tracker_oauth_btn))
                    }
                    if (clientIdInput.isBlank() && provider.supportsPersonalToken) {
                        Text(
                            text = stringResource(R.string.settings_tracker_oauth_unconfigured),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (provider.supportsPersonalToken) {
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text(stringResource(R.string.settings_tracker_token_label)) },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showToken = !showToken },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Icon(
                                    imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = stringResource(
                                        if (showToken) R.string.settings_account_hide_password
                                        else R.string.settings_account_show_password,
                                    ),
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tracker_token_input_${provider.id}"),
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text(stringResource(R.string.settings_tracker_username_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            if (provider.supportsPersonalToken) {
                Button(
                    onClick = {
                        onSaveToken(
                            tokenInput.trim(),
                            usernameInput.trim().takeIf { it.isNotEmpty() },
                            usernameInput.trim().takeIf { it.isNotEmpty() },
                            clientIdInput.trim().takeIf { it.isNotEmpty() },
                        )
                    },
                    enabled = tokenInput.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tracker_save_token_${provider.id}"),
                ) {
                    Text(stringResource(R.string.settings_tracker_save_token))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(stringResource(R.string.new_collection_cancel))
            }
        },
    )
}

@Composable
private fun PortabilityRow(
    title: String,
    @DrawableRes iconRes: Int,
    shape: RoundedCornerShape,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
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
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
