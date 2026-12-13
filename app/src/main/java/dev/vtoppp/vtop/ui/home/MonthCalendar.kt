@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package dev.vtoppp.vtop.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.data.CalendarDayEvent
import dev.vtoppp.vtop.data.VtopDates
import dev.vtoppp.vtop.data.toLocalDateOrNull
import dev.vtoppp.vtop.ui.theme.AppDimens
import java.time.LocalDate

@Composable
internal fun MonthCalendarCard(
    eventsByDate: Map<String, CalendarDayEvent>,
    monthKey: String,
    todayIso: String,
    onDayClick: (String) -> Unit,
) {
    val first = remember(monthKey) { VtopDates.parseMonthKey(monthKey) } ?: return
    val today = remember(todayIso) { todayIso.toLocalDateOrNull() }
    // Sunday-first grid (VTOP's own column order): Sunday must land in column 0,
    // so the offset is dayOfWeek % 7, not dayOfWeek - 1.
    val windowStart = remember(first) { first.minusDays((first.dayOfWeek.value % 7).toLong()) }

    Surface(
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(AppDimens.CompactPadding)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            for (r in 0 until 6) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val date = windowStart.plusDays((r * 7 + c).toLong())
                        DayCell(
                            date = date,
                            inMonth = date.month == first.month && date.year == first.year,
                            event = eventsByDate[date.toString()],
                            isToday = date == today,
                            onClick = { onDayClick(date.toString()) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            CalendarLegend()
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    event: CalendarDayEvent?,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val category = event?.eventCategory?.uppercase().orEmpty()
    val fill = when (category) {
        "HOLIDAY" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.38f)
        "EXAM" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
        "REMOTE" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.38f)
        "INSTRUCTIONAL", "INFO" -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
        else -> Color.Transparent
    }
    val numberColor = when {
        !inMonth && event == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
        category == "NO_CLASS" -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val description = buildString {
        append(date.format(MONTH_DAY_FORMATTER))
        append(", ")
        append(
            when (category) {
                "HOLIDAY" -> "holiday"
                "EXAM" -> "exam"
                "REMOTE" -> "remote class"
                "NO_CLASS" -> "no class"
                "INFO" -> "event"
                "INSTRUCTIONAL" -> "class day"
                else -> "no entry"
            },
        )
    }
    val dayShape = MaterialTheme.shapes.medium

    Box(
        modifier = modifier
            .height(40.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(dayShape)
                .background(fill)
                .then(
                    if (isToday) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, dayShape)
                    } else {
                        Modifier
                    },
                )
                .clickable(enabled = event != null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium,
                color = numberColor,
            )
            // A noted day that is neither class, holiday nor exam: badge it
            if (category == "INFO") {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface),
                )
            }
        }
    }
}

@Composable
private fun CalendarLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppDimens.ItemGap),
    ) {
        LegendTile(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.38f), "Holiday")
        LegendTile(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f), "Exam")
        LegendTile(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.38f), "Remote")
        LegendTile(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f), "Class")
        LegendEvent(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f), "Event")
    }
}

@Composable
private fun LegendTile(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LegendEvent(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(color),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(
                modifier = Modifier
                    .padding(1.dp)
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface),
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
