package com.wiffles.edupage.ui.update

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.wiffles.edupage.R
import com.wiffles.edupage.network.AppUpdateInfo
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.feedback.ExpressiveLoadingIndicator
import com.wiffles.edupage.ui.core.feedback.ExpressiveWavyProgressBar
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.util.rememberAppHaptics

/**
 * Update sheet modelled on Essentials' update bottom sheet: banner image, headline,
 * pre-release warning, "Release notes · version" with a rendered markdown card,
 * a GitHub link, and a download that shows wavy determinate progress.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateAvailableSheet(
    info: AppUpdateInfo,
    downloadProgress: Int?,
    onDownload: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val context = LocalContext.current

    val rawNotes = info.releaseNotes.ifBlank { info.pageUrl }
    var notes by remember(rawNotes) { mutableStateOf<ReleaseNotes?>(null) }
    // Only a notes URL needs a network round-trip; an inline body can render immediately.
    var isFetchingNotes by remember(rawNotes) {
        mutableStateOf(rawNotes.trim().let { it.startsWith("http://") || it.startsWith("https://") })
    }

    LaunchedEffect(rawNotes) {
        notes = ReleaseNotesLoader.load(rawNotes)
        isFetchingNotes = false
    }

    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            notes?.bannerUrl?.let { bannerUrl ->
                ReleaseBanner(url = bannerUrl)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )

                Text(
                    text = stringResource(R.string.update_available_title, info.versionName),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )

                if (isPreRelease(info.versionName)) {
                    RoundedCardContainer(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    ) {
                        ListItem(
                            onClick = {},
                            modifier = Modifier.fillMaxWidth(),
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            colors = ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                            ),
                            content = {
                                Text(
                                    text = stringResource(R.string.update_pre_release_warning),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (isFetchingNotes) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExpressiveLoadingIndicator()
                        Text(
                            text = stringResource(R.string.update_fetching_notes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val displayNotes = notes?.markdown.orEmpty()
                    if (displayNotes.isNotBlank()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Text(
                                text = stringResource(R.string.update_release_notes, info.versionName),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceBright,
                            ) {
                                ReleaseNotesMarkdown(
                                    content = displayNotes,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                )
                            }
                        }
                    }
                }

                if (info.pageUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            haptics.virtualKey()
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, info.pageUrl.toUri()),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_view_on_github))
                    }
                }

                if (downloadProgress != null) {
                    val progress = downloadProgress.coerceIn(0, 100)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ExpressiveWavyProgressBar(progress = { progress / 100f })
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.update_downloading_progress, progress),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (info.downloadUrl.isNotBlank()) {
                    Button(
                        onClick = {
                            haptics.virtualKey()
                            onDownload()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.update_install))
                    }
                    TextButton(
                        onClick = {
                            haptics.virtualKey()
                            onSkip()
                        },
                    ) {
                        Text(stringResource(R.string.update_skip_version, info.versionName))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private fun isPreRelease(versionName: String): Boolean {
    val version = versionName.lowercase()
    return version.contains("beta") ||
        version.contains("alpha") ||
        version.contains("rc") ||
        version.contains("pre")
}

/**
 * The first screenshot in the release notes becomes a full-bleed hero banner. If it
 * fails to load (offline, dead link) the banner is dropped instead of leaving a gap.
 */
@Composable
private fun ReleaseBanner(url: String) {
    val context = LocalContext.current
    var loading by remember(url) { mutableStateOf(true) }
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) return

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            ExpressiveLoadingIndicator()
        }
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .build(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onLoading = { loading = true },
            onSuccess = { loading = false },
            onError = {
                loading = false
                failed = true
            },
        )
    }
}