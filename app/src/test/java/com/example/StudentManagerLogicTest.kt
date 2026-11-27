package com.example

import com.example.data.model.BudgetRecord
import com.example.data.model.PriorityLevel
import com.example.data.model.ScheduleRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.ui.viewmodel.StudentManagerViewModel
import com.example.util.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentManagerLogicTest {

    @Test
    fun `available balance and monthly metrics calculate accurately`() {
        val transactions = listOf(
            TransactionRecord(
                id = "1",
                title = "Monthly Allowance",
                amount = 4000.0,
                type = TransactionType.INCOME.name,
                category = "Monthly allowance",
                date = "2026-11-01"
            ),
            TransactionRecord(
                id = "2",
                title = "Tutoring",
                amount = 1500.0,
                type = TransactionType.INCOME.name,
                category = "Part-time work",
                date = "2026-10-20"
            ),
            TransactionRecord(
                id = "3",
                title = "Cafeteria",
                amount = 1200.0,
                type = TransactionType.EXPENSE.name,
                category = "Food",
                date = "2026-11-12"
            )
        )
        val budgets = listOf(
            BudgetRecord(
                id = "b1",
                name = "Nov Food",
                category = "Food",
                amount = 2000.0,
                startDate = "2026-11-01",
                endDate = "2026-11-30"
            )
        )
        val progress = StudentManagerViewModel.calculateBudgetProgress(budgets, transactions)
        val metrics = StudentManagerViewModel.calculateFinanceMetrics(transactions, progress, "2026-11-25")

        assertEquals(5500.0, metrics.totalIncome, 0.001)
        assertEquals(1200.0, metrics.totalExpense, 0.001)
        assertEquals(4300.0, metrics.availableBalance, 0.001)
        assertEquals(4000.0, metrics.monthlyIncome, 0.001)
        assertEquals(1200.0, metrics.monthlyExpense, 0.001)
        assertEquals(800.0, metrics.remainingMonthlyBudget, 0.001)
        assertTrue(metrics.hasActiveBudgets)
    }

    @Test
    fun `budget progress detects 80 percent warning and exceeded thresholds`() {
        val budgets = listOf(
            BudgetRecord(
                id = "b_warn",
                name = "Food",
                category = "Food",
                amount = 1000.0,
                startDate = "2026-11-01",
                endDate = "2026-11-30"
            ),
            BudgetRecord(
                id = "b_over",
                name = "Transport",
                category = "Transportation",
                amount = 500.0,
                startDate = "2026-11-01",
                endDate = "2026-11-30"
            )
        )
        val transactions = listOf(
            TransactionRecord(
                id = "t1",
                title = "Groceries",
                amount = 850.0,
                type = TransactionType.EXPENSE.name,
                category = "Food",
                date = "2026-11-10"
            ),
            TransactionRecord(
                id = "t2",
                title = "Taxi",
                amount = 650.0,
                type = TransactionType.EXPENSE.name,
                category = "Transportation",
                date = "2026-11-15"
            ),
            TransactionRecord(
                id = "t3",
                title = "October Food (out of range)",
                amount = 500.0,
                type = TransactionType.EXPENSE.name,
                category = "Food",
                date = "2026-10-29"
            )
        )

        val progress = StudentManagerViewModel.calculateBudgetProgress(budgets, transactions)
        val food = progress.first { it.budget.id == "b_warn" }
        val transport = progress.first { it.budget.id == "b_over" }

        assertEquals(850.0, food.spent, 0.001)
        assertEquals(150.0, food.remaining, 0.001)
        assertTrue(food.isWarning80)
        assertFalse(food.isExceeded)

        assertEquals(650.0, transport.spent, 0.001)
        assertEquals(-150.0, transport.remaining, 0.001)
        assertFalse(transport.isWarning80)
        assertTrue(transport.isExceeded)
    }

    @Test
    fun `schedule duration, today metrics, and time allocation summary calculate properly`() {
        val schedules = listOf(
            ScheduleRecord(
                id = "s1",
                title = "Algorithms Class",
                category = "Class",
                date = "2026-11-25",
                startMinutes = 540L, // 9:00 AM
                endMinutes = 660L,   // 11:00 AM (120m)
                priority = PriorityLevel.HIGH.name,
                completed = true
            ),
            ScheduleRecord(
                id = "s2",
                title = "Database Study",
                category = "Personal study",
                date = "2026-11-25",
                startMinutes = 840L, // 2:00 PM
                endMinutes = 930L,   // 3:30 PM (90m)
                priority = PriorityLevel.MEDIUM.name,
                completed = false
            ),
            ScheduleRecord(
                id = "s3",
                title = "Jogging",
                category = "Exercise",
                date = "2026-11-25",
                startMinutes = 1020L, // 5:00 PM
                endMinutes = 1080L,   // 6:00 PM (60m)
                priority = PriorityLevel.LOW.name,
                completed = false
            )
        )

        assertEquals(120L, schedules[0].durationMinutes)
        assertEquals(90L, schedules[1].durationMinutes)

        val todayMetrics = StudentManagerViewModel.calculateTodayScheduleMetrics(
            schedules = schedules,
            todayIso = "2026-11-25",
            currentMinutes = 600L
        )
        assertEquals(3, todayMetrics.todayActivities.size)
        assertEquals(1, todayMetrics.completedCount)
        assertEquals(2, todayMetrics.remainingCount)
        assertEquals("s2", todayMetrics.nextUpcomingActivity?.id)

        val summary = StudentManagerViewModel.calculateTimeAllocationSummary(schedules)
        assertEquals(270L, summary.totalMinutes)
        assertEquals(120L, summary.classMinutes)
        assertEquals(90L, summary.studyMinutes)
        assertEquals(60L, summary.personalMinutes)
        assertEquals(1, summary.completedCount)
        assertEquals(2, summary.pendingCount)
    }

    @Test
    fun `date validation and ETB formatting work properly`() {
        assertTrue(DateTimeUtils.isValidIsoDate("2026-11-25"))
        assertFalse(DateTimeUtils.isValidIsoDate("2026-02-30"))
        assertFalse(DateTimeUtils.isValidIsoDate("25-11-2026"))
        assertEquals("1,500 ETB", DateTimeUtils.formatEtb(1500.0))
        assertEquals("1h 30m", DateTimeUtils.formatDuration(90L))
    }
}
