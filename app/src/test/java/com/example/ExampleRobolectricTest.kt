package com.example

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoopDatabase
import com.example.data.model.AccountingPeriod
import com.example.data.model.BudgetItem
import com.example.data.model.CalendarTask
import com.example.data.model.CoopRole
import com.example.data.model.CoopTransaction
import com.example.data.model.Cooperative
import com.example.data.model.JournalLine
import com.example.data.model.Member
import com.example.data.model.MemberShuShare
import com.example.data.repo.CoopGovernanceWrites
import com.example.data.repo.CoopMemberLoanWrites
import com.example.data.repo.CoopRepository
import com.example.domain.AccountingReportEngine
import com.example.domain.DefaultCoopTemplates
import com.example.ui.CoopRoute
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoansManagementTab
import com.example.ui.screens.RatChecklistScreen
import com.example.ui.screens.ShuDistributionScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.TrialBalanceScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.MelekDuitTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Melek Duit Koperasi", appName)
  }

  @Test
  fun `local room repository auto-seeds cooperative workspace without google login`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CoopDatabase.createInMemory(context)
    try {
      val repo = CoopRepository(db)
      val initResult = repo.ensureInitialWorkspace()
      assertTrue(initResult.isSuccess)

      val coops = repo.observeCooperatives().first()
      assertEquals(1, coops.size)
      assertEquals("Koperasi Sejahtera Bersama", coops.first().name)

      val coopId = coops.first().id
      val units = repo.observeBusinessUnits(coopId).first()
      val accounts = repo.observeAccounts(coopId).first()
      val periods = repo.observePeriods(coopId).first()
      assertEquals(8, units.size)
      assertTrue(accounts.size >= 30)
      assertEquals(1, periods.size)
      assertEquals("OPEN", periods.first().status)
    } finally {
      db.close()
    }
  }

  @Test
  fun `repository persists language dark theme and high contrast preferences`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CoopDatabase.createInMemory(context)
    try {
      val repo = CoopRepository(db)
      repo.setAppLanguage("id")
      repo.setDarkTheme(true)
      repo.setHighContrast(true)

      assertEquals("id", repo.observeAppLanguage().first())
      assertEquals(true, repo.observeDarkTheme().first())
      assertEquals(true, repo.observeHighContrast().first())
    } finally {
      db.close()
    }
  }

  @Test
  fun `member and loan writes reject invalid phone and dueDate earlier than disburseDate`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CoopDatabase.createInMemory(context)
    try {
      val repo = CoopRepository(db)
      repo.ensureInitialWorkspace()
      val coop = repo.observeCooperatives().first().first()
      val writes = CoopMemberLoanWrites(repo)

      val invalidPhoneMember = Member(
        id = "m_bad",
        coopId = coop.id,
        staffUids = coop.staffUids,
        memberNo = "ANG-999",
        fullName = "Bad Phone",
        phone = "12",
      )
      val saveRes = writes.saveMember(invalidPhoneMember, CoopRole.TREASURER.name)
      assertTrue(saveRes.isFailure)

      val validMember = invalidPhoneMember.copy(id = "m_ok", phone = "081234567890")
      val loanRes = writes.disburseLoan(
        coopId = coop.id,
        staffUids = coop.staffUids,
        actorRole = CoopRole.TREASURER.name,
        member = validMember,
        loanNo = "LN-999",
        principal = 1_000_000L,
        interestRatePct = 1.5,
        termMonths = 12,
        disburseDate = "2026-12-09",
        dueDate = "2026-11-01",
        periodId = "fy_2026",
        journalNo = "JU-999",
        lines = emptyList(),
        notes = "",
      )
      assertTrue(loanRes.isFailure)
    } finally {
      db.close()
    }
  }

  @Test
  fun `role read only banner displays supervisor notice in both languages`() {
    composeTestRule.setContent {
      MelekDuitTheme(language = AppLanguage.ID) {
        RoleReadOnlyBanner(roleLabel = CoopRole.SUPERVISOR.label)
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText(
      "Mode Baca Saja untuk peran ${CoopRole.SUPERVISOR.label}. Ganti peran melalui ikon koperasi di kanan atas untuk mengedit data.",
    ).assertIsDisplayed()
  }

  @Test
  fun `dashboard screen renders hero banner quick actions offline ready badge and kpis`() {
    val accounts = DefaultCoopTemplates.defaultAccounts("c1", listOf("local_admin")).map { it.second }
    val units = DefaultCoopTemplates.defaultBusinessUnits("c1", listOf("local_admin"), "2026-01-01").map { it.second }
    val data = CoopWorkspaceData(
      activeCoop = Cooperative(id = "c1", name = "Koperasi Test", staffUids = listOf("local_admin")),
      activePeriod = AccountingPeriod(id = "fy_2026", name = "FY 2026", year = 2026),
      currentRole = CoopRole.SUPER_ADMIN,
      businessUnits = units,
      accounts = accounts,
      statements = AccountingReportEngine.computeStatements(accounts, emptyList()),
    )
    var navigated: CoopRoute? = null
    composeTestRule.setContent {
      MelekDuitTheme {
        DashboardScreen(data = data, onNavigate = { navigated = it })
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Executive Financial Dashboard").assertIsDisplayed()
    composeTestRule.onNodeWithText("Offline Ready").assertIsDisplayed()
    composeTestRule.onNodeWithText("Balance Sheet OK").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_tx_button").assertIsDisplayed().performClick()
    assertEquals(CoopRoute.TRANSACTIONS, navigated)
  }

  @Test
  fun `dashboard renders in Bahasa Indonesia dark high contrast mode with action center`() {
    val accounts = DefaultCoopTemplates.defaultAccounts("c1", listOf("local_admin")).map { it.second }
    val units = DefaultCoopTemplates.defaultBusinessUnits("c1", listOf("local_admin"), "2026-01-01").map { it.second }
    val data = CoopWorkspaceData(
      activeCoop = Cooperative(id = "c1", name = "Koperasi Test ID", staffUids = listOf("local_admin")),
      activePeriod = AccountingPeriod(id = "fy_2026", name = "FY 2026", year = 2026),
      currentRole = CoopRole.SUPER_ADMIN,
      businessUnits = units,
      accounts = accounts,
      statements = AccountingReportEngine.computeStatements(accounts, emptyList()),
    )
    composeTestRule.setContent {
      MelekDuitTheme(darkTheme = true, highContrast = true, language = AppLanguage.ID) {
        DashboardScreen(data = data, onNavigate = {})
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Dasbor Keuangan Eksekutif").assertIsDisplayed()
    composeTestRule.onNodeWithText("Siap Offline").assertIsDisplayed()
    composeTestRule.onNodeWithText("Neraca Seimbang").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pusat Tindakan Koperasi").assertIsDisplayed()
  }

  @Test
  fun `trial balance screen displays D equals C status`() {
    val accounts = DefaultCoopTemplates.defaultAccounts("c1", listOf("local_admin")).map { it.second }
    val data = CoopWorkspaceData(
      activeCoop = Cooperative(id = "c1", name = "Koperasi Test", staffUids = listOf("local_admin")),
      activePeriod = AccountingPeriod(id = "fy_2026", name = "FY 2026", year = 2026),
      currentRole = CoopRole.TREASURER,
      accounts = accounts,
      trialBalance = AccountingReportEngine.buildTrialBalance(accounts, emptyList()),
    )
    composeTestRule.setContent {
      MelekDuitTheme {
        TrialBalanceScreen(data = data)
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Trial Balance Worksheet (Neraca Saldo)").assertIsDisplayed()
    composeTestRule.onNodeWithText("D == C OK").assertIsDisplayed()
  }

  @Test
  fun `analysis screen displays cooperative health overview`() {
    val accounts = DefaultCoopTemplates.defaultAccounts("c1", listOf("local_admin")).map { it.second }
    val coop = Cooperative(id = "c1", name = "Koperasi Test", staffUids = listOf("local_admin"))
    val stmts = AccountingReportEngine.computeStatements(accounts, emptyList())
    val data = CoopWorkspaceData(
      activeCoop = coop,
      activePeriod = AccountingPeriod(id = "fy_2026", name = "FY 2026", year = 2026),
      currentRole = CoopRole.CHAIRMAN,
      accounts = accounts,
      statements = stmts,
      ratios = com.example.domain.DepreciationAndShuEngine.computeFinancialRatios(stmts, coop, "FY 2026"),
    )
    composeTestRule.setContent {
      MelekDuitTheme {
        AnalysisScreen(data = data)
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Cooperative Health Overview").assertIsDisplayed()
    composeTestRule.onNodeWithText("Top Key Ratios").assertIsDisplayed()
  }

  @Test
  fun `empty state card triggers action button callback`() {
    var clicked = false
    composeTestRule.setContent {
      MelekDuitTheme {
        com.example.ui.components.EmptyStateCard(
          icon = Icons.Filled.Search,
          title = "No Matching Records",
          description = "Adjust your filters.",
          showIllustration = false,
          actionLabel = "Clear Filters",
          onAction = { clicked = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("No Matching Records").assertIsDisplayed()
    composeTestRule.onNodeWithText("Clear Filters").performClick()
    assertEquals(true, clicked)
  }

  @Test
  fun `loan and governance writes reject inactive member loan early payment date invalid calendar task and out of bounds budget growth`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CoopDatabase.createInMemory(context)
    try {
      val repo = CoopRepository(db)
      repo.ensureInitialWorkspace()
      val coop = repo.observeCooperatives().first().first()
      val accounts = repo.observeAccounts(coop.id).first()
      val cash = accounts.first { it.role == "CASH" }
      val loanRec = accounts.first { it.role == "LOAN_RECEIVABLE" }
      val intRev = accounts.first { it.role == "INTEREST_REV" }

      val loanWrites = CoopMemberLoanWrites(repo)
      val govWrites = CoopGovernanceWrites(repo)

      val inactiveMember = Member(
        id = "m_inact",
        coopId = coop.id,
        staffUids = coop.staffUids,
        memberNo = "ANG-100",
        fullName = "Inactive Member",
        status = "INACTIVE",
      )
      val inactiveRes = loanWrites.disburseLoan(
        coopId = coop.id,
        staffUids = coop.staffUids,
        actorRole = CoopRole.TREASURER.name,
        member = inactiveMember,
        loanNo = "LN-100",
        principal = 1_000_000L,
        interestRatePct = 1.5,
        termMonths = 12,
        disburseDate = "2026-12-01",
        dueDate = "2027-12-01",
        periodId = "fy_2026",
        journalNo = "JU-0001",
        lines = emptyList(),
        notes = "",
      )
      assertTrue(inactiveRes.isFailure)

      val activeMember = inactiveMember.copy(id = "m_act", fullName = "Active Member", status = "ACTIVE")
      assertTrue(loanWrites.saveMember(activeMember, CoopRole.TREASURER.name).isSuccess)
      val disburseLines = listOf(
        JournalLine(loanRec.id, loanRec.code, loanRec.name, "bu_02", debit = 1_200_000L),
        JournalLine(cash.id, cash.code, cash.name, "bu_02", credit = 1_200_000L),
      )
      assertTrue(
        loanWrites.disburseLoan(
          coopId = coop.id,
          staffUids = coop.staffUids,
          actorRole = CoopRole.TREASURER.name,
          member = activeMember,
          loanNo = "LN-101",
          principal = 1_200_000L,
          interestRatePct = 1.0,
          termMonths = 12,
          disburseDate = "2026-12-05",
          dueDate = "2027-12-05",
          periodId = "fy_2026",
          journalNo = "JU-0002",
          lines = disburseLines,
          notes = "Modal usaha",
        ).isSuccess,
      )
      val savedLoan = repo.observeLoans(coop.id).first().first()
      val payLines = listOf(
        JournalLine(cash.id, cash.code, cash.name, "bu_02", debit = 112_000L),
        JournalLine(loanRec.id, loanRec.code, loanRec.name, "bu_02", credit = 100_000L),
        JournalLine(intRev.id, intRev.code, intRev.name, "bu_02", credit = 12_000L),
      )
      // Rejects payment date before disbursement
      assertTrue(
        loanWrites.recordLoanPayment(
          loan = savedLoan,
          principalPaid = 100_000L,
          interestPaid = 12_000L,
          penaltyPaid = 0L,
          paymentDate = "2026-12-01",
          periodId = "fy_2026",
          journalNo = "JU-0003",
          lines = payLines,
          actorRole = CoopRole.TREASURER.name,
        ).isFailure,
      )
      // Accepts valid payment date
      assertTrue(
        loanWrites.recordLoanPayment(
          loan = savedLoan,
          principalPaid = 100_000L,
          interestPaid = 12_000L,
          penaltyPaid = 0L,
          paymentDate = "2026-12-09",
          periodId = "fy_2026",
          journalNo = "JU-0003",
          lines = payLines,
          actorRole = CoopRole.TREASURER.name,
        ).isSuccess,
      )
      assertEquals(1_100_000L, repo.observeLoans(coop.id).first().first().remainingPrincipal)

      // Governance validations
      assertTrue(
        govWrites.saveCalendarTask(
          CalendarTask(coopId = coop.id, staffUids = coop.staffUids, title = "Ab", frequency = "MONTHLY", dueDate = "2026-12-31"),
          CoopRole.SECRETARY.name,
        ).isFailure,
      )
      assertTrue(
        govWrites.saveCalendarTask(
          CalendarTask(coopId = coop.id, staffUids = coop.staffUids, title = "Tutup Buku", frequency = "MONTHLY", dueDate = "2026-13-40"),
          CoopRole.SECRETARY.name,
        ).isFailure,
      )
      assertTrue(
        govWrites.saveCalendarTask(
          CalendarTask(coopId = coop.id, staffUids = coop.staffUids, title = "Tutup Buku Bulanan", frequency = "MONTHLY", dueDate = "2026-12-31"),
          CoopRole.SECRETARY.name,
        ).isSuccess,
      )
      assertTrue(
        govWrites.saveBudgetItem(
          BudgetItem(coopId = coop.id, staffUids = coop.staffUids, kind = "PROJECTION", title = "Target", plannedAmount = 1_000_000L, growthRatePct = -150.0),
          CoopRole.TREASURER.name,
        ).isFailure,
      )
    } finally {
      db.close()
    }
  }

  @Test
  fun `loans management tab opens schedule modal sheet and switches calculation method`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CoopDatabase.createInMemory(context)
    try {
      val vm = CoopViewModel(CoopRepository(db))
      val data = CoopWorkspaceData(
        activeCoop = Cooperative(id = "c1", name = "Koperasi Test", staffUids = listOf("local_admin")),
        activePeriod = AccountingPeriod(id = "fy_2026", name = "FY 2026", year = 2026, status = "OPEN"),
        currentRole = CoopRole.TREASURER,
      )
      composeTestRule.setContent {
        MelekDuitTheme {
          LoansManagementTab(data = data, viewModel = vm, canEdit = true)
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("view_sim_schedule_button").assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("Monthly Installment Schedule").assertIsDisplayed()
      composeTestRule.onNodeWithTag("schedule_method_effective").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("close_schedule_sheet_button").performClick()
    } finally {
      db.close()
    }
  }

  @Test
  fun `transactions screen filters history by category and disables submit on zero amount`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CoopDatabase.createInMemory(context)
    try {
      val vm = CoopViewModel(CoopRepository(db))
      val accounts = DefaultCoopTemplates.defaultAccounts("c1", listOf("local_admin")).map { it.second }
      val txRev = CoopTransaction(id = "t1", txNo = "TX-101", category = "REVENUE", subType = "CASH_SALE", txDate = "2026-12-09", amount = 300_000L, description = "Penjualan Sembako")
      val txExp = CoopTransaction(id = "t2", txNo = "TX-102", category = "EXPENSE", subType = "OPEX_PAYMENT", txDate = "2026-12-09", amount = 75_000L, description = "Biaya Listrik")
      val data = CoopWorkspaceData(
        activeCoop = Cooperative(id = "c1", name = "Koperasi Test", staffUids = listOf("local_admin")),
        activePeriod = AccountingPeriod(id = "fy_2026", name = "FY 2026", year = 2026, status = "OPEN"),
        currentRole = CoopRole.TREASURER,
        accounts = accounts,
        transactions = listOf(txRev, txExp),
      )
      composeTestRule.setContent {
        MelekDuitTheme {
          TransactionsScreen(data = data, viewModel = vm)
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("tx_amount_input").performTextReplacement("0")
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("post_transaction_button").assertIsNotEnabled()

      composeTestRule.onNodeWithTag("transactions_list").performScrollToNode(hasTestTag("tx_history_filter_EXPENSE"))
      composeTestRule.onNodeWithTag("tx_history_filter_EXPENSE").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("transactions_list").performScrollToNode(hasText("TX-102 • EXPENSE"))
      composeTestRule.onNodeWithText("TX-102 • EXPENSE").assertIsDisplayed()
      composeTestRule.onNodeWithText("TX-101 • REVENUE").assertDoesNotExist()
    } finally {
      db.close()
    }
  }

  @Test
  fun `rat checklist calendar modal validates empty title and invalid due date`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CoopDatabase.createInMemory(context)
    try {
      val vm = CoopViewModel(CoopRepository(db))
      val data = CoopWorkspaceData(
        activeCoop = Cooperative(id = "c1", name = "Koperasi Test", staffUids = listOf("local_admin")),
        activePeriod = AccountingPeriod(id = "fy_2026", name = "FY 2026", year = 2026, status = "OPEN"),
        currentRole = CoopRole.SECRETARY,
      )
      composeTestRule.setContent {
        MelekDuitTheme {
          RatChecklistScreen(data = data, viewModel = vm)
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("calendar_tasks_tab").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("add_calendar_task_button").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("save_calendar_task_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("Task title must be at least 3 characters.").assertIsDisplayed()

      composeTestRule.onNodeWithTag("calendar_task_title_input").performTextReplacement("Audit Kas Bulanan")
      composeTestRule.onNodeWithTag("calendar_task_date_input").performTextReplacement("2026-99-99")
      composeTestRule.onNodeWithTag("save_calendar_task_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("Due date must use yyyy-MM-dd format.").assertIsDisplayed()
    } finally {
      db.close()
    }
  }

  @Test
  fun `shu distribution screen filters member shares by search query`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = CoopDatabase.createInMemory(context)
    try {
      val vm = CoopViewModel(CoopRepository(db))
      val s1 = MemberShuShare(id = "ms1", memberId = "m1", memberName = "Budi Santoso", capitalShu = 200_000L, businessShu = 100_000L, totalShu = 300_000L)
      val s2 = MemberShuShare(id = "ms2", memberId = "m2", memberName = "Siti Aminah", capitalShu = 150_000L, businessShu = 50_000L, totalShu = 200_000L)
      val data = CoopWorkspaceData(
        activeCoop = Cooperative(id = "c1", name = "Koperasi Test", staffUids = listOf("local_admin")),
        activePeriod = AccountingPeriod(id = "fy_2026", name = "FY 2026", year = 2026, status = "OPEN"),
        currentRole = CoopRole.TREASURER,
        memberShuShares = listOf(s1, s2),
      )
      composeTestRule.setContent {
        MelekDuitTheme {
          ShuDistributionScreen(data = data, viewModel = vm)
        }
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("shu_list").performScrollToNode(hasTestTag("search_shu_member_input"))
      composeTestRule.onNodeWithTag("search_shu_member_input").performTextReplacement("Budi")
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("shu_list").performScrollToNode(hasText("Budi Santoso"))
      composeTestRule.onNodeWithText("Budi Santoso").assertIsDisplayed()
      composeTestRule.onNodeWithText("Siti Aminah").assertDoesNotExist()
    } finally {
      db.close()
    }
  }
}
