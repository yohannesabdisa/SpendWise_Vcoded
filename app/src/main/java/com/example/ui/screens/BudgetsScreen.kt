package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BudgetProgress
import com.example.data.model.BudgetRecord
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateTimeUtils
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    budgetsState: UiState<List<BudgetRecord>>,
    budgetProgressList: List<BudgetProgress>,
    onCreateBudget: () -> Unit,
    onEditBudget: (BudgetRecord) -> Unit,
    onDeleteBudget: (BudgetRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = DateTimeUtils.todayIsoDate()
    val activeBudgets = budgetProgressList.filter {
        today >= it.budget.startDate && today <= it.budget.endDate
    }
    val totalActiveLimit = activeBudgets.sumOf { it.budget.amount }
    val totalActiveSpent = activeBudgets.sumOf { it.spent }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Monthly Budgets",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "${activeBudgets.size} active budget${if (activeBudgets.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onCreateBudget,
                            modifier = Modifier.testTag("budgets_create_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create")
                        }
                    }

                    if (activeBudgets.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Total Budgeted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = DateTimeUtils.formatEtb(totalActiveLimit),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Spent Across Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = DateTimeUtils.formatEtb(totalActiveSpent),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        when (budgetsState) {
            is UiState.Loading -> item { LoadingStateCard("Loading your budgets...") }
            is UiState.Error -> item { ErrorStateCard(budgetsState.message) }
            is UiState.Success -> {
                if (budgetProgressList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.PieChart,
                            title = "No budgets created yet",
                            subtitle = "Set spending limits for Food, Transportation, Internet, or Education in ETB.",
                            actionLabel = "Create First Budget",
                            onAction = onCreateBudget
                        )
                    }
                } else {
                    items(budgetProgressList, key = { it.budget.id }) { item ->
                        BudgetCard(
                            progress = item,
                            isActive = today >= item.budget.startDate && today <= item.budget.endDate,
                            onEdit = { onEditBudget(item.budget) },
                            onDelete = { onDeleteBudget(item.budget) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetCard(
    progress: BudgetProgress,
    isActive: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val budget = progress.budget
    val barColor = when {
        progress.isExceeded -> financeColors.expense
        progress.isWarning80 -> financeColors.warning
        else -> financeColors.income
    }
    val fraction = (progress.percentageUsed / 100f).coerceIn(0f, 1f)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = budget.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            color = if (isActive) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isActive) "Active" else "Inactive",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${budget.category} • ${DateTimeUtils.formatDisplayDate(budget.startDate)} – ${DateTimeUtils.formatDisplayDate(budget.endDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit budget",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete budget",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { fraction },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Spent: ${DateTimeUtils.formatEtb(progress.spent)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Limit: ${DateTimeUtils.formatEtb(budget.amount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${progress.percentageUsed.roundToInt()}% used",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = barColor
                    )
                    Text(
                        text = if (progress.remaining >= 0) {
                            "Remaining: ${DateTimeUtils.formatEtb(progress.remaining)}"
                        } else {
                            "Over by: ${DateTimeUtils.formatEtb(-progress.remaining)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (progress.remaining >= 0) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            financeColors.expense
                        }
                    )
                }
            }

            if (progress.isExceeded) {
                BudgetAlertBanner(
                    icon = Icons.Default.ErrorOutline,
                    text = "Budget exceeded! Spending has gone past your limit.",
                    containerColor = financeColors.expenseContainer,
                    contentColor = financeColors.expense
                )
            } else if (progress.isWarning80) {
                BudgetAlertBanner(
                    icon = Icons.Default.WarningAmber,
                    text = "Warning: You have used ${progress.percentageUsed.roundToInt()}% of this budget.",
                    containerColor = financeColors.warningContainer,
                    contentColor = financeColors.warning
                )
            }
        }
    }
}

@Composable
private fun BudgetAlertBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}
