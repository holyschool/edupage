package com.wiffles.edupage.ui.about

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.util.rememberAppHaptics
import kotlinx.coroutines.launch

/** One page of the multi-step "What's new" walkthrough. */
private data class WhatsNewStep(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val highlights: List<String>,
)

private const val WHATS_NEW_ANONYMOUS_VERSION = "2.0"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewHost(
    visible: Boolean,
    versionName: String,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val haptics = rememberAppHaptics()
    val scope = rememberCoroutineScope()

    val steps = listOf(
        WhatsNewStep(
            icon = Icons.Rounded.AutoAwesome,
            title = stringResource(R.string.whats_new_20_welcome_title),
            description = stringResource(R.string.whats_new_20_welcome_desc),
            highlights = listOf(
                stringResource(R.string.whats_new_20_welcome_b1),
                stringResource(R.string.whats_new_20_welcome_b2),
            ),
        ),
        WhatsNewStep(
            icon = Icons.Rounded.Newspaper,
            title = stringResource(R.string.whats_new_20_news_title),
            description = stringResource(R.string.whats_new_20_news_desc),
            highlights = listOf(
                stringResource(R.string.whats_new_20_news_b1),
                stringResource(R.string.whats_new_20_news_b2),
            ),
        ),
        WhatsNewStep(
            icon = Icons.Rounded.PhotoLibrary,
            title = stringResource(R.string.whats_new_20_photos_title),
            description = stringResource(R.string.whats_new_20_photos_desc),
            highlights = listOf(
                stringResource(R.string.whats_new_20_photos_b1),
                stringResource(R.string.whats_new_20_photos_b2),
            ),
        ),
        WhatsNewStep(
            icon = Icons.AutoMirrored.Rounded.EventNote,
            title = stringResource(R.string.whats_new_20_absences_title),
            description = stringResource(R.string.whats_new_20_absences_desc),
            highlights = listOf(
                stringResource(R.string.whats_new_20_absences_b1),
                stringResource(R.string.whats_new_20_absences_b2),
            ),
        ),
        WhatsNewStep(
            icon = Icons.Rounded.Forum,
            title = stringResource(R.string.whats_new_20_messages_title),
            description = stringResource(R.string.whats_new_20_messages_desc),
            highlights = listOf(
                stringResource(R.string.whats_new_20_messages_b1),
                stringResource(R.string.whats_new_20_messages_b2),
            ),
        ),
        WhatsNewStep(
            icon = Icons.AutoMirrored.Rounded.MenuBook,
            title = stringResource(R.string.whats_new_20_curriculum_title),
            description = stringResource(R.string.whats_new_20_curriculum_desc),
            highlights = listOf(
                stringResource(R.string.whats_new_20_curriculum_b1),
                stringResource(R.string.whats_new_20_curriculum_b2),
            ),
        ),
        WhatsNewStep(
            icon = Icons.Rounded.Grade,
            title = stringResource(R.string.whats_new_20_grades_title),
            description = stringResource(R.string.whats_new_20_grades_desc),
            highlights = listOf(
                stringResource(R.string.whats_new_20_grades_b1),
                stringResource(R.string.whats_new_20_grades_b2),
            ),
        ),
        WhatsNewStep(
            icon = Icons.Rounded.Tune,
            title = stringResource(R.string.whats_new_20_personalize_title),
            description = stringResource(R.string.whats_new_20_personalize_desc),
            highlights = listOf(
                stringResource(R.string.whats_new_20_personalize_b1),
                stringResource(R.string.whats_new_20_personalize_b2),
            ),
        ),
    )

    val pagerState = rememberPagerState(pageCount = { steps.size })
    val isLastPage = pagerState.currentPage == steps.lastIndex

    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.whats_new_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                VersionPill(
                    label = versionName.ifBlank { WHATS_NEW_ANONYMOUS_VERSION },
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp),
                verticalAlignment = Alignment.Top,
            ) { page ->
                WhatsNewStepPage(step = steps[page])
            }

            StepDots(
                stepCount = steps.size,
                currentStep = pagerState.currentPage,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pagerState.currentPage > 0) {
                    OutlinedButton(
                        onClick = {
                            haptics.virtualKey()
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.whats_new_back),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Button(
                    onClick = {
                        haptics.virtualKey()
                        if (isLastPage) {
                            onDismiss()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    Text(
                        text = if (isLastPage) {
                            stringResource(R.string.whats_new_start)
                        } else {
                            stringResource(R.string.whats_new_next)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = if (isLastPage) Icons.Rounded.Check
                        else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WhatsNewStepPage(step: WhatsNewStep) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PastelIcon(
            icon = step.icon,
            key = step.title,
            containerSize = 76.dp,
            iconSize = 38.dp,
            shape = RoundedCornerShape(24.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = step.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = step.description,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (step.highlights.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            RoundedCardContainer(modifier = Modifier.fillMaxWidth()) {
                step.highlights.forEach { highlight ->
                    WhatsNewHighlight(text = highlight)
                }
            }
        }
    }
}

@Composable
private fun WhatsNewHighlight(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun StepDots(
    stepCount: Int,
    currentStep: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(stepCount) { index ->
            val active = index == currentStep
            val width by animateDpAsState(
                targetValue = if (active) 22.dp else 8.dp,
                label = "whats-new-dot",
            )
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(width)
                    .background(
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

@Composable
private fun VersionPill(label: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}
