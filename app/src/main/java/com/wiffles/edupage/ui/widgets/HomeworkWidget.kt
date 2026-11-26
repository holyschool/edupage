package com.wiffles.edupage.ui.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import com.wiffles.edupage.R
import com.wiffles.edupage.notification.DeepLinkHelper
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class HomeworkWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val items = readWidgetHomework(context)
        provideContent {
            WidgetTheme {
                WidgetTap(context = context, target = DeepLinkHelper.TARGET_HOMEWORK) {
                    HomeworkContent(context = context, items = items)
                }
            }
        }
    }
}

class HomeworkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HomeworkWidget()
}

private val DueFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

@Composable
private fun HomeworkContent(
    context: Context,
    items: List<WidgetHomework>,
) {
    val size = LocalSize.current
    val today = LocalDate.now()

    val rowCount = widgetRowCount(size.height.value)
    val twoLineTitles = size.width.value >= 220f && size.height.value >= 240f

    WidgetCardShell {
        WidgetHeader(
            iconRes = R.drawable.ic_notif_homework,
            tone = WidgetTone.TERTIARY,
            title = context.getString(R.string.widget_homework_title),
            meta = context.getString(R.string.widget_homework_desc),
            countText = items.size.takeIf { it > 0 }?.toString(),
        )
        Spacer(GlanceModifier.height(6.dp))
        if (items.isEmpty()) {
            WidgetEmptyHint(text = context.getString(R.string.widget_empty_homework))
        } else {
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                items.take(rowCount).forEach { item ->
                    val due = runCatching { LocalDate.parse(item.date) }.getOrNull()
                    val isLate = due != null && due.isBefore(today)

                    WidgetItemRow(
                        title = item.title,
                        meta = item.subject.takeIf { it.isNotBlank() },
                        trailing = dueLabel(context, due, today),
                        accent = accentOrNull(item.colorArgb)
                            ?: WidgetTone.TERTIARY.solid(GlanceTheme.colors),
                        trailingEmphasis = isLate,
                        trailingMonospace = false,
                        titleMaxLines = if (twoLineTitles) 2 else 1,
                    )
                }
            }
        }
    }
}

/** "Today", "Tomorrow", "Late" or a short date, matching how the app describes deadlines. */
private fun dueLabel(context: Context, due: LocalDate?, today: LocalDate): String? = when {
    due == null -> null
    due.isBefore(today) -> context.getString(R.string.widget_due_late)
    due == today -> context.getString(R.string.widget_day_today)
    due == today.plusDays(1) -> context.getString(R.string.widget_day_tomorrow)
    else -> due.format(DueFormat)
}
