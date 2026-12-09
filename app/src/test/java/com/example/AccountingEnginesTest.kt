package com.example

import com.example.data.model.Cooperative
import com.example.data.model.FixedAsset
import com.example.data.model.JournalEntry
import com.example.data.model.JournalLine
import com.example.data.model.Member
import com.example.data.model.MemberShuShare
import com.example.domain.AccountingReportEngine
import com.example.domain.AutoJournalEngine
import com.example.domain.DefaultCoopTemplates
import com.example.domain.DepreciationAndShuEngine
import com.example.domain.LoanAndReceiptEngine
import com.example.domain.LoanCalculationMethod
import com.example.domain.MigrationAndExportEngine
import com.example.domain.TxSubType
import com.example.ui.theme.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingEnginesTest {

  private val coopId = "coop_1"
  private val uids = listOf("u1")
  private val accounts = DefaultCoopTemplates.defaultAccounts(coopId, uids).map { it.second }

  @Test
  fun `auto journal builds balanced entry and blocks negative cash outflow`() {
    val sale = AutoJournalEngine.buildForSubType(
      subType = TxSubType.CASH_SALE,
      amount = 500_000L,
      unitId = "bu_01",
      memo = "Grocery sale",
      accounts = accounts,
      currentCashBalance = 0L,
      currentInventoryBalance = 0L,
    )
    assertTrue(sale.isValid)
    assertEquals(500_000L, sale.totalDebit)
    assertEquals(500_000L, sale.totalCredit)

    val overdraw = AutoJournalEngine.buildForSubType(
      subType = TxSubType.OPEX_PAYMENT,
      amount = 600_000L,
      unitId = "bu_07",
      memo = "Overdraw expense",
      accounts = accounts,
      currentCashBalance = 500_000L,
      currentInventoryBalance = 0L,
    )
    assertFalse(overdraw.isValid)
    assertTrue(overdraw.errorMessage!!.contains("Insufficient Cash"))
  }

  @Test
  fun `balance sheet satisfies A equals L plus E with contra accounts and interunit elimination`() {
    val cash = accounts.first { it.role == "CASH" }
    val principal = accounts.first { it.role == "SAVINGS_PRINCIPAL" }
    val sales = accounts.first { it.role == "SALES" }
    val depExp = accounts.first { it.role == "DEP_EXPENSE" }
    val accumDep = accounts.first { it.role == "ACCUM_DEP" }
    val interunit = accounts.first { it.role == "INTERUNIT" }

    val journals = listOf(
      JournalEntry(
        id = "j1",
        journalNo = "SA-0001",
        journalType = "SA",
        entryDate = "2026-01-01",
        periodId = "fy_2026",
        totalDebit = 10_000_000L,
        totalCredit = 10_000_000L,
        lines = listOf(
          JournalLine(cash.id, cash.code, cash.name, "bu_01", debit = 10_000_000L),
          JournalLine(principal.id, principal.code, principal.name, "bu_02", credit = 10_000_000L),
        ),
      ),
      JournalEntry(
        id = "j2",
        journalNo = "JU-0001",
        journalType = "JU",
        entryDate = "2026-01-10",
        periodId = "fy_2026",
        totalDebit = 2_000_000L,
        totalCredit = 2_000_000L,
        lines = listOf(
          JournalLine(cash.id, cash.code, cash.name, "bu_01", debit = 2_000_000L),
          JournalLine(sales.id, sales.code, sales.name, "bu_01", credit = 2_000_000L),
        ),
      ),
      JournalEntry(
        id = "j3",
        journalNo = "AJ-0001",
        journalType = "AJ",
        entryDate = "2026-01-31",
        periodId = "fy_2026",
        totalDebit = 500_000L,
        totalCredit = 500_000L,
        lines = listOf(
          JournalLine(depExp.id, depExp.code, depExp.name, "bu_01", debit = 500_000L),
          JournalLine(accumDep.id, accumDep.code, accumDep.name, "bu_01", credit = 500_000L),
        ),
      ),
      JournalEntry(
        id = "j4",
        journalNo = "JU-0002",
        journalType = "JU",
        entryDate = "2026-01-15",
        periodId = "fy_2026",
        totalDebit = 300_000L,
        totalCredit = 300_000L,
        lines = listOf(
          JournalLine(interunit.id, interunit.code, interunit.name, "bu_01", debit = 300_000L),
          JournalLine(interunit.id, interunit.code, interunit.name, "bu_02", credit = 300_000L),
        ),
      ),
    )

    val tbConsolidated = AccountingReportEngine.buildTrialBalance(accounts, journals, "fy_2026", null)
    assertTrue(tbConsolidated.none { it.account.role == "INTERUNIT" })

    val stmt = AccountingReportEngine.computeStatements(accounts, journals, "fy_2026", null)
    assertTrue(stmt.isBalanced)
    assertEquals(12_000_000L, stmt.cashBalance)
    assertEquals(1_500_000L, stmt.netShu)
    assertEquals(11_500_000L, stmt.totalAssets)
    assertEquals(11_500_000L, stmt.totalLiabilities + stmt.totalEquity)
  }

  @Test
  fun `depreciation skips land and shu requires 100 percent`() {
    val land = FixedAsset(id = "fa1", category = "LAND", acquisitionCost = 100_000_000L, usefulLifeMonths = 0)
    assertEquals(0L, DepreciationAndShuEngine.computeMonthlyDepreciation(land))

    val truck = FixedAsset(id = "fa2", category = "VEHICLE", acquisitionCost = 120_000_000L, residualValue = 0L, usefulLifeMonths = 60)
    assertEquals(2_000_000L, DepreciationAndShuEngine.computeMonthlyDepreciation(truck))

    val defaultShu = DefaultCoopTemplates.defaultShuAllocations()
    val (valid, totalBps) = DepreciationAndShuEngine.validateShuAllocations(defaultShu)
    assertTrue(valid)
    assertEquals(10_000, totalBps)

    val invalidShu = defaultShu.mapIndexed { idx, item -> if (idx == 0) item.copy(percentBps = 2000) else item }
    assertFalse(DepreciationAndShuEngine.validateShuAllocations(invalidShu).first)
  }

  @Test
  fun `migration rejects xlsm and ods and parses valid csv`() {
    assertNotNull(MigrationAndExportEngine.validateImportFilename("legacy.xlsm"))
    assertNotNull(MigrationAndExportEngine.validateImportFilename("sheet.ods"))
    assertEquals(null, MigrationAndExportEngine.validateImportFilename("members.csv"))

    val csv = """
      MemberNo,FullName,JoinDate,Principal,Mandatory
      ANG-001,Budi Santoso,2026-01-05,100000,50000
      ANG-002,Siti Aminah,2026-01-06,100000,50000
    """.trimIndent()
    val res = MigrationAndExportEngine.parseCsvImportPreview("members.csv", csv, coopId, uids, emptyList<Member>())
    assertTrue(res.valid)
    assertEquals(2, res.parsedMembers.size)

    val xml = MigrationAndExportEngine.build11SheetSpreadsheetXml(null, accounts, emptyList(), res.parsedMembers, emptyList(), emptyList(), emptyList(), emptyList())
    assertTrue(xml.contains("Worksheet ss:Name=\"Profile\""))
    assertTrue(xml.contains("Worksheet ss:Name=\"SHU Allocations\""))
  }

  @Test
  fun `loan simulator computes flat and effective schedules and formats schedule and shu slip`() {
    val flat = LoanAndReceiptEngine.simulateLoan(
      principal = 6_000_000L,
      monthlyRatePct = 1.5,
      termMonths = 12,
      method = LoanCalculationMethod.FLAT,
    )
    assertEquals(12, flat.schedule.size)
    assertEquals(6_000_000L, flat.schedule.sumOf { it.principalPart })
    assertEquals(1_080_000L, flat.totalInterest)
    assertEquals(0L, flat.schedule.last().remainingPrincipal)

    val effective = LoanAndReceiptEngine.simulateLoan(
      principal = 6_000_000L,
      monthlyRatePct = 1.5,
      termMonths = 12,
      method = LoanCalculationMethod.EFFECTIVE,
    )
    assertEquals(12, effective.schedule.size)
    assertEquals(6_000_000L, effective.schedule.sumOf { it.principalPart })
    assertEquals(0L, effective.schedule.last().remainingPrincipal)
    assertTrue(effective.schedule.first().interestPart > effective.schedule.last().interestPart)
    assertTrue(effective.totalInterest < flat.totalInterest)

    val coop = Cooperative(id = coopId, name = "Koperasi Sejahtera")
    val scheduleTextId = LoanAndReceiptEngine.formatLoanSchedule(coop, "LN-0001", "Budi", effective, AppLanguage.ID)
    assertTrue(scheduleTextId.contains("JADWAL ANGSURAN PINJAMAN"))
    assertTrue(scheduleTextId.contains("LN-0001"))
    assertTrue(scheduleTextId.contains("Bln 12:"))

    val share = MemberShuShare(
      id = "ms1",
      memberId = "m1",
      memberName = "Siti Aminah",
      capitalShu = 400_000L,
      businessShu = 250_000L,
      totalShu = 650_000L,
      paidAmount = 300_000L,
      status = "PARTIAL",
    )
    val slipEn = LoanAndReceiptEngine.formatShuReceipt(coop, share, 2026, AppLanguage.EN)
    assertTrue(slipEn.contains("MEMBER SHU DISTRIBUTION SLIP"))
    assertTrue(slipEn.contains("Siti Aminah"))
    assertTrue(slipEn.contains("PARTIAL"))
  }

  @Test
  fun `member business volume linked from transactions allocates SHU business share`() {
    val allocs = DepreciationAndShuEngine.computeAllocatedAmounts(
      netShu = 10_000_000L,
      allocations = DefaultCoopTemplates.defaultShuAllocations(),
    )
    val m1 = Member(id = "m1", memberNo = "ANG-001", fullName = "Budi", principalBalance = 500_000L, mandatoryBalance = 500_000L)
    val m2 = Member(id = "m2", memberNo = "ANG-002", fullName = "Siti", principalBalance = 500_000L, mandatoryBalance = 500_000L)
    val shares = DepreciationAndShuEngine.computeMemberShuShares(
      coopId = coopId,
      staffUids = uids,
      shuId = "shu_2026",
      allocations = allocs,
      members = listOf(m1, m2),
      memberBusinessVolume = mapOf("m1" to 3_000_000L, "m2" to 1_000_000L),
    )
    val bShare = shares.first { it.memberId == "m1" }
    val sShare = shares.first { it.memberId == "m2" }
    assertEquals(bShare.capitalShu, sShare.capitalShu)
    assertTrue(bShare.businessShu > sShare.businessShu)
    assertTrue(bShare.totalShu > sShare.totalShu)
  }
}
