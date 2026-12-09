package com.example.domain

import com.example.data.model.Account
import com.example.data.model.JournalEntry
import kotlin.math.abs

data class LedgerRow(
  val entryDate: String,
  val journalNo: String,
  val journalType: String,
  val description: String,
  val unitId: String,
  val debit: Long,
  val credit: Long,
  val runningBalance: Long,
)

data class TrialBalanceRow(
  val account: Account,
  val unadjustedDebit: Long,
  val unadjustedCredit: Long,
  val adjustmentDebit: Long,
  val adjustmentCredit: Long,
  val adjustedDebit: Long,
  val adjustedCredit: Long,
  val netBalance: Long,
)

data class FinancialStatements(
  val salesRevenue: Long,
  val serviceRevenue: Long,
  val interestRevenue: Long,
  val otherRevenue: Long,
  val salesReturns: Long,
  val totalRevenue: Long,
  val cogs: Long,
  val grossProfit: Long,
  val operatingExpenses: Long,
  val cooperativeExpenses: Long,
  val taxExpenses: Long,
  val shuBeforeTax: Long,
  val netShu: Long,

  val cashBalance: Long,
  val bankBalance: Long,
  val receivablesNet: Long,
  val inventoryBalance: Long,
  val otherCurrentAssets: Long,
  val totalCurrentAssets: Long,
  val fixedAssetsGross: Long,
  val accumulatedDep: Long,
  val fixedAssetsNet: Long,
  val totalAssets: Long,

  val shortTermLiabilities: Long,
  val voluntarySavingsLiab: Long,
  val shuPayableLiab: Long,
  val longTermLiabilities: Long,
  val totalLiabilities: Long,

  val principalSavingsEq: Long,
  val mandatorySavingsEq: Long,
  val reservesEq: Long,
  val otherCapitalEq: Long,
  val retainedShuEq: Long,
  val totalEquity: Long,
  val isBalanced: Boolean,

  val operatingCashFlow: Long,
  val investingCashFlow: Long,
  val financingCashFlow: Long,
  val netCashFlow: Long,
)

object AccountingReportEngine {

  fun filterJournals(
    journals: List<JournalEntry>,
    periodId: String? = null,
    unitId: String? = null,
    includeReversed: Boolean = false,
  ): List<JournalEntry> =
    journals.filter { j ->
      (includeReversed || j.status == "POSTED") &&
        (periodId.isNullOrBlank() || j.periodId == periodId) &&
        (unitId.isNullOrBlank() || j.unitId == unitId || j.lines.any { it.unitId == unitId })
    }.sortedBy { it.entryDate }

  fun computeAccountBalance(account: Account, debitSum: Long, creditSum: Long): Long {
    return if (account.normalBalance == "DEBIT") {
      debitSum - creditSum
    } else {
      creditSum - debitSum
    }
  }

  fun buildAccountLedger(
    account: Account,
    journals: List<JournalEntry>,
    unitId: String? = null,
  ): List<LedgerRow> {
    var running = 0L
    val rows = mutableListOf<LedgerRow>()
    for (j in journals.filter { it.status == "POSTED" }.sortedBy { it.entryDate }) {
      for (line in j.lines) {
        if (line.accountId == account.id && (unitId.isNullOrBlank() || line.unitId == unitId)) {
          val delta = if (account.normalBalance == "DEBIT") line.debit - line.credit else line.credit - line.debit
          running += delta
          rows += LedgerRow(
            entryDate = j.entryDate,
            journalNo = j.journalNo,
            journalType = j.journalType,
            description = line.memo.ifBlank { j.description },
            unitId = line.unitId,
            debit = line.debit,
            credit = line.credit,
            runningBalance = running,
          )
        }
      }
    }
    return rows
  }

