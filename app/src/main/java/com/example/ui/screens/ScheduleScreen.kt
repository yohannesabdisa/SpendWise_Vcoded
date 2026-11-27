package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ScheduleRecord
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.ScheduleItemCard
import com.example.ui.viewmodel.StudentManagerViewModel
import com.example.util.DateTimeUtils

private enum class ScheduleMode(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    SUMMARY("Summary")
}

@Composable
fun ScheduleScreen(
    schedulesState: UiState<List<ScheduleRecord>>,
    selectedDate: String,
    onSelectedDateChange: (String) -> Unit,
    onAddSchedule: (String) -> Unit,
    onEditSchedule: (ScheduleRecord) -> Unit,
    onDeleteSchedule: (ScheduleRecord) -> Unit,
    onToggleComplete: (ScheduleRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(ScheduleMode.DAILY) }
    var upcomingOnly by remember { mutableStateOf(false) }
    var summaryScopeWeek by remember { mutableStateOf(false) }

    val weekDays = remember(selectedDate) { DateTimeUtils.weekDaysAround(selectedDate) }
    val allSchedules = (schedulesState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & View Switcher
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Schedule & Time",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = DateTimeUtils.formatDisplayDate(selectedDate),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onAddSchedule(selectedDate) },
                            modifier = Modifier.testTag("schedule_add_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add")
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ScheduleMode.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ScheduleMode.entries.size
                                ),
                                selected = mode == option,
                                onClick = { mode = option },
                                modifier = Modifier.testTag("schedule_mode_${option.name.lowercase()}")
                            ) {
                                Text(option.label)
                            }
                        }
                    }
                }
            }
        }

        // Weekly Strip (shown in Weekly mode, and compact date switcher in Daily mode)
        if (mode == ScheduleMode.WEEKLY || mode == ScheduleMode.DAILY) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    onSelectedDateChange(DateTimeUtils.shiftIsoDate(selectedDate, -7))
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Previous week"
                                )
                            }
                            Text(
                                text = "${DateTimeUtils.formatDisplayDate(weekDays.first().isoDate)} – ${DateTimeUtils.formatDisplayDate(weekDays.last().isoDate)}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            IconButton(
                                onClick = {
                                    onSelectedDateChange(DateTimeUtils.shiftIsoDate(selectedDate, 7))
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Next week"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            weekDays.forEach { day ->
                                val isSelected = day.isoDate == selectedDate
                                val hasEvents = allSchedules.any { it.date == day.isoDate }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                day.isToday -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            }
                                        )
                                        .clickable { onSelectedDateChange(day.isoDate) }
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = day.dayShort,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = day.dayNumber,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (hasEvents) {
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.secondary
                                                } else {
                                                    androidx.compose.ui.graphics.Color.Transparent
                                                }
                                            )
                                    )
                                }
                                if (day != weekDays.last()) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        when (schedulesState) {
            is UiState.Loading -> item { LoadingStateCard("Loading your schedule...") }
            is UiState.Error -> item { ErrorStateCard(schedulesState.message) }
            is UiState.Success -> {
                if (mode == ScheduleMode.DAILY || mode == ScheduleMode.WEEKLY) {
                    val dayActivities = allSchedules
                        .filter { it.date == selectedDate }
                        .filter { !upcomingOnly || !it.completed }
                        .sortedBy { it.startMinutes }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val totalDayMins = allSchedules
                                .filter { it.date == selectedDate }
                                .sumOf { it.durationMinutes }
                            Text(
                                text = "Activities (${dayActivities.size}) • ${DateTimeUtils.formatDuration(totalDayMins)} total",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FilterChip(
                                selected = upcomingOnly,
                                onClick = { upcomingOnly = !upcomingOnly },
                                label = { Text("Upcoming Only") }
                            )
                        }
                    }

                    if (dayActivities.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.CalendarMonth,
                                title = "No activities for ${DateTimeUtils.formatDisplayDate(selectedDate)}",
                                subtitle = "Add classes, study blocks, assignments, or personal activities.",
                                actionLabel = "Add Activity",
                                onAction = { onAddSchedule(selectedDate) }
                            )
                        }
                    } else {
                        items(dayActivities, key = { it.id }) { sched ->
                            ScheduleItemCard(
                                schedule = sched,
                                onToggleComplete = { onToggleComplete(sched) },
                                onEdit = { onEditSchedule(sched) },
                                onDelete = { onDeleteSchedule(sched) }
                            )
                        }
                    }
                } else {
                    // Time Allocation Summary Mode
                    val weekIsoSet = weekDays.map { it.isoDate }.toSet()
                    val scopedSchedules = if (summaryScopeWeek) {
                        allSchedules.filter { it.date in weekIsoSet }
                    } else {
                        allSchedules.filter { it.date == selectedDate }
                    }
                    val summary = StudentManagerViewModel.calculateTimeAllocationSummary(scopedSchedules)

                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !summaryScopeWeek,
                                onClick = { summaryScopeWeek = false },
                                label = { Text("Selected Day") }
                            )
                            FilterChip(
                                selected = summaryScopeWeek,
                                onClick = { summaryScopeWeek = true },
                                label = { Text("Selected Week (7 Days)") }
                            )
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (summaryScopeWeek) "Weekly Time Allocation" else "Daily Time Allocation",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryMetricTile(
                                        label = "Total Scheduled",
                                        value = DateTimeUtils.formatDuration(summary.totalMinutes),
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetricTile(
                                        label = "Study Hours",
                                        value = DateTimeUtils.formatDuration(summary.studyMinutes),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryMetricTile(
                                        label = "Class Hours",
                                        value = DateTimeUtils.formatDuration(summary.classMinutes),
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetricTile(
                                        label = "Personal Hours",
                                        value = DateTimeUtils.formatDuration(summary.personalMinutes),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryMetricTile(
                                        label = "Completed",
                                        value = summary.completedCount.toString(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetricTile(
                                        label = "Pending",
                                        value = summary.pendingCount.toString(),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (summary.categoryBreakdown.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.PieChart,
                                title = "No scheduled time yet",
                                subtitle = "Add activities to visualize how your study, class, and personal hours are distributed.",
                                actionLabel = "Add Activity",
                                onAction = { onAddSchedule(selectedDate) }
                            )
                        }
                    } else {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Hours by Activity Category",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    val totalMins = summary.totalMinutes.coerceAtLeast(1L)
                                    summary.categoryBreakdown.forEach { catItem ->
                                        val fraction = (catItem.minutes.toFloat() / totalMins.toFloat()).coerceIn(0f, 1f)
                                        val pct = (fraction * 100).toInt()
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = catItem.category,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Text(
                                                    text = "${DateTimeUtils.formatDuration(catItem.minutes)} ($pct%)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { fraction },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .clip(RoundedCornerShape(4.dp)),
                                                color = MaterialTheme.colorScheme.secondary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
