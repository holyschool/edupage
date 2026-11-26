package com.wiffles.edupage.ui.widgets

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.wiffles.edupage.MainActivity
import com.wiffles.edupage.notification.DeepLinkHelper

@Composable
fun WidgetTap(
    context: Context,
    target: String,
    content: @Composable () -> Unit,
) {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(DeepLinkHelper.EXTRA_DEEP_LINK_TARGET, target)
    }
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionStartActivity(intent)),
    ) {
        content()
    }
}

@Composable
fun WidgetCardShell(content: @Composable () -> Unit) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        content()
    }
}

/**
 * Icon bubble, title, one line of context and an optional count chip.
 *
 * Sizes are deliberately compact: the header should never eat the space the list needs on a
 * 4×2 home-screen cell.
 */
@Composable
fun WidgetHeader(
    @DrawableRes iconRes: Int,
    tone: WidgetTone,
    title: String,
    meta: String? = null,
    countText: String? = null,
) {
    val colors = GlanceTheme.colors
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .size(38.dp)
                .background(tone.container(colors))
                .cornerRadius(13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(tone.onContainer(colors)),
                modifier = GlanceModifier.size(21.dp),
            )
        }
        Spacer(GlanceModifier.width(11.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = title,
                style = TextStyle(
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                ),
                maxLines = 1,
            )
            if (meta != null) {
                Text(
                    text = meta,
                    style = TextStyle(
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
        if (countText != null) {
            Spacer(GlanceModifier.width(8.dp))
            Text(
                text = countText,
                style = TextStyle(
                    color = tone.onContainer(colors),
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .background(tone.container(colors))
                    .cornerRadius(50.dp)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
    }
}

/**
 * One line item: optional colour bar, a title with a supporting line, and a trailing value.
 *
 * [emphasized] fills the row with the primary container, used for the lesson that is running right
 * now. [trailingEmphasis] colours only the trailing text (a late homework deadline).
 */
@Composable
fun WidgetItemRow(
    title: String,
    meta: String? = null,
    trailing: String? = null,
    accent: ColorProvider? = null,
    emphasized: Boolean = false,
    trailingEmphasis: Boolean = false,
    trailingMonospace: Boolean = true,
    titleMaxLines: Int = 1,
) {
    val colors = GlanceTheme.colors
    val rowModifier = if (emphasized) {
        GlanceModifier
            .background(colors.primaryContainer)
            .cornerRadius(12.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    } else {
        GlanceModifier.padding(horizontal = 2.dp, vertical = 6.dp)
    }
    Row(
        modifier = GlanceModifier.fillMaxWidth().then(rowModifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (accent != null) {
            Box(
                modifier = GlanceModifier
                    .width(3.dp)
                    .height(22.dp)
                    .background(accent)
                    .cornerRadius(50.dp),
            ) {}
            Spacer(GlanceModifier.width(9.dp))
        }
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = title,
                style = TextStyle(
                    color = if (emphasized) colors.onPrimaryContainer else colors.onSurface,
                    fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 14.sp,
                ),
                maxLines = titleMaxLines,
            )
            if (meta != null) {
                Text(
                    text = meta,
                    style = TextStyle(
                        color = if (emphasized) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
        if (trailing != null) {
            Spacer(GlanceModifier.width(8.dp))
            Text(
                text = trailing,
                style = TextStyle(
                    color = when {
                        trailingEmphasis -> colors.error
                        emphasized -> colors.onPrimaryContainer
                        else -> colors.onSurfaceVariant
                    },
                    fontFamily = if (trailingMonospace) FontFamily.Monospace else null,
                    fontWeight = if (trailingEmphasis) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 12.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun WidgetProgressBar(progress: Float, barWidth: Dp) {
    LinearProgressIndicator(
        progress = progress.coerceIn(0f, 1f),
        modifier = GlanceModifier
            .width(barWidth.coerceAtLeast(0.dp))
            .height(8.dp),
        color = GlanceTheme.colors.primary,
        backgroundColor = GlanceTheme.colors.surfaceVariant,
    )
}

/** Roughly how much vertical space the card padding, header and gap take before the first row. */
private const val CHROME_HEIGHT_DP = 56f

/** Height of one two-line row including its padding. */
private const val ROW_HEIGHT_DP = 42f

/**
 * How many list rows fit in a widget of [heightDp], clamped so a widget always shows at least one
 * row and never grows taller than the space it has.
 */
fun widgetRowCount(heightDp: Float): Int =
    ((heightDp - CHROME_HEIGHT_DP) / ROW_HEIGHT_DP).toInt().coerceIn(1, 5)

@Composable
fun WidgetEmptyHint(text: String) {
    Text(
        text = text,
        style = TextStyle(
            color = GlanceTheme.colors.onSurfaceVariant,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        ),
        maxLines = 2,
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 10.dp),
    )
}
