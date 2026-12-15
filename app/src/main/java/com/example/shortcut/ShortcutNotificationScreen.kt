package com.example.shortcut

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.AppCache
import com.example.AppInfo
import com.example.R
import com.example.ui.components.OrbitEmptyStateCard
import com.example.ui.components.OrbitRadii
import com.example.ui.components.OrbitScreenHeader
import com.example.ui.components.OrbitSectionCard
import com.example.ui.theme.OrbitNumericStyles
import com.example.ui.theme.OrbitTheme
import com.example.ui.theme.rtlSafeLetterSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PreviewDisplayMode {
    COLLAPSED,
    EXPANDED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutNotificationScreen(
    onDismiss: (() -> Unit)? = null,
    onRequestNotificationPermission: () -> Unit,
    isNotificationPermissionGranted: Boolean,
    isEmbedded: Boolean = false
) {
    val context = LocalContext.current
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme

    var allShortcuts by remember { mutableStateOf(ShortcutNotificationPreferences.getAllShortcuts(context)) }
    var editingShortcut by remember { mutableStateOf<ShortcutItem?>(null) }
    var shortcutToDelete by remember { mutableStateOf<ShortcutItem?>(null) }

    var installedApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val apps = AppCache.getApps(context)
            withContext(Dispatchers.Main) {
                installedApps = apps
            }
        }
    }

    fun refreshShortcuts() {
        allShortcuts = ShortcutNotificationPreferences.getAllShortcuts(context)
    }

    LaunchedEffect(Unit) {
        ShortcutNotificationPreferences.shortcutsUpdateEvent.collect {
            refreshShortcuts()
        }
    }

    Box(
        modifier = if (isEmbedded) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxSize()
                .background(cs.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        }
    ) {
        if (editingShortcut == null) {
            ShortcutsListContent(
                shortcuts = allShortcuts,
                installedApps = installedApps,
                isNotificationPermissionGranted = isNotificationPermissionGranted,
                onRequestNotificationPermission = onRequestNotificationPermission,
                isEmbedded = isEmbedded,
                onDismiss = onDismiss,
                onAddNewShortcut = {
                    val newShortcut = ShortcutNotificationPreferences.createNewShortcut(context)
                    editingShortcut = newShortcut
                },
                onEditShortcut = { shortcut ->
                    editingShortcut = shortcut
                },
                onToggleShortcut = { shortcut, enabled ->
                    if (enabled) {
                        if (shortcut.isLocked) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.shortcut_locked_must_unlock),
                                Toast.LENGTH_SHORT
                            ).show()
                            return@ShortcutsListContent
                        }
                        if (!isNotificationPermissionGranted) {
                            onRequestNotificationPermission()
                            Toast.makeText(
                                context,
                                context.getString(R.string.permission_notification_required),
                                Toast.LENGTH_SHORT
                            ).show()
                            return@ShortcutsListContent
                        }
                    }
                    ShortcutNotificationPreferences.setShortcutEnabled(context, shortcut.id, enabled)
                    ShortcutNotificationManager.syncServiceState(context)
                    refreshShortcuts()
                    val message = if (enabled) {
                        context.getString(R.string.shortcut_notif_active_status)
                    } else {
                        context.getString(R.string.shortcut_notif_muted_status)
                    }
                    Toast.makeText(context, "${shortcut.displayTitle(context)}: $message", Toast.LENGTH_SHORT).show()
                },
                onToggleLockShortcut = { shortcut, locked ->
                    ShortcutNotificationPreferences.setShortcutLocked(context, shortcut.id, locked)
                    ShortcutNotificationManager.syncServiceState(context)
                    refreshShortcuts()
                    val msg = if (locked) {
                        context.getString(R.string.shortcut_killed_locked_toast)
                    } else {
                        context.getString(R.string.shortcut_unlocked_toast)
                    }
                    Toast.makeText(context, "${shortcut.displayTitle(context)}: $msg", Toast.LENGTH_SHORT).show()
                },
                onDeleteShortcut = { shortcut ->
                    shortcutToDelete = shortcut
                }
            )
        } else {
            ShortcutEditorContent(
                initialItem = editingShortcut!!,
                installedApps = installedApps,
                isNotificationPermissionGranted = isNotificationPermissionGranted,
                onRequestNotificationPermission = onRequestNotificationPermission,
                isEmbedded = isEmbedded,
                onBackToList = {
                    editingShortcut = null
                    refreshShortcuts()
                },
                onSave = { savedItem ->
                    ShortcutNotificationPreferences.saveShortcut(context, savedItem)
                    ShortcutNotificationManager.syncServiceState(context)
                    refreshShortcuts()
                    Toast.makeText(
                        context,
                        context.getString(R.string.shortcut_notif_saved_toast),
                        Toast.LENGTH_SHORT
                    ).show()
                    editingShortcut = null
                },
                onDelete = { itemToDelete ->
                    ShortcutNotificationPreferences.deleteShortcut(context, itemToDelete.id)
                    ShortcutNotificationManager.syncServiceState(context)
                    refreshShortcuts()
                    Toast.makeText(context, context.getString(R.string.shortcut_notif_deleted_toast), Toast.LENGTH_SHORT).show()
                    editingShortcut = null
                }
            )
        }

        if (shortcutToDelete != null) {
            val item = shortcutToDelete!!
            AlertDialog(
                onDismissRequest = { shortcutToDelete = null },
                title = {
                    Text(
                        text = stringResource(R.string.shortcut_notif_delete_confirm_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.shortcut_notif_delete_confirm_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            ShortcutNotificationPreferences.deleteShortcut(context, item.id)
                            ShortcutNotificationManager.syncServiceState(context)
                            refreshShortcuts()
                            shortcutToDelete = null
                            Toast.makeText(context, context.getString(R.string.shortcut_notif_deleted_toast), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.statusDanger,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            stringResource(R.string.shortcut_notif_delete),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { shortcutToDelete = null },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            stringResource(R.string.cancel),
                            color = cs.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                },
                containerColor = cs.surfaceContainerHighest,
                shape = RoundedCornerShape(OrbitRadii.cardLarge)
            )
        }
    }
}

@Composable
private fun ShortcutsListContent(
    shortcuts: List<ShortcutItem>,
    installedApps: List<AppInfo>,
    isNotificationPermissionGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    isEmbedded: Boolean,
    onDismiss: (() -> Unit)?,
    onAddNewShortcut: () -> Unit,
    onEditShortcut: (ShortcutItem) -> Unit,
    onToggleShortcut: (ShortcutItem, Boolean) -> Unit,
    onToggleLockShortcut: (ShortcutItem, Boolean) -> Unit,
    onDeleteShortcut: (ShortcutItem) -> Unit
) {
    val scrollState = rememberScrollState()
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val accent = cs.primary
    val inkLight = cs.onSurface
    val inkDim = cs.onSurfaceVariant

    val validShortcuts = shortcuts.filter { it.packageName.isNotBlank() }
    val activeCount = validShortcuts.count { it.isEnabled }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = if (isEmbedded) 0.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!isEmbedded) {
            Spacer(modifier = Modifier.height(16.dp))

            OrbitScreenHeader(
                eyebrow = stringResource(R.string.shortcut_notif_track),
                title = stringResource(R.string.shortcut_notif_manage_title),
                eyebrowColor = accent,
                trailing = if (onDismiss != null) {
                    {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(OrbitRadii.control))
                                .background(ext.cardElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear),
                                tint = inkLight
                            )
                        }
                    }
                } else null
            )

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Notification Permission Warning Card
        if (!isNotificationPermissionGranted) {
            OrbitSectionCard(
                modifier = Modifier.clickable { onRequestNotificationPermission() },
                containerColor = ext.statusWarning.copy(alpha = if (ext.isDark) 0.14f else 0.10f),
                borderColor = ext.statusWarning.copy(alpha = 0.55f),
                cornerRadius = OrbitRadii.cardMedium,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ext.statusWarning.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = ext.statusWarning,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.shortcut_notif_permission_required_title),
                            color = inkLight,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.shortcut_notif_permission_required_desc),
                            color = inkDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = ext.statusWarning,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Overview Summary & Add Button Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.shortcut_notif_section_header),
                    color = inkDim,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = rtlSafeLetterSpacing(0.9.sp, layoutDirection)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (activeCount > 0) accent.copy(alpha = 0.14f) else ext.cardElevated)
                        .border(1.dp, if (activeCount > 0) accent.copy(alpha = 0.4f) else ext.borderSubtle, RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.shortcut_notif_count_summary, activeCount, validShortcuts.size),
                        color = if (activeCount > 0) accent else inkDim,
                        style = OrbitNumericStyles.metricCompact
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onAddNewShortcut,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = cs.onPrimary
                ),
                shape = RoundedCornerShape(OrbitRadii.control),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.shortcut_notif_add_btn),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (validShortcuts.isEmpty()) {
            OrbitEmptyStateCard(
                icon = Icons.Default.AddCircleOutline,
                title = stringResource(R.string.shortcut_notif_empty_title),
                description = stringResource(R.string.shortcut_notif_empty_desc),
                iconTint = accent,
                primaryActionLabel = stringResource(R.string.shortcut_notif_btn_create_first),
                onPrimaryAction = onAddNewShortcut
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                validShortcuts.forEach { shortcut ->
                    val appInfo = remember(shortcut.packageName, installedApps) {
                        installedApps.find { it.packageName == shortcut.packageName }
                    }

                    ShortcutItemCard(
                        shortcut = shortcut,
                        appInfo = appInfo,
                        accentColor = accent,
                        isNotificationPermissionGranted = isNotificationPermissionGranted,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onToggle = { enabled -> onToggleShortcut(shortcut, enabled) },
                        onToggleLock = { locked -> onToggleLockShortcut(shortcut, locked) },
                        onEdit = { onEditShortcut(shortcut) },
                        onDelete = { onDeleteShortcut(shortcut) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(36.dp))
    }
}

@Composable
private fun ShortcutItemCard(
    shortcut: ShortcutItem,
    appInfo: AppInfo?,
    accentColor: Color,
    isNotificationPermissionGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onToggleLock: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val inkDim = cs.onSurfaceVariant
    val context = LocalContext.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
            .clickable { onEdit() }
            .animateContentSize(),
        shape = RoundedCornerShape(OrbitRadii.cardMedium),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ext.isDark) 0.dp else 2.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                if (shortcut.isLocked) listOf(ext.statusDanger.copy(alpha = 0.55f), ext.statusDanger.copy(alpha = 0.20f))
                else if (shortcut.isEnabled) listOf(accentColor.copy(alpha = 0.5f), ext.borderSubtle)
                else listOf(ext.borderSubtle, ext.borderSubtle)
            )
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .background(
                                if (shortcut.isLocked) ext.statusDanger.copy(alpha = 0.14f)
                                else if (shortcut.isEnabled) accentColor.copy(alpha = 0.14f)
                                else ext.cardElevated
                            )
                            .border(
                                1.dp,
                                if (shortcut.isLocked) ext.statusDanger.copy(alpha = 0.35f)
                                else if (shortcut.isEnabled) accentColor.copy(alpha = 0.35f)
                                else ext.borderSubtle,
                                RoundedCornerShape(OrbitRadii.control)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (appInfo?.iconBitmap != null) {
                            Image(
                                bitmap = appInfo.iconBitmap,
                                contentDescription = shortcut.appName,
                                modifier = Modifier.size(32.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                tint = if (shortcut.isLocked) ext.statusDanger else if (shortcut.isEnabled) accentColor else inkDim,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = shortcut.displayTitle(context),
                                color = if (shortcut.isLocked) ext.statusDanger else if (shortcut.isEnabled) cs.onSurface else inkDim,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Spacer(modifier = Modifier.width(6.dp))

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ext.cardElevated)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "#${shortcut.notificationId}",
                                    color = inkDim,
                                    style = OrbitNumericStyles.metricCompact,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = if (shortcut.isLocked) stringResource(R.string.shortcut_locked_desc) else shortcut.displayBody(context),
                            color = if (shortcut.isLocked) ext.statusDanger.copy(alpha = 0.85f) else inkDim,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { onToggleLock(!shortcut.isLocked) },
                            modifier = Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (shortcut.isLocked) ext.statusDanger.copy(alpha = 0.18f)
                                        else ext.cardElevated
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (shortcut.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = if (shortcut.isLocked) stringResource(R.string.shortcut_unlock) else stringResource(R.string.shortcut_lock),
                                    tint = if (shortcut.isLocked) ext.statusDanger else inkDim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Switch(
                            checked = shortcut.isEnabled && isNotificationPermissionGranted && !shortcut.isLocked,
                            enabled = isNotificationPermissionGranted && !shortcut.isLocked,
                            onCheckedChange = { checked ->
                                if (!isNotificationPermissionGranted) {
                                    onRequestNotificationPermission()
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.permission_notification_required),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    onToggle(checked)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor,
                                uncheckedThumbColor = inkDim,
                                uncheckedTrackColor = ext.cardElevated
                            )
                        )
                    }
                }

                // Bottom action strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.cardElevated.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(OrbitRadii.badge))
                            .background(ext.overlayCard)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.shortcut_notif_palette_accent),
                            color = inkDim,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onEdit,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.shortcut_notif_edit),
                                color = accentColor,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.shortcut_notif_delete),
                                tint = ext.statusDanger.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Slim accent stripe on the start edge of the card when locked (mirrors cleanly in RTL)
            if (shortcut.isLocked) {
                Box(modifier = Modifier.matchParentSize()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .width(4.dp)
                            .background(
                                ext.statusDanger,
                                shape = RoundedCornerShape(
                                    topStart = OrbitRadii.cardMedium,
                                    bottomStart = OrbitRadii.cardMedium
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortcutEditorContent(
    initialItem: ShortcutItem,
    installedApps: List<AppInfo>,
    isNotificationPermissionGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    isEmbedded: Boolean,
    onBackToList: () -> Unit,
    onSave: (ShortcutItem) -> Unit,
    onDelete: (ShortcutItem) -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val accent = cs.primary
    val inkLight = cs.onSurface
    val inkDim = cs.onSurfaceVariant

    var isEnabled by remember { mutableStateOf(initialItem.isEnabled) }
    var isLocked by remember { mutableStateOf(initialItem.isLocked) }
    val isOngoing = true
    var targetPackage by remember { mutableStateOf(initialItem.packageName) }
    var targetAppName by remember { mutableStateOf(initialItem.appName) }
    var customTitle by remember { mutableStateOf(initialItem.title) }
    var customBody by remember { mutableStateOf(initialItem.body) }
    var selectedIconType by remember { mutableStateOf(initialItem.iconType) }

    LaunchedEffect(isNotificationPermissionGranted) {
        if (!isNotificationPermissionGranted && isEnabled) {
            isEnabled = false
        }
    }

    LaunchedEffect(initialItem.id) {
        ShortcutNotificationPreferences.shortcutsUpdateEvent.collect { changedId ->
            if (changedId == initialItem.id || changedId == "ALL") {
                val updated = ShortcutNotificationPreferences.getShortcutById(context, initialItem.id)
                if (updated != null) {
                    isEnabled = updated.isEnabled
                    isLocked = updated.isLocked
                }
            }
        }
    }

    var previewDisplayMode by remember { mutableStateOf(PreviewDisplayMode.EXPANDED) }
    var showAppPicker by remember { mutableStateOf(false) }

    val currentAppInfo = remember(targetPackage, installedApps) {
        installedApps.find { it.packageName == targetPackage }
    }

    fun getCurrentSnapshot(): ShortcutItem {
        val effectiveEnabled = isEnabled && isNotificationPermissionGranted && !isLocked
        return initialItem.copy(
            isEnabled = effectiveEnabled,
            isOngoing = isOngoing,
            isLocked = isLocked,
            packageName = targetPackage,
            appName = targetAppName,
            title = customTitle,
            body = customBody,
            iconType = selectedIconType
        )
    }

    val attemptSave = {
        if (targetPackage.isBlank()) {
            Toast.makeText(context, context.getString(R.string.shortcut_notif_toast_select_first), Toast.LENGTH_SHORT).show()
            showAppPicker = true
        } else {
            onSave(getCurrentSnapshot())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = if (isEmbedded) 0.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Navigation & Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackToList,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(OrbitRadii.control))
                    .background(ext.cardElevated)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.shortcut_notif_back_to_list),
                    tint = inkLight
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.shortcut_notif_config_header, initialItem.notificationId),
                    color = accent,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = rtlSafeLetterSpacing(1.0.sp, layoutDirection)
                    )
                )
                Text(
                    text = if (targetAppName.isNotBlank()) targetAppName else stringResource(R.string.shortcut_notif_title_screen),
                    color = inkLight,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = attemptSave,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = cs.onPrimary
                ),
                shape = RoundedCornerShape(OrbitRadii.control),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    stringResource(R.string.save),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Section 1: Activation Controls Card
        OrbitSectionCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OrbitRadii.control))
                    .clickable(enabled = !isNotificationPermissionGranted) {
                        onRequestNotificationPermission()
                        Toast.makeText(
                            context,
                            context.getString(R.string.permission_notification_required),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(if (isEnabled && isNotificationPermissionGranted) accent.copy(alpha = 0.14f) else ext.cardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = if (isEnabled && isNotificationPermissionGranted) accent else inkDim,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shortcut_notif_enable_toggle),
                        color = inkLight,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isLocked) stringResource(R.string.shortcut_locked_desc) else stringResource(R.string.shortcut_notif_enable_desc),
                        color = if (isLocked) ext.statusDanger else inkDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                IconButton(
                    onClick = {
                        isLocked = !isLocked
                        if (isLocked) {
                            isEnabled = false
                        }
                    },
                    modifier = Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (isLocked) ext.statusDanger.copy(alpha = 0.18f)
                                else ext.cardElevated
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = if (isLocked) stringResource(R.string.shortcut_unlock) else stringResource(R.string.shortcut_lock),
                            tint = if (isLocked) ext.statusDanger else inkDim,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                Switch(
                    checked = isEnabled && isNotificationPermissionGranted && !isLocked,
                    enabled = isNotificationPermissionGranted && !isLocked,
                    onCheckedChange = { checked ->
                        if (checked) {
                            if (!isNotificationPermissionGranted) {
                                onRequestNotificationPermission()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.permission_notification_required),
                                    Toast.LENGTH_SHORT
                                ).show()
                                isEnabled = false
                            } else {
                                isEnabled = true
                            }
                        } else {
                            isEnabled = false
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = inkDim,
                        uncheckedTrackColor = ext.cardElevated
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Section 2: Live Notification Preview Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.shortcut_notif_live_preview_header),
                    color = accent,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = rtlSafeLetterSpacing(1.0.sp, layoutDirection)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ext.cardElevated)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.shortcut_notif_palette_colorized),
                        color = inkDim,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.5.sp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(OrbitRadii.badge))
                    .background(ext.cardElevated)
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.badge))
                    .padding(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (previewDisplayMode == PreviewDisplayMode.COLLAPSED) accent else Color.Transparent)
                        .clickable { previewDisplayMode = PreviewDisplayMode.COLLAPSED }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = stringResource(R.string.shortcut_notif_mode_collapsed),
                        color = if (previewDisplayMode == PreviewDisplayMode.COLLAPSED) cs.onPrimary else inkDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (previewDisplayMode == PreviewDisplayMode.EXPANDED) accent else Color.Transparent)
                        .clickable { previewDisplayMode = PreviewDisplayMode.EXPANDED }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = stringResource(R.string.shortcut_notif_mode_expanded),
                        color = if (previewDisplayMode == PreviewDisplayMode.EXPANDED) cs.onPrimary else inkDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        NotificationLivePreviewCard(
            targetAppName = targetAppName,
            title = if (customTitle.isNotBlank()) customTitle else (if (targetAppName.isNotBlank()) stringResource(R.string.shortcut_open_app_format, targetAppName) else stringResource(R.string.shortcut_open_app_default)),
            body = if (customBody.isNotBlank()) customBody else stringResource(R.string.shortcut_tap_to_launch),
            iconType = selectedIconType,
            isOngoing = isOngoing,
            currentAppInfo = currentAppInfo,
            accentColor = accent,
            displayMode = previewDisplayMode,
            onRemoveClick = {
                isEnabled = false
                ShortcutNotificationPreferences.setShortcutEnabled(context, initialItem.id, false)
                ShortcutNotificationManager.syncServiceState(context)
                Toast.makeText(
                    context,
                    context.getString(R.string.shortcut_notif_muted_status),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Section 3: Target Application Selector
        Text(
            text = stringResource(R.string.shortcut_notif_target_app_header),
            color = accent,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = rtlSafeLetterSpacing(1.0.sp, layoutDirection)
            ),
            modifier = Modifier.align(Alignment.Start)
        )

        Spacer(modifier = Modifier.height(8.dp))

        OrbitSectionCard(
            modifier = Modifier.clickable { showAppPicker = true },
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentAppInfo?.iconBitmap != null) {
                        Image(
                            bitmap = currentAppInfo.iconBitmap,
                            contentDescription = currentAppInfo.label,
                            modifier = Modifier.size(34.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (targetAppName.isNotBlank()) targetAppName else stringResource(R.string.shortcut_notif_no_app_selected),
                        color = inkLight,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (targetPackage.isNotBlank()) targetPackage else stringResource(R.string.shortcut_notif_tap_to_choose_app),
                        color = inkDim,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { showAppPicker = true },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = cs.onPrimary
                    ),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.shortcut_notif_choose_app_btn),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Section 4: Text Customization
        Text(
            text = stringResource(R.string.shortcut_notif_text_header),
            color = accent,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = rtlSafeLetterSpacing(1.0.sp, layoutDirection)
            ),
            modifier = Modifier.align(Alignment.Start)
        )

        Spacer(modifier = Modifier.height(8.dp))

        OrbitSectionCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                text = stringResource(R.string.shortcut_notif_title_field),
                color = inkLight,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = customTitle,
                onValueChange = { customTitle = it },
                placeholder = {
                    Text(
                        text = if (targetAppName.isNotBlank()) stringResource(R.string.shortcut_open_app_format, targetAppName) else stringResource(R.string.shortcut_open_app_default),
                        color = inkDim
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    if (customTitle.isNotBlank()) {
                        IconButton(onClick = { customTitle = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear),
                                tint = inkDim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = ext.borderSubtle,
                    focusedTextColor = inkLight,
                    unfocusedTextColor = inkLight,
                    cursorColor = accent
                ),
                shape = RoundedCornerShape(OrbitRadii.control)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.shortcut_notif_body_field),
                    color = inkLight,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.optional),
                    color = inkDim,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = customBody,
                onValueChange = { customBody = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.shortcut_tap_to_launch),
                        color = inkDim
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    if (customBody.isNotBlank()) {
                        IconButton(onClick = { customBody = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear),
                                tint = inkDim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = ext.borderSubtle,
                    focusedTextColor = inkLight,
                    unfocusedTextColor = inkLight,
                    cursorColor = accent
                ),
                shape = RoundedCornerShape(OrbitRadii.control)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    stringResource(R.string.shortcut_preset_tap_to_launch),
                    stringResource(R.string.shortcut_preset_quick_launch),
                    stringResource(R.string.shortcut_preset_open_now)
                ).forEach { preset ->
                    val isPresetSelected = customBody == preset
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(OrbitRadii.badge))
                            .background(if (isPresetSelected) accent.copy(alpha = 0.16f) else ext.cardElevated)
                            .border(
                                1.dp,
                                if (isPresetSelected) accent else ext.borderSubtle,
                                RoundedCornerShape(OrbitRadii.badge)
                            )
                            .clickable { customBody = preset }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset,
                            color = if (isPresetSelected) accent else inkDim,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Section 5: Icon Selection
        Text(
            text = stringResource(R.string.shortcut_notif_icon_header),
            color = accent,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = rtlSafeLetterSpacing(1.0.sp, layoutDirection)
            ),
            modifier = Modifier.align(Alignment.Start)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconOptionCard(
                title = stringResource(R.string.shortcut_notif_icon_app),
                subtitle = stringResource(R.string.shortcut_notif_icon_app_desc),
                isSelected = selectedIconType == ShortcutNotificationPreferences.ICON_TYPE_APP,
                accentColor = accent,
                modifier = Modifier.weight(1f),
                onClick = { selectedIconType = ShortcutNotificationPreferences.ICON_TYPE_APP }
            ) {
                if (currentAppInfo?.iconBitmap != null) {
                    Image(
                        bitmap = currentAppInfo.iconBitmap,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            IconOptionCard(
                title = stringResource(R.string.shortcut_notif_icon_orbit),
                subtitle = stringResource(R.string.shortcut_notif_icon_orbit_desc),
                isSelected = selectedIconType == ShortcutNotificationPreferences.ICON_TYPE_ORBIT,
                accentColor = accent,
                modifier = Modifier.weight(1f),
                onClick = { selectedIconType = ShortcutNotificationPreferences.ICON_TYPE_ORBIT }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_bubble_atom_core),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }

            IconOptionCard(
                title = stringResource(R.string.shortcut_notif_icon_minimal),
                subtitle = stringResource(R.string.shortcut_notif_icon_minimal_desc),
                isSelected = selectedIconType == ShortcutNotificationPreferences.ICON_TYPE_MINIMAL,
                accentColor = accent,
                modifier = Modifier.weight(1f),
                onClick = { selectedIconType = ShortcutNotificationPreferences.ICON_TYPE_MINIMAL }
            ) {
                Icon(
                    imageVector = Icons.Default.Launch,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Section 6: Primary Save Button
        Button(
            onClick = attemptSave,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp),
            shape = RoundedCornerShape(OrbitRadii.cardMedium),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = cs.onPrimary
            )
        ) {
            Icon(
                imageVector = Icons.Default.Save,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.shortcut_notif_save_btn),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = { onDelete(initialItem) },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(OrbitRadii.control),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.statusDanger),
            border = BorderStroke(1.dp, ext.statusDanger.copy(alpha = 0.45f))
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.shortcut_notif_delete),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(40.dp))
    }

    if (showAppPicker) {
        AppPickerDialog(
            apps = installedApps,
            selectedPackage = targetPackage,
            onDismiss = { showAppPicker = false },
            onSelectApp = { app ->
                targetPackage = app.packageName
                targetAppName = app.label
                if (customTitle.isBlank() || customTitle.startsWith("Open ") || customTitle.startsWith("فتح ") || customTitle.startsWith("باز کردن ")) {
                    customTitle = context.getString(R.string.shortcut_open_app_format, app.label)
                }
                showAppPicker = false
                Toast.makeText(context, context.getString(R.string.search_engine_selected_toast, app.label), Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun NotificationLivePreviewCard(
    targetAppName: String,
    title: String,
    body: String,
    iconType: String,
    isOngoing: Boolean,
    currentAppInfo: AppInfo?,
    accentColor: Color,
    displayMode: PreviewDisplayMode = PreviewDisplayMode.EXPANDED,
    onRemoveClick: (() -> Unit)? = null
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val textColor = cs.onSurface
    val textDim = cs.onSurfaceVariant
    val displayBody = if (body.isNotBlank()) body else stringResource(R.string.shortcut_tap_to_launch)

    val dynamicPaletteColor by produceState<Color>(initialValue = accentColor, key1 = currentAppInfo?.packageName) {
        if (currentAppInfo?.iconBitmap != null) {
            val extractedRgb = withContext(Dispatchers.Default) {
                ShortcutNotificationManager.extractAccentColorSync(
                    currentAppInfo.iconBitmap.asAndroidBitmap(),
                    cacheKey = currentAppInfo.packageName,
                    defaultColor = ShortcutNotificationManager.DEFAULT_ORBIT_COLOR
                )
            }
            value = Color(extractedRgb)
        } else {
            value = accentColor
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(OrbitRadii.cardMedium),
        colors = CardDefaults.cardColors(containerColor = ext.cardElevated),
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                listOf(
                    dynamicPaletteColor.copy(alpha = 0.4f),
                    ext.borderSubtle
                )
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(dynamicPaletteColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_orbit_small_monochrome),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Spacer(modifier = Modifier.width(7.dp))

                Text(
                    text = "Orbit",
                    color = textColor,
                    style = MaterialTheme.typography.labelLarge
                )

                Spacer(modifier = Modifier.width(4.dp))

                Text(
                    text = stringResource(R.string.shortcut_notif_now),
                    color = textDim,
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.weight(1f))

                if (isOngoing) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = stringResource(R.string.shortcut_notif_persistent),
                        tint = dynamicPaletteColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }

                Icon(
                    imageVector = if (displayMode == PreviewDisplayMode.EXPANDED) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = textDim,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = textColor,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = displayBody,
                        color = textDim,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = if (displayMode == PreviewDisplayMode.EXPANDED) 3 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(dynamicPaletteColor.copy(alpha = 0.14f))
                        .border(1.dp, dynamicPaletteColor.copy(alpha = 0.35f), RoundedCornerShape(OrbitRadii.control)),
                    contentAlignment = Alignment.Center
                ) {
                    when (iconType) {
                        ShortcutNotificationPreferences.ICON_TYPE_APP -> {
                            if (currentAppInfo?.iconBitmap != null) {
                                Image(
                                    bitmap = currentAppInfo.iconBitmap,
                                    contentDescription = currentAppInfo.label,
                                    modifier = Modifier.size(34.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = null,
                                    tint = dynamicPaletteColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        ShortcutNotificationPreferences.ICON_TYPE_ORBIT -> {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_bubble_atom_core),
                                contentDescription = null,
                                tint = dynamicPaletteColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        ShortcutNotificationPreferences.ICON_TYPE_MINIMAL -> {
                            Icon(
                                imageVector = Icons.Default.Launch,
                                contentDescription = null,
                                tint = dynamicPaletteColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                tint = dynamicPaletteColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            if (displayMode == PreviewDisplayMode.EXPANDED) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = ext.borderSubtle)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = dynamicPaletteColor.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                                .compositeOver(ext.card),
                            contentColor = dynamicPaletteColor
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                            focusedElevation = 0.dp,
                            hoveredElevation = 0.dp,
                            disabledElevation = 0.dp
                        ),
                        border = BorderStroke(1.dp, dynamicPaletteColor.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(OrbitRadii.badge),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Launch,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.shortcut_action_open),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = { onRemoveClick?.invoke() },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = textDim),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        shape = RoundedCornerShape(OrbitRadii.badge),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = textDim,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.shortcut_action_remove),
                            color = textDim,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IconOptionCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
            .background(
                if (isSelected) accentColor.copy(alpha = if (ext.isDark) 0.16f else 0.11f)
                else cs.surface
            )
            .border(
                1.dp,
                if (isSelected) accentColor else ext.borderSubtle,
                RoundedCornerShape(OrbitRadii.cardMedium)
            )
            .clickable { onClick() }
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) accentColor.copy(alpha = 0.2f) else ext.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                iconContent()
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                color = if (isSelected) cs.onSurface else cs.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AppPickerDialog(
    apps: List<AppInfo>,
    selectedPackage: String,
    onDismiss: () -> Unit,
    onSelectApp: (AppInfo) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredApps = remember(searchQuery, apps) {
        if (searchQuery.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(searchQuery, ignoreCase = true) ||
                    it.packageName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val accent = cs.primary
    val inkLight = cs.onSurface
    val inkDim = cs.onSurfaceVariant

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ext.scrim)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHighest)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.shortcut_notif_select_app_title),
                                color = inkLight,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = stringResource(R.string.shortcut_notif_apps_count, apps.size),
                                color = inkDim,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear),
                                tint = inkLight
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(text = stringResource(R.string.shortcut_notif_search_apps_hint), color = inkDim) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = accent
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.clear),
                                        tint = inkDim
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = ext.borderSubtle,
                            focusedTextColor = inkLight,
                            unfocusedTextColor = inkLight,
                            cursorColor = accent
                        ),
                        shape = RoundedCornerShape(OrbitRadii.control)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val isSelected = app.packageName == selectedPackage
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clip(RoundedCornerShape(OrbitRadii.control))
                                    .background(
                                        if (isSelected) accent.copy(alpha = if (ext.isDark) 0.16f else 0.11f)
                                        else ext.cardElevated
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) accent else ext.borderSubtle,
                                        RoundedCornerShape(OrbitRadii.control)
                                    )
                                    .clickable { onSelectApp(app) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (app.iconBitmap != null) {
                                    Image(
                                        bitmap = app.iconBitmap,
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Apps,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        color = inkLight,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = app.packageName,
                                        color = inkDim,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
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
