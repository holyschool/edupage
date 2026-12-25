package com.wiffles.edupage.ui.announcements

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.wiffles.edupage.R
import com.wiffles.edupage.network.BackendRegistrationManager
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet

/**
 * Shows admin announcements one at a time as a bottom sheet. Fetching continues
 * even while [enabled] is false (another sheet is open); only presentation is
 * deferred so two modal sheets never fight for the same frame.
 *
 * This is the ONLY surface for admin announcements: they deliberately never
 * post a system notification, so the user is not interrupted outside the app.
 */
@Composable
fun AnnouncementSheetHost(enabled: Boolean) {
    val viewModel: AnnouncementsViewModel = hiltViewModel()
    val queue by viewModel.queue.collectAsState()
    val current = queue.firstOrNull()
    val bannerKey = remember(viewModel) { viewModel.bannerAuthKey() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.check()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { viewModel.check() }

    if (!enabled || current == null) return
    AnnouncementSheet(
        announcement = current,
        bannerKey = bannerKey,
        onDismiss = { viewModel.dismiss(current) },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AnnouncementSheet(
    announcement: BackendRegistrationManager.AppAnnouncement,
    bannerKey: String,
    onDismiss: () -> Unit,
) {
    val accent = when (announcement.level) {
        "critical" -> MaterialTheme.colorScheme.error
        "warning" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val icon = when (announcement.level) {
        "critical" -> Icons.Rounded.PriorityHigh
        "warning" -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.Campaign
    }
    val badge = when (announcement.level) {
        "critical" -> R.string.announcement_badge_critical
        "warning" -> R.string.announcement_badge_warning
        else -> R.string.announcement_badge_info
    }

    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            announcement.bannerUrl?.let { url ->
                AnnouncementBanner(url = url, appKey = bannerKey)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(icon, contentDescription = null, tint = accent)
                Text(
                    text = stringResource(badge),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
            Text(
                text = announcement.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = announcement.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            )
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            ) {
                Text(stringResource(R.string.announcements_got_it))
            }
        }
    }
}

/**
 * Optional admin banner. It is fetched from our own backend with the same app
 * key as the feed, so the image cannot be hotlinked to a third party. If it
 * fails (offline, expired, bad file) the banner is dropped instead of leaving
 * a gap in the sheet.
 */
@Composable
private fun AnnouncementBanner(url: String, appKey: String) {
    val context = LocalContext.current
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) return

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .addHeader("Authorization", "Bearer $appKey")
                .build(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onError = { failed = true },
        )
    }
}