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

class CanteenWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (meals, credit) = readWidgetMeals(context, LocalDate.now())
        provideContent {
            WidgetTheme {
                WidgetTap(context = context, target = DeepLinkHelper.TARGET_MEALS) {
                    CanteenContent(
                        context = context,
                        meals = meals,
                        credit = credit,
                    )
                }
            }
        }
    }
}

class CanteenWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CanteenWidget()
}

private val MealDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

@Composable
private fun CanteenContent(
    context: Context,
    meals: List<WidgetMeal>,
    credit: String?,
) {
    val size = LocalSize.current
    val rowCount = widgetRowCount(size.height.value)
    val colors = GlanceTheme.colors

    WidgetCardShell {
        WidgetHeader(
            iconRes = R.drawable.ic_widget_meals,
            tone = WidgetTone.SECONDARY,
            title = context.getString(R.string.tab_meals),
            meta = if (!credit.isNullOrBlank()) {
                context.getString(R.string.widget_credit, credit)
            } else {
                LocalDate.now().format(MealDateFormat)
            },
            countText = meals.size.takeIf { it > 0 }?.toString(),
        )
        Spacer(GlanceModifier.height(6.dp))
        if (meals.isEmpty()) {
            WidgetEmptyHint(text = context.getString(R.string.widget_empty_meals))
        } else {
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                meals.take(rowCount).forEach { meal ->
                    WidgetItemRow(
                        title = meal.name,
                        accent = if (meal.ordered) colors.primary else colors.outline,
                        trailing = if (meal.ordered) "✓" else null,
                        trailingMonospace = false,
                        titleMaxLines = if (rowCount <= 2) 2 else 1,
                    )
                }
            }
        }
    }
}