package com.wiffles.edupage.ui.photos

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.Photo
import com.edupage.api.model.PhotoAlbum
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.theme.expressiveMessageShapeFor
import com.wiffles.edupage.ui.util.PhotoImage
import com.wiffles.edupage.ui.util.rememberAppHaptics
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Photo gallery, opened from the Overview quick actions. Shows the album grid and, once an
 * album is opened, its photos; tapping a photo opens a full-screen swipeable viewer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoAlbumsScreen(
    onBack: () -> Unit,
    viewModel: PhotoAlbumsViewModel = hiltViewModel(),
) {
    val haptics = rememberAppHaptics()
    val albumsState by viewModel.uiState.collectAsState()
    val albumState by viewModel.albumState.collectAsState()

    val selectedAlbum: PhotoAlbum? = when (val current = albumState) {
        is AlbumPhotosUiState.Closed -> null
        is AlbumPhotosUiState.Loading -> current.album
        is AlbumPhotosUiState.Error -> current.album
        is AlbumPhotosUiState.Success -> current.album
    }
    var viewerIndex by remember(selectedAlbum) { mutableStateOf<Int?>(null) }

    BackHandler(enabled = selectedAlbum != null) {
        haptics.virtualKey()
        viewModel.closeAlbum()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = selectedAlbum?.title?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.photos_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.virtualKey()
                            if (selectedAlbum != null) viewModel.closeAlbum() else onBack()
                        },
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    FilledTonalIconButton(
                        onClick = {
                            haptics.virtualKey()
                            if (selectedAlbum != null) viewModel.openAlbum(selectedAlbum)
                            else viewModel.refresh()
                        },
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.overview_refresh),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { paddingValues ->
        when (val current = albumState) {
            is AlbumPhotosUiState.Loading -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            is AlbumPhotosUiState.Error -> PhotosErrorState(
                message = current.message,
                onRetry = { haptics.virtualKey(); viewModel.openAlbum(current.album) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            )

            is AlbumPhotosUiState.Success -> {
                if (current.album.photos.isEmpty()) {
                    PhotosEmptyState(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                    )
                } else {
                    PhotoGrid(
                        photos = current.album.photos,
                        paddingValues = paddingValues,
                        onOpen = { index -> haptics.click(); viewerIndex = index },
                    )
                }
            }

            is AlbumPhotosUiState.Closed -> when (val albums = albumsState) {
                is PhotoAlbumsUiState.Loading -> Box(
                    Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                is PhotoAlbumsUiState.Error -> PhotosErrorState(
                    message = albums.message,
                    onRetry = { haptics.virtualKey(); viewModel.refresh() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                )

                is PhotoAlbumsUiState.Success -> {
                    if (albums.albums.isEmpty()) {
                        PhotosEmptyState(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues),
                        )
                    } else {
                        AlbumGrid(
                            albums = albums.albums,
                            paddingValues = paddingValues,
                            onOpen = { haptics.click(); viewModel.openAlbum(it) },
                        )
                    }
                }
            }
        }
    }

    val album = (albumState as? AlbumPhotosUiState.Success)?.album
    val index = viewerIndex
    if (album != null && index != null && album.photos.isNotEmpty()) {
        PhotoViewerDialog(
            photos = album.photos,
            initialIndex = index.coerceIn(0, album.photos.lastIndex),
            onDismiss = { viewerIndex = null },
        )
    }
}

@Composable
private fun AlbumGrid(
    albums: List<PhotoAlbum>,
    paddingValues: PaddingValues,
    onOpen: (PhotoAlbum) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(
            albums,
            key = { index, album -> album.url.ifBlank { "$index-${album.title}" } },
        ) { index, album ->
            AlbumCard(
                album = album,
                shape = expressiveMessageShapeFor(index),
                onClick = { onOpen(album) },
            )
        }
    }
}

@Composable
private fun AlbumCard(
    album: PhotoAlbum,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f),
            ) {
                val cover = album.coverUrl
                if (cover != null) {
                    PhotoImage(
                        url = cover,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    text = album.title?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.photos_untitled_album),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    album.date?.let { formatAlbumDate(it) },
                    album.photoCount?.let { count ->
                        stringResource(R.string.photos_count, count)
                    },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoGrid(
    photos: List<Photo>,
    paddingValues: PaddingValues,
    onOpen: (Int) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        itemsIndexed(photos, key = { index, photo -> photo.url.ifBlank { "$index" } }) { index, photo ->
            PhotoImage(
                url = photo.thumbnailUrl ?: photo.url,
                modifier = Modifier
                    .aspectRatio(1f)
                    .clickable { onOpen(index) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoViewerDialog(
    photos: List<Photo>,
    initialIndex: Int,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = initialIndex) { photos.size }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val photo = photos[page]
                PhotoImage(
                    url = photo.url,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    targetPx = 2048,
                )
            }

            TopBarOverlay(
                title = "${pagerState.currentPage + 1} / ${photos.size}",
                onClose = onDismiss,
            )
        }
    }
}

@Composable
private fun TopBarOverlay(
    title: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = Color.White,
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PhotosEmptyState(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            PastelIcon(
                icon = Icons.Rounded.PhotoLibrary,
                key = "photos-empty",
                containerSize = 96.dp,
                iconSize = 44.dp,
                shape = expressiveShapeFor(7),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.photos_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PhotosErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            PastelIcon(
                icon = Icons.Rounded.Warning,
                key = "photos-error",
                containerSize = 88.dp,
                iconSize = 40.dp,
                shape = expressiveShapeFor(11),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { haptics.virtualKey(); onRetry() },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text(
                    text = stringResource(R.string.academics_retry),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

private fun formatAlbumDate(value: java.time.LocalDate): String {
    val formatter = DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
    return value.format(formatter)
}