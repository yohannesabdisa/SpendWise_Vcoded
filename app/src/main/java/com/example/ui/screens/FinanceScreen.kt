package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppCategories
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.viewmodel.FinanceDashboardMetrics
import com.example.util.DateTimeUtils
import com.google.firebase.Timestamp

private enum class TypeFilter(val label: String) {
    ALL("All"),
    INCOME("Income"),
    EXPENSE("Expense")
}

private enum class DateFilterMode(val label: String) {
    ALL("All Dates"),
    THIS_MONTH("This Month"),
    TODAY("Today"),
    CUSTOM("Custom Date")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    transactionsState: UiState<List<TransactionRecord>>,
    financeMetrics: FinanceDashboardMetrics,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onEditTransaction: (TransactionRecord) -> Unit,
    onDeleteTransaction: (TransactionRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    var dateFilterMode by remember { mutableStateOf(DateFilterMode.ALL) }
    var customDate by remember { mutableStateOf(DateTimeUtils.todayIsoDate()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var sortNewestFirst by remember { mutableStateOf(true) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    val availableCategories = remember(typeFilter) {
        val base = when (typeFilter) {
            TypeFilter.ALL -> AppCategories.incomeCategories + AppCategories.expenseCategories
            TypeFilter.INCOME -> AppCategories.incomeCategories
            TypeFilter.EXPENSE -> AppCategories.expenseCategories
        }
        listOf("All Categories") + base.distinct()
    }

    if (selectedCategory !in availableCategories) {
        selectedCategory = "All Categories"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Card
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
                    Text(
                        text = "Personal Finance",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FinanceSummaryPill(
                            label = "Balance",
                            value = DateTimeUtils.formatEtb(financeMetrics.availableBalance),
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        FinanceSummaryPill(
                            label = "Total Income",
                            value = DateTimeUtils.formatEtb(financeMetrics.totalIncome),
                            valueColor = financeColors.income,
                            modifier = Modifier.weight(1f)
                        )
                        FinanceSummaryPill(
                            label = "Total Expense",
                            value = DateTimeUtils.formatEtb(financeMetrics.totalExpense),
                            valueColor = financeColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onAddIncome,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = financeColors.income
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("finance_add_income_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Income")
                        }
                        Button(
                            onClick = onAddExpense,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = financeColors.expense
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("finance_add_expense_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Expense")
                        }
                    }
                }
            }
        }

        // Search & Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by transaction title...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_search_input")
                )

                // Type filter + Sort
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TypeFilter.entries.forEach { option ->
                        FilterChip(
                            selected = typeFilter == option,
                            onClick = { typeFilter = option },
                            label = { Text(option.label) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { sortNewestFirst = !sortNewestFirst },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (sortNewestFirst) "Newest" else "Oldest") }
                    )
                }

                // Category dropdown + Date filter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExposedDropdownMenuBox(
                        expanded = categoryDropdownExpanded,
                        onExpandedChange = { categoryDropdownExpanded = !categoryDropdownExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = selectedCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = categoryDropdownExpanded,
                            onDismissRequest = { categoryDropdownExpanded = false }
                        ) {
                            availableCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        selectedCategory = cat
                                        categoryDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Date filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateFilterMode.entries.forEach { mode ->
                        val label = if (mode == DateFilterMode.CUSTOM && dateFilterMode == DateFilterMode.CUSTOM) {
                            DateTimeUtils.formatDisplayDate(customDate)
                        } else {
                            mode.label
                        }
                        FilterChip(
                            selected = dateFilterMode == mode,
                            onClick = {
                                if (mode == DateFilterMode.CUSTOM) {
                                    showDatePicker = true
                                } else {
                                    dateFilterMode = mode
                                }
                            },
                            leadingIcon = if (mode == DateFilterMode.CUSTOM) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Transaction List
        when (transactionsState) {
            is UiState.Loading -> item { LoadingStateCard("Loading transaction history...") }
            is UiState.Error -> item { ErrorStateCard(transactionsState.message) }
            is UiState.Success -> {
                val today = DateTimeUtils.todayIsoDate()
                val monthPrefix = DateTimeUtils.currentMonthPrefix()
                val query = searchQuery.trim()

                val filtered = transactionsState.data
                    .filter { tx ->
                        val matchesType = when (typeFilter) {
                            TypeFilter.ALL -> true
                            TypeFilter.INCOME -> tx.transactionType == TransactionType.INCOME
                            TypeFilter.EXPENSE -> tx.transactionType == TransactionType.EXPENSE
                        }
                        val matchesCat = selectedCategory == "All Categories" ||
                            tx.category.equals(selectedCategory, ignoreCase = true)
                        val matchesQuery = query.isEmpty() ||
                            tx.title.contains(query, ignoreCase = true) ||
                            tx.category.contains(query, ignoreCase = true)
                        val matchesDate = when (dateFilterMode) {
                            DateFilterMode.ALL -> true
                            DateFilterMode.THIS_MONTH -> tx.date.startsWith(monthPrefix)
                            DateFilterMode.TODAY -> tx.date == today
                            DateFilterMode.CUSTOM -> tx.date == customDate
                        }
                        matchesType && matchesCat && matchesQuery && matchesDate
                    }
                    .let { list ->
                        if (sortNewestFirst) {
                            list.sortedWith(
                                compareByDescending<TransactionRecord> { it.date }
                                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                            )
                        } else {
                            list.sortedWith(
                                compareBy<TransactionRecord> { it.date }
                                    .thenBy { it.createdAt ?: Timestamp(0, 0) }
                            )
                        }
                    }

                item {
                    val filteredTotal = filtered.sumOf {
                        if (it.transactionType == TransactionType.INCOME) it.amount else -it.amount
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filtered.size} transaction${if (filtered.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Net: ${DateTimeUtils.formatEtb(filteredTotal)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = if (transactionsState.data.isEmpty()) {
                                "No financial records yet"
                            } else {
                                "No matching transactions"
                            },
                            subtitle = if (transactionsState.data.isEmpty()) {
                                "Tap Income or Expense above to record your first transaction in ETB."
                            } else {
                                "Try clearing your search or changing the category/date filters."
                            },
                            actionLabel = if (transactionsState.data.isEmpty()) "Add Income" else "Reset Filters",
                            onAction = {
                                if (transactionsState.data.isEmpty()) {
                                    onAddIncome()
                                } else {
                                    searchQuery = ""
                                    typeFilter = TypeFilter.ALL
                                    selectedCategory = "All Categories"
                                    dateFilterMode = DateFilterMode.ALL
                                }
                            }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { tx ->
                        TransactionItemCard(
                            transaction = tx,
                            onEdit = { onEditTransaction(tx) },
                            onDelete = { onDeleteTransaction(tx) }
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateTimeUtils.isoDateToUtcMillis(customDate)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            customDate = DateTimeUtils.millisToIsoDate(millis)
                            dateFilterMode = DateFilterMode.CUSTOM
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Filter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun FinanceSummaryPill(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
