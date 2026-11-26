package com.wiffles.edupage.ui.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import com.wiffles.edupage.R
import com.wiffles.edupage.data.SubjectStyleStore
import com.wiffles.edupage.notification.DeepLinkHelper
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class TimetableWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (date, lessons) = readWidgetTimetable(context)
        val visibleLessons = lessons.filter { !it.cancelled }
        provideContent {
            WidgetTheme {
                WidgetTap(context = context, target = DeepLinkHelper.TARGET_TIMETABLE) {
                    TimetableContent(
                        context = context,
                        date = date,
                        lessons = visibleLessons,
                    )
                }
            }
        }
    }
}

class TimetableWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TimetableWidget()
}

private val TimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm", Locale.getDefault())
private val DateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

@Composable
private fun TimetableContent(
    context: Context,
    date: LocalDate,
    lessons: List<WidgetLesson>,
) {
    val size = LocalSize.current
    val now = LocalTime.now()
    val today = LocalDate.now()
    val isToday = date == today

    val rowCount = widgetRowCount(size.height.value)
    val showMeta = size.width.value >= 150f
    val shortSubjects = size.width.value < 200f

    val upcoming = if (isToday) lessons.filter { it.end == null || it.end.isAfter(now) } else lessons
    val visible = (if (upcoming.size >= 2) upcoming else lessons).take(rowCount)

    val darkTheme = resolveDarkTheme(context)
    val styles = remember(context) { SubjectStyleStore(context) }

    WidgetCardShell {
        WidgetHeader(
            iconRes = R.drawable.ic_widget_timetable,
            tone = WidgetTone.PRIMARY,
            title = context.getString(R.string.tab_timetable),
            meta = dayLabel(context, date, today),
            countText = lessons.size.takeIf { it > 0 }?.toString(),
        )
        Spacer(GlanceModifier.height(6.dp))
        if (visible.isEmpty()) {
            WidgetEmptyHint(text = context.getString(R.string.widget_empty_lessons))
        } else {
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                visible.forEach { lesson ->
                    val isNow = isToday && lesson.start != null && lesson.end != null &&
                        !now.isBefore(lesson.start) && now.isBefore(lesson.end)

                    WidgetItemRow(
                        title = lesson.displaySubject(short = shortSubjects),
                        meta = if (showMeta) lessonMeta(lesson, includeTeacher = !shortSubjects) else null,
                        trailing = if (isNow) {
                            context.getString(R.string.widget_now)
                        } else {
                            lesson.start?.format(TimeFormat)
                        },
                        trailingMonospace = !isNow,
                        accent = subjectAccent(
                            customArgb = styles.get(lesson.subject)?.colorArgb,
                            subject = lesson.subject,
                            darkTheme = darkTheme,
                        ),
                        emphasized = isNow,
                    )
                }
            }
        }
    }
}

/** "Today", "Tomorrow" or nothing, followed by the date so the widget is never ambiguous. */
private fun dayLabel(context: Context, date: LocalDate, today: LocalDate): String {
    val relative = when (date) {
        today -> context.getString(R.string.widget_day_today)
        today.plusDays(1) -> context.getString(R.string.widget_day_tomorrow)
        else -> null
    }
    return listOfNotNull(relative, date.format(DateFormat)).joinToString(" · ")
}

private fun lessonMeta(lesson: WidgetLesson, includeTeacher: Boolean): String? {
    val parts = buildList {
        lesson.room?.takeIf { it.isNotBlank() }?.let(::add)
        if (includeTeacher) lesson.teacher?.takeIf { it.isNotBlank() }?.let(::add)
    }
    return parts.joinToString(" · ").takeIf { it.isNotBlank() }
}
