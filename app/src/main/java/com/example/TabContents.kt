package com.example

import android.content.Context
import android.content.Intent
import android.widget.ImageView
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VaultEntry
import com.example.data.SpeedDialEntry
import com.example.data.VaultFolder
import com.example.ocr.OcrManager
import com.example.ui.components.OrbitEmptyStateCard
import com.example.ui.components.OrbitRadii
import com.example.ui.theme.OrbitNumericStyles
import com.example.ui.theme.OrbitTheme
import com.example.ui.theme.rtlSafeLetterSpacing

@Composable
fun TabSwitcherBar(
    selectedTab: OrbitTab,
    onTabSelected: (OrbitTab) -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val ext = OrbitTheme.colors
    val layoutDirection = LocalLayoutDirection.current
    val allTabs = listOf(
        Tuple4(OrbitTab.LAUNCHER, Icons.Default.Apps, stringResource(id = R.string.tool_launcher_name), ToolsPreferences.KEY_LAUNCHPAD),
        Tuple4(OrbitTab.VAULT, Icons.Default.Lock, stringResource(id = R.string.tool_vault_name), ToolsPreferences.KEY_VAULT),
        Tuple4(OrbitTab.CALCULATOR, Icons.Default.Calculate, stringResource(id = R.string.tool_calc_name), ToolsPreferences.KEY_CALCULATOR),
        Tuple4(OrbitTab.SPEED_DIAL, Icons.Default.Link, stringResource(id = R.string.tool_dial_name), ToolsPreferences.KEY_SPEED_DIAL),
        Tuple4(OrbitTab.BROWSER, Icons.Default.Language, stringResource(id = R.string.tool_browser_name), ToolsPreferences.KEY_BROWSER)
    )

    val activeTabs = allTabs.filter { ToolsPreferences.isToolEnabled(context, it.fourth) }

    // If currently selected tab is disabled, switch to first active tab
    LaunchedEffect(activeTabs) {
        if (activeTabs.isNotEmpty() && activeTabs.none { it.first == selectedTab }) {
            onTabSelected(activeTabs.first().first)
        }
    }

    if (activeTabs.isEmpty()) return

    Row(
        modifier = Modifier
            .fillOuterWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
            .background(ext.cardElevated)
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        activeTabs.forEach { (tab, icon, label, _) ->
            val isSelected = selectedTab == tab
            val displayLabel = remember(label) {
                if (label.contains(" ") && !label.contains("\n")) {
                    label.replaceFirst(" ", "\n")
                } else {
                    label
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(OrbitRadii.control))
                    .background(
                        if (isSelected) {
                            accentColor.copy(alpha = if (ext.isDark) 0.18f else 0.12f)
                        } else {
                            Color.Transparent
                        }
                    )
                    .border(
                        1.dp,
                        if (isSelected) accentColor.copy(alpha = 0.65f) else Color.Transparent,
                        RoundedCornerShape(OrbitRadii.control)
                    )
                    .clickable { onTabSelected(tab) }
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (isSelected) accentColor else ext.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            letterSpacing = rtlSafeLetterSpacing((-0.2).sp, layoutDirection),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) cs.onSurface else ext.inkSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        softWrap = true,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

internal data class Tuple4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun Modifier.fillOuterWidth(): Modifier = this.fillMaxWidth()

@Composable
fun LauncherTabContent(
    isLoading: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filteredApps: List<AppInfo>,
    favoriteApps: List<AppInfo>,
    regularApps: List<AppInfo>,
    onToggleFavorite: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
    sortedAlphabetically: Boolean,
    explanationReason: String,
    accentColor: Color
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val ext = OrbitTheme.colors
    val layoutDirection = LocalLayoutDirection.current
    var isWarningDismissed by remember { mutableStateOf(ThemePreferences.isUsageWarningDismissed(context)) }
    val isSearching = searchQuery.isNotBlank()
    val favoritePackageSet = remember(favoriteApps) { favoriteApps.map { it.packageName }.toSet() }
    val displayedApps = if (isSearching) filteredApps else regularApps
    val displayedCount = if (isSearching) filteredApps.size else regularApps.size

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(6.dp))

        // Sorting Subtitle / Explanation Banner
        if (sortedAlphabetically && !isSearching && explanationReason.isNotBlank() && !isWarningDismissed) {
            AnimatedVisibility(
                visible = !isWarningDismissed,
                enter = fadeIn(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(ext.statusDanger.copy(alpha = if (ext.isDark) 0.14f else 0.10f))
                        .border(1.dp, ext.statusDanger.copy(alpha = 0.4f), RoundedCornerShape(OrbitRadii.control))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = stringResource(id = R.string.cd_alert),
                        tint = ext.statusDanger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = explanationReason,
                        color = cs.onSurface,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            isWarningDismissed = true
                            ThemePreferences.setUsageWarningDismissed(context, true)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_permission_warning_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(id = R.string.dismiss_permission_warning),
                            tint = ext.statusDanger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        if (!isSearching) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.8f))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (sortedAlphabetically) {
                        stringResource(id = R.string.overlay_apps_a_z)
                    } else {
                        stringResource(id = R.string.overlay_most_used)
                    },
                    color = ext.inkSecondary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = rtlSafeLetterSpacing(0.3.sp, layoutDirection)
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Search Bar Input Field
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                .background(ext.cardElevated)
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            accentColor.copy(alpha = 0.45f),
                            ext.borderSubtle
                        )
                    ),
                    shape = RoundedCornerShape(OrbitRadii.cardMedium)
                )
        ) {
            TextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        stringResource(id = R.string.overlay_search_placeholder),
                        color = ext.inkMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = cs.onSurface
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = cs.onSurface,
                    unfocusedTextColor = cs.onSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                singleLine = true,
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = if (ext.isDark) 0.16f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(id = R.string.cd_search),
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(OrbitRadii.badge))
                                    .background(accentColor.copy(alpha = 0.18f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${filteredApps.size}",
                                    color = accentColor,
                                    style = OrbitNumericStyles.metricCompact
                                )
                            }
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(id = R.string.cd_clear_search),
                                    tint = ext.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isLoading) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = accentColor,
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp
                )
            }
        } else if (isSearching && filteredApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                OrbitEmptyStateCard(
                    icon = Icons.Default.Search,
                    title = stringResource(id = R.string.overlay_no_matching),
                    description = "",
                    iconTint = accentColor
                )
            }
        } else {
            // High-performance Lazy Grid with unique item keys and contentType
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Section: Favorites (Show only when not searching)
                if (favoriteApps.isNotEmpty() && !isSearching) {
                    item(span = { GridItemSpan(4) }, key = "header_favorites") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ext.favoriteGold.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = ext.favoriteGold,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = stringResource(id = R.string.overlay_favorites).uppercase(),
                                color = ext.favoriteGold,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = rtlSafeLetterSpacing(1.1.sp, layoutDirection)
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ext.favoriteGold.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = "${favoriteApps.size}",
                                    color = ext.favoriteGold,
                                    style = OrbitNumericStyles.metricCompact,
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                ext.favoriteGold.copy(alpha = 0.35f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }
                    }

                    items(
                        items = favoriteApps,
                        key = { "fav_${it.packageName}" },
                        contentType = { "app" }
                    ) { app ->
                        AppGridItem(
                            app = app,
                            isFavorite = true,
                            accentColor = accentColor,
                            onToggleFavorite = { onToggleFavorite(app) },
                            onClick = {
                                val pm = context.packageManager
                                val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                                if (launchIntent != null) {
                                    context.startActivity(launchIntent)
                                    onDismiss()
                                } else {
                                    Toast.makeText(context, context.getString(R.string.overlay_cannot_open), Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }

                    item(span = { GridItemSpan(4) }, key = "spacer_favorites") {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }

                // Section: Regular or Filtered Apps
                item(
                    span = { GridItemSpan(4) },
                    key = if (isSearching) "header_search" else "header_regular"
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(accentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSearching) Icons.Default.Search else Icons.Default.Apps,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = if (isSearching) stringResource(id = R.string.overlay_search_results).uppercase() else stringResource(id = R.string.overlay_all_apps).uppercase(),
                            color = accentColor,
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = rtlSafeLetterSpacing(1.1.sp, layoutDirection)
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accentColor.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = "$displayedCount",
                                color = accentColor,
                                style = OrbitNumericStyles.metricCompact,
                                fontSize = 10.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            accentColor.copy(alpha = 0.35f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }

                items(
                    items = displayedApps,
                    key = { "app_${it.packageName}" },
                    contentType = { "app" }
                ) { app ->
                    AppGridItem(
                        app = app,
                        isFavorite = if (isSearching) favoritePackageSet.contains(app.packageName) else false,
                        accentColor = accentColor,
                        onToggleFavorite = { onToggleFavorite(app) },
                        onClick = {
                            val pm = context.packageManager
                            val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                            if (launchIntent != null) {
                                context.startActivity(launchIntent)
                                onDismiss()
                            } else {
                                Toast.makeText(context, context.getString(R.string.overlay_cannot_open), Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultTabContent(
    vaultText: String,
    onVaultTextChange: (String) -> Unit,
    savedEntries: List<VaultEntry>,
    folders: List<VaultFolder>,
    currentFolderId: Long?,
    currentFolderName: String,
    onCurrentFolderIdChange: (Long?) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (VaultFolder) -> Unit,
    onSaveEntry: () -> Unit,
    onDeleteEntry: (VaultEntry) -> Unit,
    editingEntry: com.example.data.VaultEntry?,
    onStartEditing: (com.example.data.VaultEntry?) -> Unit,
    accentColor: Color,
    /**
     * Invoked when the user taps the "Scan Screen" button. The host (OverlayActivity)
     * is responsible for showing the ScreenCaptureOverlay and kicking off the
     * MediaProjection + OCR flow. The Vault tab itself does NOT touch MediaProjection
     * or Tesseract — separation of concerns.
     */
    onScanScreen: () -> Unit = {}
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val ext = OrbitTheme.colors
    val layoutDirection = LocalLayoutDirection.current
    val isModelDownloaded by OcrManager.isModelDownloaded.collectAsState()
    val isDownloading by OcrManager.isDownloading.collectAsState()

    var isCreatingFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    val isImeVisible = WindowInsets.isImeVisible
    val listState = rememberLazyListState()

    LaunchedEffect(editingEntry) {
        if (editingEntry != null) {
            listState.animateScrollToItem(0)
        }
    }
    LaunchedEffect(isCreatingFolder) {
        if (isCreatingFolder) {
            listState.animateScrollToItem(2)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Edit Mode Header Info
        if (editingEntry != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.badge))
                        .background(accentColor.copy(alpha = 0.12f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(OrbitRadii.badge))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(id = R.string.editing_saved_note),
                        color = accentColor,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = stringResource(id = R.string.cancel_edit),
                        color = ext.statusDanger,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onStartEditing(null) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Scanner Section: Compact pill when soft keyboard is up, or full optical deck when idle
        item {
            if (isImeVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(ext.cardElevated)
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(OrbitRadii.control))
                        .clickable(enabled = !isDownloading) {
                            if (isModelDownloaded) {
                                onScanScreen()
                            } else {
                                OcrManager.checkModelStatus()
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DocumentScanner,
                            contentDescription = stringResource(id = R.string.cd_screen_scan),
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(id = R.string.scan_screen_compact),
                            color = cs.onSurface,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(
                        text = if (isDownloading) stringResource(id = R.string.ocr_downloading) else if (!isModelDownloaded) stringResource(id = R.string.ocr_not_ready) else stringResource(id = R.string.vault_ocr_badge),
                        color = accentColor,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(accentColor, CircleShape)
                            )
                            Text(
                                text = stringResource(id = R.string.screen_optics),
                                color = accentColor,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = rtlSafeLetterSpacing(1.1.sp, layoutDirection)
                                )
                            )
                        }

                        Text(
                            text = stringResource(id = R.string.latin_only),
                            color = ext.inkMuted,
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = rtlSafeLetterSpacing(0.4.sp, layoutDirection)
                            )
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                            .background(ext.cardElevated)
                            .border(
                                width = 1.dp,
                                color = ext.borderSubtle,
                                shape = RoundedCornerShape(OrbitRadii.cardMedium)
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(44.dp)
                                    .background(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                accentColor,
                                                accentColor.copy(alpha = 0.25f)
                                            )
                                        ),
                                        shape = RoundedCornerShape(2.dp)
                                    )
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = stringResource(id = R.string.ocr_screen_capture),
                                    color = cs.onSurface,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val statusText = if (isDownloading) {
                                    stringResource(id = R.string.ocr_downloading)
                                } else if (!isModelDownloaded) {
                                    stringResource(id = R.string.ocr_not_ready)
                                } else {
                                    stringResource(id = R.string.ocr_extract_desc)
                                }
                                val statusColor = if (isDownloading) {
                                    accentColor
                                } else if (!isModelDownloaded) {
                                    ext.statusWarning
                                } else {
                                    ext.inkSecondary
                                }
                                Text(
                                    text = statusText,
                                    color = statusColor,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val shutterScale by animateFloatAsState(
                            targetValue = if (isPressed && !isDownloading) 0.90f else 1.0f,
                            label = "ShutterScaleAnimation"
                        )
                        val shutterBgColor by animateColorAsState(
                            targetValue = if (isPressed && !isDownloading) accentColor.copy(alpha = 0.30f) else accentColor.copy(alpha = if (ext.isDark) 0.16f else 0.12f),
                            label = "ShutterBgAnimation"
                        )
                        val shutterBorderColor by animateColorAsState(
                            targetValue = if (isPressed && !isDownloading) accentColor else accentColor.copy(alpha = 0.5f),
                            label = "ShutterBorderAnimation"
                        )

                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = shutterScale
                                    scaleY = shutterScale
                                }
                                .size(52.dp)
                                .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                                .background(shutterBgColor)
                                .border(
                                    width = 1.dp,
                                    color = shutterBorderColor,
                                    shape = RoundedCornerShape(OrbitRadii.cardMedium)
                                )
                                .clickable(
                                    enabled = !isDownloading,
                                    interactionSource = interactionSource,
                                    indication = androidx.compose.foundation.LocalIndication.current,
                                    onClick = {
                                        if (isModelDownloaded) {
                                            onScanScreen()
                                        } else {
                                            OcrManager.checkModelStatus()
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .border(
                                        width = 1.dp,
                                        color = accentColor.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(
                                        color = accentColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else if (!isModelDownloaded) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = stringResource(id = R.string.cd_download_ocr_model),
                                        tint = accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.DocumentScanner,
                                        contentDescription = stringResource(id = R.string.cd_trigger_screen_scan),
                                        tint = accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(OrbitRadii.badge))
                            .background(ext.card)
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.badge))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(id = R.string.cd_info_icon),
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.ocr_english_only),
                            color = ext.inkSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Compose section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = vaultText,
                    onValueChange = onVaultTextChange,
                    placeholder = {
                        Text(
                            stringResource(id = R.string.write_quick_note_hint),
                            color = ext.inkMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = ext.cardElevated,
                        unfocusedContainerColor = ext.cardElevated,
                        focusedIndicatorColor = accentColor,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = cs.onSurface,
                        unfocusedTextColor = cs.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(80.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control)),
                    maxLines = 4
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onSaveEntry,
                    enabled = vaultText.isNotBlank(),
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(
                            if (vaultText.isNotBlank()) accentColor else ext.cardElevated,
                            RoundedCornerShape(OrbitRadii.control)
                        )
                        .border(
                            1.dp,
                            if (vaultText.isNotBlank()) accentColor else ext.borderSubtle,
                            RoundedCornerShape(OrbitRadii.control)
                        )
                ) {
                    Icon(
                        imageVector = if (editingEntry != null) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = if (editingEntry != null) stringResource(id = R.string.update_note) else stringResource(id = R.string.save_note),
                        tint = if (vaultText.isNotBlank()) cs.onPrimary else ext.inkMuted
                    )
                }
            }
        }

        // Folders Section Header and Controls
        if (currentFolderId == null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(id = R.string.vault_folders),
                        color = accentColor,
                        style = MaterialTheme.typography.titleSmall
                    )

                    IconButton(
                        onClick = { isCreatingFolder = !isCreatingFolder },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isCreatingFolder) Icons.Default.Close else Icons.Default.CreateNewFolder,
                            contentDescription = stringResource(id = R.string.cd_new_folder),
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (isCreatingFolder) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            placeholder = {
                                Text(
                                    stringResource(id = R.string.folder_name_hint),
                                    color = ext.inkMuted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = ext.cardElevated,
                                unfocusedContainerColor = ext.cardElevated,
                                focusedIndicatorColor = accentColor,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = cs.onSurface,
                                unfocusedTextColor = cs.onSurface
                            ),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(OrbitRadii.control))
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control)),
                            singleLine = true
                        )
                        IconButton(
                            onClick = {
                                if (newFolderName.isNotBlank()) {
                                    onCreateFolder(newFolderName)
                                    newFolderName = ""
                                    isCreatingFolder = false
                                }
                            },
                            enabled = newFolderName.isNotBlank(),
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(OrbitRadii.control))
                                .background(
                                    if (newFolderName.isNotBlank()) accentColor else ext.cardElevated,
                                    RoundedCornerShape(OrbitRadii.control)
                                )
                                .border(
                                    1.dp,
                                    if (newFolderName.isNotBlank()) accentColor else ext.borderSubtle,
                                    RoundedCornerShape(OrbitRadii.control)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(id = R.string.cd_create_folder),
                                tint = if (newFolderName.isNotBlank()) cs.onPrimary else ext.inkMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // Folder Breadcrumbs Back Navigation Bar
            item {
                val resolvedFolderName = currentFolderName.ifBlank { stringResource(id = R.string.vault_root_label) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(OrbitRadii.badge))
                        .clickable { onCurrentFolderIdChange(null) }
                        .background(accentColor.copy(alpha = 0.12f), RoundedCornerShape(OrbitRadii.badge))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(OrbitRadii.badge))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(id = R.string.back),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.root_folder_prefix, resolvedFolderName),
                        color = cs.onSurface,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }

        // Main List Content (Folders & Notes)
        if (currentFolderId == null && folders.isEmpty() && savedEntries.isEmpty()) {
            item {
                OrbitEmptyStateCard(
                    icon = Icons.Default.Lock,
                    title = stringResource(id = R.string.tool_vault_name),
                    description = stringResource(id = R.string.vault_empty_msg),
                    iconTint = accentColor
                )
            }
        } else if (currentFolderId != null && savedEntries.isEmpty()) {
            item {
                OrbitEmptyStateCard(
                    icon = Icons.Default.Folder,
                    title = currentFolderName.ifBlank { stringResource(id = R.string.vault_root_label) },
                    description = stringResource(id = R.string.folder_empty_msg),
                    iconTint = accentColor
                )
            }
        } else {
            // 1. Folders List (only shown in Root view)
            if (currentFolderId == null && folders.isNotEmpty()) {
                items(folders) { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .clickable { onCurrentFolderIdChange(folder.id) }
                            .background(ext.cardElevated, RoundedCornerShape(OrbitRadii.control))
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control))
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = stringResource(id = R.string.cd_folder),
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = folder.name,
                            color = cs.onSurface,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onDeleteFolder(folder) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(id = R.string.cd_delete_folder),
                                tint = ext.statusDanger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Header for Notes when both exist in Root view
            if (currentFolderId == null && folders.isNotEmpty() && savedEntries.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(id = R.string.root_notes),
                        color = accentColor,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
            }

            // 2. Notes / Entries List
            items(savedEntries) { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.cardElevated, RoundedCornerShape(OrbitRadii.control))
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control))
                        .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        // Source badges
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            if (entry.source == "OCR") {
                                Box(
                                    modifier = Modifier
                                        .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                        .border(0.5.dp, accentColor, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = stringResource(id = R.string.cd_ocr_badge),
                                            tint = accentColor,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = stringResource(id = R.string.vault_ocr_badge),
                                            color = accentColor,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .background(ext.card, RoundedCornerShape(6.dp))
                                        .border(0.5.dp, ext.borderSubtle, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.vault_manual_badge),
                                        color = ext.inkSecondary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }

                        Text(
                            text = entry.content,
                            color = cs.onSurface,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = { onStartEditing(entry) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(id = R.string.cd_edit_note),
                            tint = accentColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clipData = android.content.ClipData.newPlainText(
                                context.getString(R.string.clip_label_vault_note),
                                entry.content
                            )
                            clipboardManager.setPrimaryClip(clipData)
                            Toast.makeText(context, context.getString(R.string.copied_to_clipboard), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(id = R.string.cd_copy_entry),
                            tint = accentColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = { onDeleteEntry(entry) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(id = R.string.cd_delete_entry),
                            tint = ext.statusDanger,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CalculatorTabContent(
    calculatorInput: String,
    onCalculatorInputChange: (String) -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val ext = OrbitTheme.colors
    var resultText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }

    // Synchronously parse and evaluate the live input expression
    LaunchedEffect(calculatorInput) {
        if (calculatorInput.isBlank()) {
            resultText = ""
            errorText = ""
            return@LaunchedEffect
        }
        try {
            val res = ExpressionEvaluator.evaluate(calculatorInput)
            // Format nice result: omit decimal if it's a whole number
            resultText = if (res % 1 == 0.0) {
                res.toLong().toString()
            } else {
                String.format("%.4f", res).trimEnd('0').trimEnd('.')
            }
            errorText = ""
        } catch (e: Exception) {
            resultText = ""
            errorText = e.message ?: context.getString(R.string.invalid_expression)
        }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.floating_calculator),
                color = accentColor,
                style = MaterialTheme.typography.titleSmall
            )
            if (resultText.isNotEmpty() && errorText.isEmpty()) {
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = android.content.ClipData.newPlainText(
                            context.getString(R.string.clip_label_calc_result),
                            resultText
                        )
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, context.getString(R.string.copied_to_clipboard), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = stringResource(id = R.string.cd_copy_result),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Force LTR on Calculator Display & Keypad so Arabic RTL never mirrors arithmetic
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Display Card (Input and live result)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                        .background(ext.cardElevated)
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TextField(
                            value = calculatorInput,
                            onValueChange = onCalculatorInputChange,
                            placeholder = {
                                Text(
                                    stringResource(id = R.string.calc_hint),
                                    color = ext.inkMuted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = cs.onSurface,
                                unfocusedTextColor = cs.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = OrbitNumericStyles.metricReadout.copy(
                                fontSize = 17.sp,
                                textAlign = TextAlign.End,
                                textDirection = TextDirection.Ltr,
                                color = cs.onSurface
                            ),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        if (errorText.isNotEmpty()) {
                            Text(
                                text = errorText,
                                color = ext.statusDanger,
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                text = resultText.ifEmpty { "0" },
                                color = if (resultText.isNotEmpty()) accentColor else ext.inkMuted,
                                style = OrbitNumericStyles.heroTotal.copy(
                                    fontSize = 26.sp,
                                    textAlign = TextAlign.End,
                                    textDirection = TextDirection.Ltr
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 5-Row Calculator Keypad Grid
                val buttonRows = listOf(
                    listOf("C", "(", ")", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "−"),
                    listOf("1", "2", "3", "+"),
                    listOf("0", ".", "⌫", "=")
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (row in buttonRows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (btn in row) {
                                val isOperator = btn in listOf("÷", "×", "−", "+")
                                val isClear = btn == "C"
                                val isBackspace = btn == "⌫"
                                val isEquals = btn == "="

                                val containerColor = when {
                                    isEquals -> accentColor
                                    isOperator -> accentColor.copy(alpha = if (ext.isDark) 0.18f else 0.14f)
                                    isClear -> ext.statusDanger.copy(alpha = if (ext.isDark) 0.16f else 0.12f)
                                    isBackspace -> ext.cardElevated
                                    else -> ext.card
                                }

                                val contentColor = when {
                                    isEquals -> cs.onPrimary
                                    isOperator -> accentColor
                                    isClear -> ext.statusDanger
                                    else -> cs.onSurface
                                }

                                val borderColor = when {
                                    isEquals -> accentColor
                                    isOperator -> accentColor.copy(alpha = 0.45f)
                                    isClear -> ext.statusDanger.copy(alpha = 0.4f)
                                    else -> ext.borderSubtle
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(OrbitRadii.control))
                                        .background(containerColor)
                                        .border(1.dp, borderColor, RoundedCornerShape(OrbitRadii.control))
                                        .clickable {
                                            when (btn) {
                                                "C" -> onCalculatorInputChange("")
                                                "⌫" -> {
                                                    if (calculatorInput.isNotEmpty()) {
                                                        onCalculatorInputChange(calculatorInput.dropLast(1))
                                                    }
                                                }
                                                "=" -> {
                                                    if (resultText.isNotEmpty() && errorText.isEmpty()) {
                                                        onCalculatorInputChange(resultText)
                                                    }
                                                }
                                                else -> onCalculatorInputChange(calculatorInput + btn)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isBackspace) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = stringResource(id = R.string.cd_backspace),
                                            tint = contentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = btn,
                                            color = contentColor,
                                            style = OrbitNumericStyles.metricReadout.copy(
                                                fontSize = if (isOperator || isEquals) 19.sp else 17.sp,
                                                fontWeight = if (isEquals || isOperator) FontWeight.Bold else FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpeedDialTabContent(
    speedDialLabel: String,
    onSpeedDialLabelChange: (String) -> Unit,
    speedDialUrl: String,
    onSpeedDialUrlChange: (String) -> Unit,
    speedDialEntries: List<SpeedDialEntry>,
    onSaveLink: () -> Unit,
    onDeleteLink: (SpeedDialEntry) -> Unit,
    accentColor: Color,
    onOpenInFloatingWebView: (String) -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val ext = OrbitTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp)
    ) {
        // Inline layout to Add a link
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                TextField(
                    value = speedDialLabel,
                    onValueChange = onSpeedDialLabelChange,
                    placeholder = {
                        Text(
                            stringResource(id = R.string.label_hint),
                            color = ext.inkMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = ext.cardElevated,
                        unfocusedContainerColor = ext.cardElevated,
                        focusedIndicatorColor = accentColor,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = cs.onSurface,
                        unfocusedTextColor = cs.onSurface
                    ),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control)),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextField(
                    value = speedDialUrl,
                    onValueChange = onSpeedDialUrlChange,
                    placeholder = {
                        Text(
                            stringResource(id = R.string.url_hint),
                            color = ext.inkMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = ext.cardElevated,
                        unfocusedContainerColor = ext.cardElevated,
                        focusedIndicatorColor = accentColor,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = cs.onSurface,
                        unfocusedTextColor = cs.onSurface
                    ),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = cs.onSurface,
                        textDirection = TextDirection.Ltr
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control)),
                    singleLine = true
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            val canSaveLink = speedDialLabel.isNotBlank() && speedDialUrl.isNotBlank()
            IconButton(
                onClick = onSaveLink,
                enabled = canSaveLink,
                modifier = Modifier
                    .width(56.dp)
                    .height(112.dp)
                    .clip(RoundedCornerShape(OrbitRadii.control))
                    .background(
                        if (canSaveLink) accentColor else ext.cardElevated,
                        RoundedCornerShape(OrbitRadii.control)
                    )
                    .border(
                        1.dp,
                        if (canSaveLink) accentColor else ext.borderSubtle,
                        RoundedCornerShape(OrbitRadii.control)
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(id = R.string.cd_add_link),
                    tint = if (canSaveLink) cs.onPrimary else ext.inkMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.speed_dial_tip),
                color = ext.inkSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (speedDialEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                OrbitEmptyStateCard(
                    icon = Icons.Default.Link,
                    title = stringResource(id = R.string.tool_dial_name),
                    description = stringResource(id = R.string.no_links_yet),
                    iconTint = accentColor
                )
            }
        } else {
            // Display links in 4 columns like app icons
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(speedDialEntries) { entry ->
                    val formattedUrl = remember(entry.url) {
                        if (!entry.url.startsWith("http://") && !entry.url.startsWith("https://")) {
                            "https://${entry.url}"
                        } else {
                            entry.url
                        }
                    }
                    val itemInteractionSource = remember { MutableInteractionSource() }
                    val isItemPressed by itemInteractionSource.collectIsPressedAsState()
                    val itemScale by animateFloatAsState(
                        targetValue = if (isItemPressed) 0.88f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
                        label = "SpeedDialPressScale"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                            .combinedClickable(
                                interactionSource = itemInteractionSource,
                                indication = null,
                                onClick = {
                                    onOpenInFloatingWebView(formattedUrl)
                                },
                                onLongClick = {
                                    try {
                                        Toast.makeText(context, context.getString(R.string.opening_external_browser), Toast.LENGTH_SHORT).show()
                                        val uri = Uri.parse(formattedUrl)
                                        val customTabsIntent = CustomTabsIntent.Builder()
                                            .setShowTitle(true)
                                            .build()
                                        customTabsIntent.launchUrl(context, uri)
                                    } catch (e: Exception) {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(formattedUrl)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        } catch (ex: Exception) {
                                            Toast.makeText(context, context.getString(R.string.invalid_link, entry.url), Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                                    .background(ext.cardElevated)
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(
                                            listOf(
                                                accentColor.copy(alpha = 0.55f),
                                                ext.borderSubtle
                                            )
                                        ),
                                        shape = RoundedCornerShape(OrbitRadii.cardMedium)
                                    )
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val letter = entry.label.trim().firstOrNull()?.uppercase() ?: "W"
                                Text(
                                    text = letter.toString(),
                                    color = accentColor,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    letterSpacing = 0.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                color = cs.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Small close/delete button overlayed on top right
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-4).dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(ext.card)
                                .border(1.dp, ext.statusDanger.copy(alpha = 0.5f), CircleShape)
                                .clickable { onDeleteLink(entry) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(id = R.string.cd_delete_entry),
                                tint = ext.statusDanger,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

