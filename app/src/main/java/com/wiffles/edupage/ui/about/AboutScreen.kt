package com.wiffles.edupage.ui.about

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.cards.IconToggleItem
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.cards.SettingsNavigationRow
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.containers.SectionLabel
import com.wiffles.edupage.ui.settings.SettingsViewModel
import com.wiffles.edupage.ui.util.rememberAppHaptics
import com.google.android.gms.oss.licenses.OssLicensesMenuActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "AboutScreen"
private const val AUTHOR_URL = "https://github.com/FoxyIsCoding"
private const val AUTHOR_AVATAR = "https://github.com/FoxyIsCoding.png?size=240"
private const val PROJECT_URL = "https://github.com/holyschool/edupage"
private const val ISSUES_URL = "https://github.com/holyschool/edupage/issues/new"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val haptics = rememberAppHaptics()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.about_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { haptics.virtualKey(); onBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // Update status leads the page: it is a passive row that always reports whether a
            // newer release exists, so the answer is visible without tapping anything.
            AboutUpdatesSection(viewModel = viewModel)

            Spacer(Modifier.height(8.dp))

            AboutFooter()

            Spacer(Modifier.height(8.dp))

            AboutAppInfoSection(viewModel = viewModel)

            Spacer(Modifier.height(8.dp))

            AboutLinksSection(
                onOpenLink = { url ->
                    Log.i(TAG, "opening $url")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        .onFailure { Log.w(TAG, "no browser to open $url") }
                },
                onOpenLicenses = {
                    Log.i(TAG, "opening OSS licenses")
                    context.startActivity(Intent(context, OssLicensesMenuActivity::class.java))
                },
            )

            Spacer(Modifier.height(8.dp))

            ContributorsSection(
                onOpenLink = { url ->
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        .onFailure { Log.w(TAG, "no browser to open $url") }
                },
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AboutFooter() {
    val avatar = rememberRemoteImage(AUTHOR_AVATAR)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val cookie = remember { CookieShape() }
            Surface(
                shape = cookie,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(84.dp),
            ) {
                if (avatar != null) {
                    Image(
                        bitmap = avatar,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(cookie),
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.about_made_by, "FoxyIsCoding"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_credit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun rememberRemoteImage(url: String): ImageBitmap? {
    var image by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        image = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = java.net.URL(url).openStream().use { it.readBytes() }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return image
}

private class CookieShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val outer = minOf(centerX, centerY)
        val inner = outer * 0.86f
        val steps = 24

        val points = (0 until steps).map { i ->
            val radius = if (i % 2 == 0) outer else inner
            val angle = (i.toDouble() / steps) * 2.0 * PI
            Offset(
                (centerX + radius * cos(angle)).toFloat(),
                (centerY + radius * sin(angle)).toFloat(),
            )
        }

        val start = Offset(
            (points[0].x + points[1].x) / 2f,
            (points[0].y + points[1].y) / 2f,
        )
        path.moveTo(start.x, start.y)
        for (i in 0 until steps) {
            val vertex = points[i]
            val next = points[(i + 1) % steps]
            val mid = Offset((vertex.x + next.x) / 2f, (vertex.y + next.y) / 2f)
            path.quadraticBezierTo(vertex.x, vertex.y, mid.x, mid.y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

private data class Contributor(
    val login: String,
    val avatarUrl: String,
    val htmlUrl: String,
    val contributions: Int,
)

private const val CONTRIBUTORS_API =
    "https://api.github.com/repos/holyschool/edupage/contributors?per_page=100"

@Composable
private fun AboutUpdatesSection(viewModel: SettingsViewModel) {
    val haptics = rememberAppHaptics()
    val autoCheckUpdates by viewModel.autoCheckUpdates.collectAsState()
    val prereleaseUpdates by viewModel.prereleaseUpdates.collectAsState()
    val updateState by viewModel.aboutUpdateState.collectAsState()
    val checking = updateState is SettingsViewModel.UpdateCheckState.Checking
    val version = viewModel.appVersionName().ifBlank { "—" }

    // Resolve an idle state automatically so the first row always says yes (update available)
    // or no (up to date) instead of sitting on a generic "Check for updates" label. Re-runs when
    // the release channel changes, because that invalidates the previous answer.
    LaunchedEffect(prereleaseUpdates) {
        if (viewModel.aboutUpdateState.value is SettingsViewModel.UpdateCheckState.Idle) {
            viewModel.checkForUpdatesSilently()
        }
    }

    SectionLabel(
        text = stringResource(R.string.settings_updates_title),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        startPadding = 16.dp,
        topPadding = 4.dp,
    )
    RoundedCardContainer {
        UpdateStatusRow(state = updateState)
        IconToggleItem(
            icon = Icons.Filled.Refresh,
            title = stringResource(R.string.update_auto_check),
            description = stringResource(R.string.update_auto_check_desc, version),
            checked = autoCheckUpdates,
            onCheckedChange = { viewModel.setAutoCheckUpdates(it) },
        )
        IconToggleItem(
            icon = Icons.Rounded.Science,
            title = stringResource(R.string.update_include_prerelease),
            description = stringResource(R.string.update_include_prerelease_desc),
            checked = prereleaseUpdates,
            onCheckedChange = { viewModel.setPrereleaseUpdates(it) },
        )
        SettingsNavigationRow(
            title = stringResource(R.string.settings_check_updates),
            icon = Icons.Filled.Refresh,
            enabled = !checking,
            onClick = {
                haptics.virtualKey()
                viewModel.checkForUpdatesSilently()
            },
        )
    }
}

@Composable
private fun UpdateStatusRow(state: SettingsViewModel.UpdateCheckState) {
    val (title, description, icon) = when (state) {
        is SettingsViewModel.UpdateCheckState.Checking -> Triple(
            stringResource(R.string.about_update_checking),
            stringResource(R.string.settings_check_updates),
            Icons.Filled.Refresh,
        )
        is SettingsViewModel.UpdateCheckState.Available -> Triple(
            stringResource(R.string.about_update_available),
            stringResource(R.string.about_version, state.info.versionName),
            Icons.Rounded.Info,
        )
        is SettingsViewModel.UpdateCheckState.UpToDate -> Triple(
            stringResource(R.string.about_update_uptodate),
            stringResource(R.string.about_version, com.wiffles.edupage.BuildConfig.VERSION_NAME),
            Icons.Rounded.Check,
        )
        is SettingsViewModel.UpdateCheckState.Failed -> Triple(
            stringResource(R.string.about_update_failed),
            state.message.orEmpty(),
            Icons.Rounded.Info,
        )
        else -> Triple(
            stringResource(R.string.about_update_idle),
            stringResource(R.string.settings_check_updates),
            Icons.Filled.Refresh,
        )
    }
    ListItem(
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        supportingContent = description.takeIf { it.isNotBlank() }?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
            }
        },
        leadingContent = { PastelIcon(icon = icon, key = title) },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

@Composable
private fun AboutAppInfoSection(viewModel: SettingsViewModel) {
    val prereleaseUpdates by viewModel.prereleaseUpdates.collectAsState()
    val lastCheckedMs by viewModel.lastUpdateCheckMs.collectAsState()
    val version = viewModel.appVersionName().ifBlank { "—" }
    val lastChecked = remember(lastCheckedMs) {
        if (lastCheckedMs <= 0) {
            null
        } else {
            java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.MEDIUM,
                java.text.DateFormat.SHORT,
            ).format(java.util.Date(lastCheckedMs))
        }
    }
    val buildLabel = if (com.wiffles.edupage.BuildConfig.DEBUG) {
        stringResource(R.string.about_build_debug)
    } else {
        stringResource(R.string.about_build_release)
    }
    val channelLabel = if (prereleaseUpdates) {
        stringResource(R.string.about_update_channel_beta)
    } else {
        stringResource(R.string.about_update_channel_stable)
    }

    SectionLabel(
        text = stringResource(R.string.about_app_info),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        startPadding = 16.dp,
        topPadding = 4.dp,
    )
    RoundedCardContainer {
        AboutInfoRow(stringResource(R.string.about_version_label), version)
        AboutInfoRow(stringResource(R.string.about_build_channel), buildLabel)
        AboutInfoRow(stringResource(R.string.about_update_channel), channelLabel)
        AboutInfoRow(
            stringResource(R.string.about_last_checked_label),
            lastChecked ?: stringResource(R.string.about_never_checked),
        )
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    ListItem(
        headlineContent = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

@Composable
private fun AboutLinksSection(
    onOpenLink: (String) -> Unit,
    onOpenLicenses: () -> Unit,
) {
    SectionLabel(
        text = stringResource(R.string.about_github),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        startPadding = 16.dp,
        topPadding = 4.dp,
    )
    RoundedCardContainer {
        SettingsNavigationRow(
            title = stringResource(R.string.about_project),
            description = PROJECT_URL,
            icon = Icons.Rounded.Code,
            onClick = { onOpenLink(PROJECT_URL) },
        )
        SettingsNavigationRow(
            title = stringResource(R.string.about_report_issue),
            description = ISSUES_URL,
            icon = Icons.Rounded.BugReport,
            onClick = { onOpenLink(ISSUES_URL) },
        )
        SettingsNavigationRow(
            title = stringResource(R.string.about_open_source_licenses),
            description = stringResource(R.string.about_open_source_licenses_desc),
            icon = Icons.Rounded.Description,
            onClick = onOpenLicenses,
        )
    }
}

@Composable
private fun ContributorsSection(onOpenLink: (String) -> Unit) {
    var contributors by remember { mutableStateOf<List<Contributor>>(emptyList()) }

    LaunchedEffect(Unit) {
        contributors = withContext(Dispatchers.IO) { fetchContributors() }
            .filterNot { it.login.equals("FoxyIsCoding", ignoreCase = true) }
    }

    if (contributors.isEmpty()) return

    SectionLabel(
        text = stringResource(R.string.about_contributors),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        startPadding = 16.dp,
        topPadding = 4.dp,
    )
    RoundedCardContainer {
        contributors.forEach { contributor ->
            ContributorRow(contributor = contributor, onOpenLink = onOpenLink)
        }
    }
}

@Composable
private fun ContributorRow(contributor: Contributor, onOpenLink: (String) -> Unit) {
    val haptics = rememberAppHaptics()
    val avatar = rememberRemoteImage(contributor.avatarUrl)
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.virtualKey()
                onOpenLink(contributor.htmlUrl)
            },
        headlineContent = {
            Text(
                text = contributor.login,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = stringResource(R.string.about_contributions, contributor.contributions),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            )
        },
        leadingContent = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(36.dp),
            ) {
                if (avatar != null) {
                    Image(
                        bitmap = avatar,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        trailingContent = {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

private fun fetchContributors(): List<Contributor> = runCatching {
    val connection = (java.net.URL(CONTRIBUTORS_API).openConnection() as HttpURLConnection).apply {
        setRequestProperty("User-Agent", "Edupage2-App")
        setRequestProperty("Accept", "application/vnd.github+json")
        connectTimeout = 8000
        readTimeout = 8000
    }
    val body = connection.inputStream.bufferedReader().use { it.readText() }
    val array = JSONArray(body)
    (0 until array.length()).mapNotNull { index ->
        val obj = array.optJSONObject(index) ?: return@mapNotNull null
        if (obj.optString("type").equals("Bot", ignoreCase = true)) return@mapNotNull null
        val login = obj.optString("login").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        Contributor(
            login = login,
            avatarUrl = obj.optString("avatar_url"),
            htmlUrl = obj.optString("html_url"),
            contributions = obj.optInt("contributions"),
        )
    }
}.getOrElse { emptyList() }