  fun buildTrialBalance(
    accounts: List<Account>,
    journals: List<JournalEntry>,
    periodId: String? = null,
    unitId: String? = null,
  ): List<TrialBalanceRow> {
    val activeJournals = filterJournals(journals, periodId = periodId, unitId = null)
    val eliminateInterUnit = unitId.isNullOrBlank()

    return accounts.sortedBy { it.code }.mapNotNull { acc ->
      if (eliminateInterUnit && acc.role == "INTERUNIT") return@mapNotNull null

      var unadjD = 0L
      var unadjC = 0L
      var adjD = 0L
      var adjC = 0L

      for (j in activeJournals) {
        for (line in j.lines) {
          if (line.accountId == acc.id && (unitId.isNullOrBlank() || line.unitId == unitId)) {
            if (j.journalType == "AJ") {
              adjD += line.debit
              adjC += line.credit
            } else {
              unadjD += line.debit
              unadjC += line.credit
            }
          }
        }
      }

      val totalD = unadjD + adjD
      val totalC = unadjC + adjC
      if (totalD == 0L && totalC == 0L && !acc.usedInJournal) return@mapNotNull null

      val net = computeAccountBalance(acc, totalD, totalC)
      val (adjBalD, adjBalC) = if (acc.normalBalance == "DEBIT") {
        if (net >= 0) net to 0L else 0L to abs(net)
      } else {
        if (net >= 0) 0L to net else abs(net) to 0L
      }

      val unadjNet = computeAccountBalance(acc, unadjD, unadjC)
      val (uBalD, uBalC) = if (acc.normalBalance == "DEBIT") {
        if (unadjNet >= 0) unadjNet to 0L else 0L to abs(unadjNet)
      } else {
        if (unadjNet >= 0) 0L to unadjNet else abs(unadjNet) to 0L
      }

      val adjOnlyNet = computeAccountBalance(acc, adjD, adjC)
      val (aBalD, aBalC) = if (acc.normalBalance == "DEBIT") {
        if (adjOnlyNet >= 0) adjOnlyNet to 0L else 0L to abs(adjOnlyNet)
      } else {
        if (adjOnlyNet >= 0) 0L to adjOnlyNet else abs(adjOnlyNet) to 0L
      }

      TrialBalanceRow(
        account = acc,
        unadjustedDebit = uBalD,
        unadjustedCredit = uBalC,
        adjustmentDebit = aBalD,
        adjustmentCredit = aBalC,
        adjustedDebit = adjBalD,
        adjustedCredit = adjBalC,
        netBalance = net,
      )
    }
  }

