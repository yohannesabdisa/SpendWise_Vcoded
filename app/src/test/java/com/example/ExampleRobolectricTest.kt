package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ScheduleRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.StudentFinanceTheme
import com.example.ui.viewmodel.FinanceDashboardMetrics
import com.example.ui.viewmodel.TodayScheduleMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app resources have updated app name and firestore database id`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals("Student Finance", appName)
        assertTrue(dbId.isNotBlank())
    }

    @Test
    fun `auth screen renders welcome title and google sign-in buttons`() {
        composeRule.setContent {
            StudentFinanceTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Student Finance & Time Manager").assertIsDisplayed()
        composeRule.onNodeWithTag("get_started_google_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_google_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dashboard screen displays live metrics and empty states cleanly`() {
        val profile = UserProfile(
            userId = "u1",
            fullName = "Hana Tesfaye",
            email = "hana@aau.edu.et"
        )
        val metrics = FinanceDashboardMetrics(
            totalIncome = 5000.0,
            totalExpense = 1500.0,
            availableBalance = 3500.0,
            monthlyIncome = 5000.0,
            monthlyExpense = 1500.0,
            remainingMonthlyBudget = 1200.0,
            hasActiveBudgets = true
        )
        composeRule.setContent {
            StudentFinanceTheme {
                DashboardScreen(
                    profileState = UiState.Success(profile),
                    transactionsState = UiState.Success(emptyList<TransactionRecord>()),
                    schedulesState = UiState.Success(emptyList<ScheduleRecord>()),
                    financeMetrics = metrics,
                    todayScheduleMetrics = TodayScheduleMetrics(),
                    onAddIncome = {},
                    onAddExpense = {},
                    onCreateBudget = {},
                    onAddSchedule = {},
                    onToggleScheduleComplete = {},
                    onNavigateToFinance = {},
                    onNavigateToSchedule = {},
                    onNavigateToProfile = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("3,500 ETB").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_add_income").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("quick_add_expense").performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("No transactions yet"))
        composeRule.onNodeWithText("No transactions yet").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Nothing scheduled for today"))
        composeRule.onNodeWithText("Nothing scheduled for today").assertIsDisplayed()
    }
}
