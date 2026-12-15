package com.example

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.example.data.ArtworkEntry
import com.example.data.OrbitRepository
import com.example.ui.components.OrbitEmptyStateCard
import com.example.ui.components.OrbitRadii
import com.example.ui.theme.OrbitNumericStyles
import com.example.ui.theme.OrbitTheme
import com.example.ui.theme.rtlSafeLetterSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudioCollectionSection(
    context: Context,
    repository: OrbitRepository,
    accentColor: Color,
    isServiceRunning: Boolean,
    onNavigateToCanvas: () -> Unit,
    onNavigateToUpload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val allArtworks by repository.studioArtworks.collectAsState(initial = emptyList<ArtworkEntry>())

    var selectedFilter by remember { mutableStateOf("all") } // all, canvas, photo, favorites
    var selectedArtworkForDetail by remember { mutableStateOf<ArtworkEntry?>(null) }
    var artworkToDelete by remember { mutableStateOf<ArtworkEntry?>(null) }

    val filteredArtworks: List<ArtworkEntry> = remember(allArtworks, selectedFilter) {
        when (selectedFilter) {
            "canvas" -> allArtworks.filter { it.type.equals("CANVAS", ignoreCase = true) }
            "photo" -> allArtworks.filter { it.type.equals("PHOTO_CROP", ignoreCase = true) || it.type.equals("PHOTO", ignoreCase = true) }
            "favorites" -> allArtworks.filter { it.isFavorite }
            else -> allArtworks
        }
    }

    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val activeAccent = cs.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
    ) {
        // Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChipItem(
                label = "${stringResource(id = R.string.filter_all)} (${allArtworks.size})",
                isSelected = selectedFilter == "all",
                accentColor = activeAccent,
                onClick = { selectedFilter = "all" }
            )
            FilterChipItem(
                label = stringResource(id = R.string.filter_canvas),
                isSelected = selectedFilter == "canvas",
                accentColor = activeAccent,
                onClick = { selectedFilter = "canvas" }
            )
            FilterChipItem(
                label = stringResource(id = R.string.filter_photos),
                isSelected = selectedFilter == "photo",
                accentColor = activeAccent,
                onClick = { selectedFilter = "photo" }
            )
            FilterChipItem(
                label = stringResource(id = R.string.filter_favorites),
                isSelected = selectedFilter == "favorites",
                accentColor = activeAccent,
                onClick = { selectedFilter = "favorites" }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Empty State or Gallery Grid
        if (filteredArtworks.isEmpty()) {
            OrbitEmptyStateCard(
                icon = Icons.Default.Collections,
                title = stringResource(id = R.string.collection_empty_title),
                description = stringResource(id = R.string.collection_empty_desc),
                iconTint = activeAccent,
                primaryActionLabel = stringResource(id = R.string.open_canvas),
                onPrimaryAction = onNavigateToCanvas,
                secondaryActionLabel = stringResource(id = R.string.upload_photo),
                onSecondaryAction = onNavigateToUpload
            )
        } else {
            // Visual Gallery Adaptive Grid (2-3 Columns responsive)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 2400.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(
                    items = filteredArtworks,
                    key = { it.id }
                ) { artwork ->
                    ArtworkCard(
                        artwork = artwork,
                        accentColor = activeAccent,
                        onCardClick = { selectedArtworkForDetail = artwork },
                        onToggleFavorite = {
                            coroutineScope.launch(Dispatchers.IO) {
                                repository.updateArtwork(artwork.copy(isFavorite = !artwork.isFavorite))
                            }
                        },
                        onApplyToBubble = {
                            applyArtworkToBubble(context, artwork, isServiceRunning)
                        },
                        onDelete = { artworkToDelete = artwork }
                    )
                }
            }
        }
    }

    // Detail & Fullscreen Inspection Dialog
    if (selectedArtworkForDetail != null) {
        ArtworkDetailDialog(
            artwork = selectedArtworkForDetail!!,
            context = context,
            accentColor = activeAccent,
            isServiceRunning = isServiceRunning,
            onDismiss = { selectedArtworkForDetail = null },
            onToggleFavorite = {
                val updated = selectedArtworkForDetail!!.copy(isFavorite = !selectedArtworkForDetail!!.isFavorite)
                selectedArtworkForDetail = updated
                coroutineScope.launch(Dispatchers.IO) {
                    repository.updateArtwork(updated)
                }
            },
            onDelete = {
                val toDelete = selectedArtworkForDetail!!
                selectedArtworkForDetail = null
                artworkToDelete = toDelete
            }
        )
    }

    // Delete Confirmation Dialog
    if (artworkToDelete != null) {
        AlertDialog(
            onDismissRequest = { artworkToDelete = null },
            containerColor = cs.surfaceContainerHighest,
            shape = RoundedCornerShape(OrbitRadii.cardLarge),
            title = {
                Text(
                    text = stringResource(id = R.string.delete_artwork),
                    color = cs.onSurface,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = stringResource(id = R.string.delete_artwork_confirm),
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val entry = artworkToDelete!!
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                val file = File(entry.filePath)
                                if (file.exists()) file.delete()
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                            repository.deleteArtwork(entry)
                        }
                        artworkToDelete = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.statusDanger,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = stringResource(id = R.string.delete_artwork),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { artworkToDelete = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.cancel),
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }
}

@Composable
fun FilterChipItem(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(50))
            .background(
                if (isSelected) accentColor.copy(alpha = if (ext.isDark) 0.18f else 0.13f)
                else ext.cardElevated
            )
            .border(
                1.dp,
                if (isSelected) accentColor else ext.borderSubtle,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) accentColor else cs.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun ArtworkCard(
    artwork: ArtworkEntry,
    accentColor: Color,
    onCardClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onApplyToBubble: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current

    val bitmap = remember(artwork.filePath) {
        try {
            BitmapFactory.decodeFile(artwork.filePath)
        } catch (e: Exception) {
            null
        }
    }

    val dateFormatter = remember {
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    }

    val isFavorite = artwork.isFavorite
    val favoriteColor by animateColorAsState(
        targetValue = if (isFavorite) ext.statusDanger else cs.onSurfaceVariant,
        label = "favoriteColor"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium))
            .clickable { onCardClick() },
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ext.isDark) 0.dp else 2.dp),
        shape = RoundedCornerShape(OrbitRadii.cardMedium)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Thumbnail container with subtle dark slate canvas well so transparent/bright artwork stands out
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(if (ext.isDark) Color(0xFF0A0D14) else ext.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = artwork.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.BrokenImage,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Type Badge (top start)
                val isCanvas = artwork.type.equals("CANVAS", ignoreCase = true)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(OrbitRadii.badge))
                        .background(cs.surface.copy(alpha = 0.88f))
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.badge))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(id = if (isCanvas) R.string.filter_canvas else R.string.filter_photos),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            letterSpacing = rtlSafeLetterSpacing(0.4.sp, layoutDirection)
                        ),
                        color = if (isCanvas) accentColor else ext.telemetryCyan
                    )
                }

                // Favorite Heart Button (top end)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(cs.surface.copy(alpha = 0.88f))
                            .border(1.dp, ext.borderSubtle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(id = R.string.filter_favorites),
                            tint = favoriteColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Info and Quick Actions
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = artwork.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = dateFormatter.format(Date(artwork.createdAt)),
                    style = OrbitNumericStyles.metricCompact,
                    fontSize = 11.sp,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Apply to Bubble Quick Button
                Button(
                    onClick = onApplyToBubble,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 44.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                            .compositeOver(ext.card),
                        contentColor = accentColor
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp,
                        disabledElevation = 0.dp
                    ),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.apply_as_bubble),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ArtworkDetailDialog(
    artwork: ArtworkEntry,
    context: Context,
    accentColor: Color,
    isServiceRunning: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme

    val bitmap = remember(artwork.filePath) {
        try {
            BitmapFactory.decodeFile(artwork.filePath)
        } catch (e: Exception) {
            null
        }
    }

    val dateFormatter = remember {
        SimpleDateFormat("MMMM dd, yyyy • hh:mm a", Locale.getDefault())
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, ext.borderSubtle, RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHighest),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Action Bar in Dialog
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isCanvas = artwork.type.equals("CANVAS", ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(OrbitRadii.badge))
                            .background(accentColor.copy(alpha = 0.16f))
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(OrbitRadii.badge))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = stringResource(id = if (isCanvas) R.string.filter_canvas else R.string.filter_photos),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                .clip(CircleShape)
                                .background(ext.cardElevated)
                        ) {
                            Icon(
                                imageVector = if (artwork.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(id = R.string.filter_favorites),
                                tint = if (artwork.isFavorite) ext.statusDanger else cs.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { shareArtworkImage(context, artwork) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                .clip(CircleShape)
                                .background(ext.cardElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(id = R.string.share_artwork),
                                tint = cs.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                .clip(CircleShape)
                                .background(ext.cardElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(id = R.string.delete_artwork),
                                tint = ext.statusDanger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // High-Resolution Preview Canvas Card
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .clip(CircleShape)
                        .background(if (ext.isDark) Color(0xFF0A0D14) else ext.cardElevated)
                        .border(2.dp, accentColor.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = artwork.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Title and Metadata
                Text(
                    text = artwork.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = dateFormatter.format(Date(artwork.createdAt)),
                    style = OrbitNumericStyles.metricCompact,
                    fontSize = 12.sp,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Primary Dialog Actions
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            applyArtworkToBubble(context, artwork, isServiceRunning)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = cs.onPrimary
                        ),
                        shape = RoundedCornerShape(OrbitRadii.control)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RadioButtonChecked,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.apply_as_bubble),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = { exportArtworkToGallery(context, artwork) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        shape = RoundedCornerShape(OrbitRadii.control)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = cs.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.export_to_gallery),
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface
                        )
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.overlay_close),
                            color = cs.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

fun applyArtworkToBubble(context: Context, artwork: ArtworkEntry, isServiceRunning: Boolean) {
    try {
        val srcFile = File(artwork.filePath)
        if (!srcFile.exists()) {
            Toast.makeText(context, context.getString(R.string.artwork_file_not_found), Toast.LENGTH_SHORT).show()
            return
        }

        val destFile = File(context.filesDir, "custom_bubble_icon.png")
        srcFile.copyTo(destFile, overwrite = true)

        ThemePreferences.setBubbleSymbol(context, "custom")
        Toast.makeText(context, context.getString(R.string.applied_to_bubble), Toast.LENGTH_SHORT).show()

        if (isServiceRunning) {
            val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                action = FloatingLauncherService.ACTION_UPDATE_THEME
            }
            context.startService(serviceIntent)
        }
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, context.getString(R.string.failed_apply_bubble), Toast.LENGTH_SHORT).show()
    }
}

fun exportArtworkToGallery(context: Context, artwork: ArtworkEntry) {
    try {
        val bitmap = BitmapFactory.decodeFile(artwork.filePath)
        if (bitmap == null) {
            Toast.makeText(context, context.getString(R.string.export_failed), Toast.LENGTH_SHORT).show()
            return
        }

        val filename = "Orbit_${artwork.title.replace(" ", "_")}_${System.currentTimeMillis()}.png"
        var fos: OutputStream? = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Orbit")
            }
            val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (imageUri != null) {
                fos = resolver.openOutputStream(imageUri)
            }
        } else {
            val imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).toString() + "/Orbit"
            val dir = File(imagesDir)
            if (!dir.exists()) dir.mkdirs()
            val image = File(dir, filename)
            fos = FileOutputStream(image)
        }

        fos?.use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            Toast.makeText(context, context.getString(R.string.export_success), Toast.LENGTH_SHORT).show()
        } ?: run {
            Toast.makeText(context, context.getString(R.string.export_failed), Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, context.getString(R.string.export_failed), Toast.LENGTH_SHORT).show()
    }
}

fun shareArtworkImage(context: Context, artwork: ArtworkEntry) {
    try {
        val imageFile = File(artwork.filePath)
        if (!imageFile.exists()) {
            Toast.makeText(context, context.getString(R.string.file_does_not_exist), Toast.LENGTH_SHORT).show()
            return
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, artwork.title)
            putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_artwork_text_fmt, artwork.title))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share_artwork)))
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, context.getString(R.string.share_image_failed_fmt, e.message ?: ""), Toast.LENGTH_SHORT).show()
    }
}
