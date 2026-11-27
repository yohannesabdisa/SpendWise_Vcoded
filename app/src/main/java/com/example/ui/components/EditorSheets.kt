package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppCategories
import com.example.data.model.BudgetRecord
import com.example.data.model.PriorityLevel
import com.example.data.model.ScheduleRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.util.DateTimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDropdown(
    label: String,
    selectedCategory: String,
    categories: List<String>,
    onCategorySelected: (String) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedCategory,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag(testTag)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            categories.forEach { cat ->
                DropdownMenuItem(
                    text = { Text(cat) },
                    onClick = {
                        onCategorySelected(cat)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorDialog(
    initialTransaction: TransactionRecord? = null,
    initialType: TransactionType = TransactionType.EXPENSE,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        amount: Double,
        type: TransactionType,
        category: String,
        date: String,
        description: String
    ) -> Unit
) {
    var selectedType by remember {
        mutableStateOf(initialTransaction?.transactionType ?: initialType)
    }
    val categories = if (selectedType == TransactionType.INCOME) {
        AppCategories.incomeCategories
    } else {
        AppCategories.expenseCategories
    }
    var title by remember { mutableStateOf(initialTransaction?.title ?: "") }
    var amountText by remember {
        mutableStateOf(
            initialTransaction?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var category by remember {
        mutableStateOf(
            initialTransaction?.category?.takeIf { it in categories } ?: categories.first()
        )
    }
    var date by remember {
        mutableStateOf(initialTransaction?.date?.takeIf { DateTimeUtils.isValidIsoDate(it) } ?: DateTimeUtils.todayIsoDate())
    }
    var description by remember { mutableStateOf(initialTransaction?.description ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                if (initialTransaction == null) {
                    "Add ${selectedType.label}"
                } else {
                    "Edit ${selectedType.label}"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TransactionType.entries.forEachIndexed { index, typeOption ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = TransactionType.entries.size
                            ),
                            selected = selectedType == typeOption,
                            onClick = {
                                selectedType = typeOption
                                val nextCats = if (typeOption == TransactionType.INCOME) {
                                    AppCategories.incomeCategories
                                } else {
                                    AppCategories.expenseCategories
                                }
                                if (category !in nextCats) {
                                    category = nextCats.first()
                                }
                            }
                        ) {
                            Text(typeOption.label)
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text("Title *") },
                    placeholder = {
                        Text(
                            if (selectedType == TransactionType.INCOME) "e.g., Monthly allowance"
                            else "e.g., Campus lunch"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_title_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Amount (ETB) *") },
                    placeholder = { Text("e.g., 500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_amount_input")
                )

                CategoryDropdown(
                    label = "Category *",
                    selectedCategory = category,
                    categories = categories,
                    onCategorySelected = { category = it },
                    testTag = "transaction_category_dropdown"
                )

                DatePickerField(
                    label = "Date",
                    isoDate = date,
                    onDateSelected = {
                        date = it
                        errorMessage = null
                    },
                    testTag = "transaction_date_picker"
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    val today = DateTimeUtils.todayIsoDate()
                    val yesterday = DateTimeUtils.shiftIsoDate(today, -1)
                    FilterChip(
                        selected = date == today,
                        onClick = { date = today },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        selected = date == yesterday,
                        onClick = { date = yesterday },
                        label = { Text("Yesterday") }
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        if (it.length <= 300) description = it
                    },
                    label = { Text("Description (optional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_description_input")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val cleanTitle = title.trim()
                    val parsedAmount = amountText.trim().toDoubleOrNull()
                    when {
                        cleanTitle.isEmpty() -> errorMessage = "Please enter a title."
                        cleanTitle.length > 100 -> errorMessage = "Title must be 100 characters or fewer."
                        parsedAmount == null || parsedAmount <= 0.0 ->
                            errorMessage = "Please enter a positive amount greater than 0."
                        parsedAmount > 100_000_000.0 ->
                            errorMessage = "Amount is too large."
                        !DateTimeUtils.isValidIsoDate(date) ->
                            errorMessage = "Please choose a valid date."
                        else -> {
                            onSave(
                                initialTransaction?.id?.takeIf { it.isNotBlank() },
                                cleanTitle,
                                parsedAmount,
                                selectedType,
                                category,
                                date,
                                description.trim()
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_transaction_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(if (initialTransaction == null) "Save" else "Update")
                }
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = onDismiss
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun BudgetEditorDialog(
    initialBudget: BudgetRecord? = null,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        category: String,
        amount: Double,
        startDate: String,
        endDate: String
    ) -> Unit
) {
    val defaultRange = remember { DateTimeUtils.currentMonthRange() }
    var name by remember { mutableStateOf(initialBudget?.name ?: "") }
    var category by remember {
        mutableStateOf(
            initialBudget?.category?.takeIf { it in AppCategories.expenseCategories }
                ?: AppCategories.expenseCategories.first()
        )
    }
    var amountText by remember {
        mutableStateOf(
            initialBudget?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var startDate by remember {
        mutableStateOf(initialBudget?.startDate?.takeIf { it.isNotBlank() } ?: defaultRange.first)
    }
    var endDate by remember {
        mutableStateOf(initialBudget?.endDate?.takeIf { it.isNotBlank() } ?: defaultRange.second)
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(if (initialBudget == null) "Create Budget" else "Edit Budget")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Budget name *") },
                    placeholder = { Text("e.g., Monthly food budget") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_name_input")
                )

                CategoryDropdown(
                    label = "Expense category *",
                    selectedCategory = category,
                    categories = AppCategories.expenseCategories,
                    onCategorySelected = { category = it },
                    testTag = "budget_category_dropdown"
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Budget limit (ETB) *") },
                    placeholder = { Text("e.g., 2500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_amount_input")
                )

                DatePickerField(
                    label = "Start date",
                    isoDate = startDate,
                    onDateSelected = {
                        startDate = it
                        errorMessage = null
                    },
                    testTag = "budget_start_date_picker"
                )

                DatePickerField(
                    label = "End date",
                    isoDate = endDate,
                    onDateSelected = {
                        endDate = it
                        errorMessage = null
                    },
                    testTag = "budget_end_date_picker"
                )

                TextButton(
                    onClick = {
                        startDate = defaultRange.first
                        endDate = defaultRange.second
                        errorMessage = null
                    }
                ) {
                    Text("Use Current Month (${defaultRange.first} to ${defaultRange.second})")
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val cleanName = name.trim()
                    val parsedAmount = amountText.trim().toDoubleOrNull()
                    when {
                        cleanName.isEmpty() -> errorMessage = "Please enter a budget name."
                        cleanName.length > 80 -> errorMessage = "Budget name must be 80 characters or fewer."
                        parsedAmount == null || parsedAmount <= 0.0 ->
                            errorMessage = "Budget amount must be greater than 0."
                        !DateTimeUtils.isValidIsoDate(startDate) || !DateTimeUtils.isValidIsoDate(endDate) ->
                            errorMessage = "Please choose valid start and end dates."
                        endDate < startDate ->
                            errorMessage = "End date must be on or after the start date."
                        else -> {
                            onSave(
                                initialBudget?.id?.takeIf { it.isNotBlank() },
                                cleanName,
                                category,
                                parsedAmount,
                                startDate,
                                endDate
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_budget_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(if (initialBudget == null) "Create" else "Update")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorDialog(
    initialSchedule: ScheduleRecord? = null,
    defaultDate: String = DateTimeUtils.todayIsoDate(),
    isSubmitting: Boolean,
    findOverlaps: (date: String, startMinutes: Long, endMinutes: Long, excludeId: String?) -> List<ScheduleRecord>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        category: String,
        date: String,
        startMinutes: Long,
        endMinutes: Long,
        priority: PriorityLevel,
        description: String,
        completed: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf(initialSchedule?.title ?: "") }
    var category by remember {
        mutableStateOf(
            initialSchedule?.category?.takeIf { it in AppCategories.activityCategories }
                ?: AppCategories.activityCategories.first()
        )
    }
    var date by remember {
        mutableStateOf(initialSchedule?.date?.takeIf { DateTimeUtils.isValidIsoDate(it) } ?: defaultDate)
    }
    var startMinutes by remember { mutableLongStateOf(initialSchedule?.startMinutes ?: 540L) } // 9:00 AM
    var endMinutes by remember { mutableLongStateOf(initialSchedule?.endMinutes ?: 600L) } // 10:00 AM
    var priority by remember {
        mutableStateOf(initialSchedule?.priorityLevel ?: PriorityLevel.MEDIUM)
    }
    var description by remember { mutableStateOf(initialSchedule?.description ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var overlappingList by remember { mutableStateOf<List<ScheduleRecord>>(emptyList()) }

    fun submitValidated() {
        onSave(
            initialSchedule?.id?.takeIf { it.isNotBlank() },
            title.trim(),
            category,
            date,
            startMinutes,
            endMinutes,
            priority,
            description.trim(),
            initialSchedule?.completed ?: false
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(if (initialSchedule == null) "Add Activity" else "Edit Activity")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text("Activity title *") },
                    placeholder = { Text("e.g., Data Structures Lecture") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_title_input")
                )

                CategoryDropdown(
                    label = "Category *",
                    selectedCategory = category,
                    categories = AppCategories.activityCategories,
                    onCategorySelected = { category = it },
                    testTag = "schedule_category_dropdown"
                )

                DatePickerField(
                    label = "Date",
                    isoDate = date,
                    onDateSelected = {
                        date = it
                        errorMessage = null
                    },
                    testTag = "schedule_date_picker"
                )

                TimePickerField(
                    label = "Start time",
                    minutesOfDay = startMinutes,
                    onTimeSelected = {
                        startMinutes = it
                        errorMessage = null
                    },
                    testTag = "schedule_start_time_picker"
                )

                TimePickerField(
                    label = "End time",
                    minutesOfDay = endMinutes,
                    onTimeSelected = {
                        endMinutes = it
                        errorMessage = null
                    },
                    testTag = "schedule_end_time_picker"
                )

                if (endMinutes > startMinutes) {
                    Text(
                        text = "Duration: ${DateTimeUtils.formatDuration(endMinutes - startMinutes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Text(
                    text = "Priority Level",
                    style = MaterialTheme.typography.labelLarge
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PriorityLevel.entries.forEachIndexed { index, level ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = PriorityLevel.entries.size
                            ),
                            selected = priority == level,
                            onClick = { priority = level }
                        ) {
                            Text(level.label)
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        if (it.length <= 300) description = it
                    },
                    label = { Text("Description (optional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_description_input")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val cleanTitle = title.trim()
                    when {
                        cleanTitle.isEmpty() -> errorMessage = "Please enter an activity title."
                        cleanTitle.length > 100 -> errorMessage = "Title must be 100 characters or fewer."
                        !DateTimeUtils.isValidIsoDate(date) -> errorMessage = "Please select a valid date."
                        endMinutes <= startMinutes ->
                            errorMessage = "End time must be later than start time."
                        else -> {
                            val overlaps = findOverlaps(
                                date,
                                startMinutes,
                                endMinutes,
                                initialSchedule?.id?.takeIf { it.isNotBlank() }
                            )
                            if (overlaps.isNotEmpty()) {
                                overlappingList = overlaps
                            } else {
                                submitValidated()
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("save_schedule_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(if (initialSchedule == null) "Save" else "Update")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (overlappingList.isNotEmpty()) {
        val conflictSummary = overlappingList.joinToString("\n") {
            "• ${it.title} (${DateTimeUtils.formatMinutesAsTime(it.startMinutes)} - ${DateTimeUtils.formatMinutesAsTime(it.endMinutes)})"
        }
        AlertDialog(
            onDismissRequest = { overlappingList = emptyList() },
            title = { Text("Schedule Conflict Detected") },
            text = {
                Column {
                    Text("This activity overlaps with:")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = conflictSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Do you want to save this overlapping activity anyway?")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        overlappingList = emptyList()
                        submitValidated()
                    }
                ) {
                    Text("Save Anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { overlappingList = emptyList() }) {
                    Text("Adjust Time")
                }
            }
        )
    }
}