  fun computeStatements(
    accounts: List<Account>,
    journals: List<JournalEntry>,
    periodId: String? = null,
    unitId: String? = null,
  ): FinancialStatements {
    val tb = buildTrialBalance(accounts, journals, periodId = periodId, unitId = unitId)
    fun sumByRole(vararg roles: String): Long =
      tb.filter { it.account.role in roles }.sumOf { it.netBalance }

    fun sumByCategory(cat: String): Long =
      tb.filter { it.account.category == cat }.sumOf { row ->
        if (row.account.contraAccount) -row.netBalance else row.netBalance
      }

    // Operating Results
    val salesRev = sumByRole("SALES")
    val serviceRev = sumByRole("SERVICE_REV")
    val interestRev = sumByRole("INTEREST_REV")
    val otherRev = sumByRole("OTHER_REV")
    val salesReturns = sumByRole("SALES_RETURN")
    val totalRev = salesRev + serviceRev + interestRev + otherRev - salesReturns

    val cogs = sumByRole("COGS")
    val grossProfit = totalRev - cogs
    val opex = sumByRole("OPEX", "OPEX_SALARY", "DEP_EXPENSE", "LOSS_EXPENSE")
    val coopExp = sumByRole("COOP_EXPENSE")
    val taxExp = sumByRole("TAX_EXPENSE")
    val shuBeforeTax = grossProfit - opex - coopExp
    val netShu = shuBeforeTax - taxExp

    // Balance Sheet Assets
    val cashBal = sumByRole("CASH")
    val bankBal = sumByRole("BANK")
    val receivablesNet = sumByRole("RECEIVABLE", "LOAN_RECEIVABLE") - sumByRole("ALLOWANCE_DOUBTFUL")
    val inventoryBal = sumByRole("INVENTORY")
    val otherCurrentAssets = sumByRole("PREPAID", "ACCRUED_REV")
    val totalCurrentAssets = cashBal + bankBal + receivablesNet + inventoryBal + otherCurrentAssets

    val fixedGross = sumByRole("FIXED_ASSET", "FIXED_ASSET_LAND")
    val accumDep = sumByRole("ACCUM_DEP")
    val fixedNet = fixedGross - accumDep
    val totalAssets = totalCurrentAssets + fixedNet

    // Liabilities
    val voluntaryLiab = sumByRole("SAVINGS_VOLUNTARY")
    val shuPayable = sumByRole("SHU_PAYABLE")
    val shortTermOther = sumByRole("PAYABLE", "ACCRUED_EXP", "UNEARNED_REV")
    val shortTermTotal = voluntaryLiab + shuPayable + shortTermOther
    val longTermTotal = sumByRole("EXTERNAL_LOAN")
    val totalLiabilities = shortTermTotal + longTermTotal

    // Equity
    val principalEq = sumByRole("SAVINGS_PRINCIPAL")
    val mandatoryEq = sumByRole("SAVINGS_MANDATORY")
    val reservesEq = sumByRole("EQUITY_RESERVE")
    val otherCapEq = sumByRole("EQUITY_CAPITAL")
    val retainedShuEq = sumByRole("SHU_RETAINED")
    val totalEquity = principalEq + mandatoryEq + reservesEq + otherCapEq + retainedShuEq + netShu

    val isBalanced = totalAssets == (totalLiabilities + totalEquity)

    // Cash Flow (Direct derivation from Cash + Bank journal movements)
    val cashBankIds = accounts.filter { it.role in listOf("CASH", "BANK") }.map { it.id }.toSet()
    val accountById = accounts.associateBy { it.id }
    var opCf = 0L
    var invCf = 0L
    var finCf = 0L

    for (j in filterJournals(journals, periodId = periodId, unitId = unitId)) {
      val cashDelta = j.lines.filter { it.accountId in cashBankIds }.sumOf { it.debit - it.credit }
      if (cashDelta == 0L) continue
      val counterRoles = j.lines.filter { it.accountId !in cashBankIds }.mapNotNull { accountById[it.accountId]?.role }
      when {
        counterRoles.any { it in listOf("FIXED_ASSET", "FIXED_ASSET_LAND") } -> invCf += cashDelta
        counterRoles.any { it in listOf("SAVINGS_PRINCIPAL", "SAVINGS_MANDATORY", "EXTERNAL_LOAN", "EQUITY_CAPITAL", "SHU_PAYABLE") } -> finCf += cashDelta
        else -> opCf += cashDelta
      }
    }

    return FinancialStatements(
      salesRevenue = salesRev,
      serviceRevenue = serviceRev,
      interestRevenue = interestRev,
      otherRevenue = otherRev,
      salesReturns = salesReturns,
      totalRevenue = totalRev,
      cogs = cogs,
      grossProfit = grossProfit,
      operatingExpenses = opex,
      cooperativeExpenses = coopExp,
      taxExpenses = taxExp,
      shuBeforeTax = shuBeforeTax,
      netShu = netShu,
      cashBalance = cashBal,
      bankBalance = bankBal,
      receivablesNet = receivablesNet,
      inventoryBalance = inventoryBal,
      otherCurrentAssets = otherCurrentAssets,
      totalCurrentAssets = totalCurrentAssets,
      fixedAssetsGross = fixedGross,
      accumulatedDep = accumDep,
      fixedAssetsNet = fixedNet,
      totalAssets = totalAssets,
      shortTermLiabilities = shortTermTotal,
      voluntarySavingsLiab = voluntaryLiab,
      shuPayableLiab = shuPayable,
      longTermLiabilities = longTermTotal,
      totalLiabilities = totalLiabilities,
      principalSavingsEq = principalEq,
      mandatorySavingsEq = mandatoryEq,
      reservesEq = reservesEq,
      otherCapitalEq = otherCapEq,
      retainedShuEq = retainedShuEq,
      totalEquity = totalEquity,
      isBalanced = isBalanced,
      operatingCashFlow = opCf,
      investingCashFlow = invCf,
      financingCashFlow = finCf,
      netCashFlow = opCf + invCf + finCf,
    )
  }
}
