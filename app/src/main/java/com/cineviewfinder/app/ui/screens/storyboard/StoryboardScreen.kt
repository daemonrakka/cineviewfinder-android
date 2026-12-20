package com.cineviewfinder.app.ui.screens.storyboard

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cineviewfinder.app.data.local.entity.ShotEntity
import com.cineviewfinder.app.data.preferences.UserSettings
import com.cineviewfinder.app.domain.model.CameraMovement
import com.cineviewfinder.app.domain.model.ShotSize
import com.cineviewfinder.app.ui.theme.CineAmber
import com.cineviewfinder.app.ui.theme.CineCyan
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryboardScreen(
    windowSizeClass: WindowSizeClass,
    userSettings: UserSettings,
    onNavigateBack: () -> Unit,
    onOpenCamera: (Long) -> Unit,
    onOpenShotDetail: (Long) -> Unit,
    viewModel: StoryboardViewModel = hiltViewModel()
) {
    val project by viewModel.project.collectAsStateWithLifecycle()
    val persistedShots by viewModel.shots.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Liste locale fluide pour le Drag & Drop avant persistance atomique en base Room
    var localShots by remember { mutableStateOf(persistedShots) }
    LaunchedEffect(persistedShots) {
        localShots = persistedShots
    }

    var isTimelineMode by remember { mutableStateOf(false) }
    var autoRenumber by remember(userSettings.autoRenumberOnDrag) {
        mutableStateOf(userSettings.autoRenumberOnDrag)
    }
    var shotToDelete by remember { mutableStateOf<ShotEntity?>(null) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    // Sélecteur galerie moderne (Photo Picker) sans permission READ_EXTERNAL_STORAGE
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importFromGallery(uri)
        }
    }

    val columns = if (isTimelineMode) {
        1
    } else {
        when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact -> 2
            WindowWidthSizeClass.Medium -> 3
            else -> 4
        }
    }

    val lazyGridState = rememberLazyGridState()
    val reorderableGridState = rememberReorderableLazyGridState(lazyGridState) { from, to ->
        val mutable = localShots.toMutableList()
        val moved = mutable.removeAt(from.index)
        mutable.add(to.index, moved)
        localShots = mutable
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = project?.title ?: "Storyboard",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${localShots.size} ${if (localShots.size > 1) "plans" else "plan"} • Glisser-déposer pour réordonner",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { isTimelineMode = !isTimelineMode }) {
                        Icon(
                            imageVector = if (isTimelineMode) Icons.Rounded.ViewModule else Icons.AutoMirrored.Rounded.ViewList,
                            contentDescription = "Basculer grille / timeline"
                        )
                    }
                    IconButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Importer galerie")
                    }
                    IconButton(onClick = { viewModel.exportPdf(context, userSettings.gpsFormat) }) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Exporter PDF")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onOpenCamera(viewModel.projectId) },
                icon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null) },
                text = { Text("Viseur / Capturer") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Barre d'option rapide : renumérotation automatique lors du Drag & Drop
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = autoRenumber,
                    onClick = { autoRenumber = !autoRenumber },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.FormatListNumbered,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text("Renumérotation auto") }
                )
                Text(
                    text = if (isTimelineMode) "Vue Timeline" else "Vue Grille ($columns col.)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (localShots.isEmpty()) {
                EmptyStoryboardState(
                    modifier = Modifier.fillMaxSize(),
                    onOpenCamera = { onOpenCamera(viewModel.projectId) }
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = lazyGridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 92.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(localShots, key = { it.id }) { shot ->
                        ReorderableItem(reorderableGridState, key = shot.id) { isDragging ->
                            val elevation by animateDpAsState(
                                targetValue = if (isDragging) 12.dp else 2.dp,
                                label = "drag_elevation"
                            )
                            StoryboardShotCard(
                                shot = shot,
                                isTimelineMode = isTimelineMode,
                                isDragging = isDragging,
                                elevation = elevation,
                                dragHandleModifier = Modifier.draggableHandle(
                                    onDragStopped = {
                                        viewModel.persistReorderedShots(localShots, autoRenumber)
                                    }
                                ),
                                cardLongPressModifier = Modifier.longPressDraggableHandle(
                                    onDragStopped = {
                                        viewModel.persistReorderedShots(localShots, autoRenumber)
                                    }
                                ),
                                onClick = { onOpenShotDetail(shot.id) },
                                onDeleteClick = { shotToDelete = shot }
                            )
                        }
                    }
                }
            }
        }
    }

    shotToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { shotToDelete = null },
            title = { Text("Supprimer ce plan ?") },
            text = { Text("SC ${target.annotation.sceneNumber} — Plan ${target.annotation.shotNumber} sera supprimé définitivement.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteShot(target.id)
                    shotToDelete = null
                }) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { shotToDelete = null }) { Text("Annuler") }
            }
        )
    }
}

@Composable
private fun StoryboardShotCard(
    shot: ShotEntity,
    isTimelineMode: Boolean,
    isDragging: Boolean,
    elevation: androidx.compose.ui.unit.Dp,
    dragHandleModifier: Modifier,
    cardLongPressModifier: Modifier,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val sizeInfo = ShotSize.fromNameOrDefault(shot.annotation.shotSize)
    val moveInfo = CameraMovement.fromNameOrDefault(shot.annotation.cameraMovement)
    val focalText = shot.metadata.simulatedFocalMm?.let { "${it}mm*" }
        ?: shot.metadata.focalLength35mmEq?.let { "${it.toInt()}mm" }
        ?: "--"
    val evText = shot.metadata.ev100?.let { String.format("EV %.1f", it) } ?: "EV --"

    Card(
        modifier = cardLongPressModifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDragging) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation)
    ) {
        if (isTimelineMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = File(shot.imagePath),
                    contentDescription = "Plan ${shot.annotation.shotNumber}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(136.dp)
                        .aspectRatio(16f / 9f)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SC ${shot.annotation.sceneNumber} • PLAN ${shot.annotation.shotNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CineAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${sizeInfo.code} — ${moveInfo.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$focalText  |  $evText",
                        style = MaterialTheme.typography.labelSmall,
                        color = CineCyan
                    )
                    if (shot.annotation.directorNotes.isNotBlank()) {
                        Text(
                            text = shot.annotation.directorNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Réordonner",
                        modifier = dragHandleModifier
                            .padding(6.dp)
                            .size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        } else {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = File(shot.imagePath),
                        contentDescription = "Plan ${shot.annotation.shotNumber}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Badge Scène / Plan
                    Text(
                        text = "SC${shot.annotation.sceneNumber} • P${shot.annotation.shotNumber}",
                        color = CineAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )

                    // Poignée Drag & Drop directe
                    Box(
                        modifier = dragHandleModifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(6.dp))
                            .padding(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Déplacer",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Badge Focale + EV
                    Text(
                        text = "$focalText  $evText",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${sizeInfo.code} • ${moveInfo.label}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (shot.annotation.directorNotes.isNotBlank()) {
                            Text(
                                text = shot.annotation.directorNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStoryboardState(
    modifier: Modifier = Modifier,
    onOpenCamera: () -> Unit
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text("Aucun plan dans ce storyboard", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Ouvrez le viseur de champ pour capturer un plan avec sa télémétrie complète, ou importez depuis la galerie.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(onClick = onOpenCamera) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ouvrir le viseur")
        }
    }
}
