package com.example.domain

import com.example.core.formatIdr
import com.example.data.model.BudgetItem
import com.example.data.model.BusinessUnit
import com.example.data.model.Cooperative
import com.example.data.model.FixedAsset
import com.example.data.model.JournalEntry
import com.example.data.model.Member
import com.example.data.model.MemberLoan
import com.example.data.model.MemberShuShare
import com.example.data.model.ReconciliationRecord
import com.example.data.model.ShuAllocationItem
import com.example.data.model.ShuPeriod
import java.math.BigDecimal
import java.math.RoundingMode

data class FinancialRatioMetric(
  val name: String,
  val formula: String,
  val valueDisplay: String,
  val numericValue: Double,
  val periodLabel: String,
  val dataSource: String,
  val interpretation: String,
  val status: String, // GOOD, WATCH, CRITICAL
)

data class UnitPerformanceMetric(
  val unit: BusinessUnit,
  val revenue: Long,
  val expenses: Long,
  val shu: Long,
  val contributionPct: Double,
)

data class DiagnosisItem(
  val title: String,
  val severity: String, // INFO, WARNING, CRITICAL
  val explanation: String,
  val indicatorDetail: String,
)

object DepreciationAndShuEngine {

  fun computeMonthlyDepreciation(asset: FixedAsset): Long {
    if (asset.isLand || asset.status != "ACTIVE" || asset.usefulLifeMonths <= 0) return 0L
    val depreciableBase = (asset.acquisitionCost - asset.residualValue).coerceAtLeast(0L)
    if (depreciableBase == 0L) return 0L
    val remainingToDepreciate = (depreciableBase - asset.accumulatedDep).coerceAtLeast(0L)
    if (remainingToDepreciate == 0L) return 0L

    val monthly = BigDecimal(depreciableBase)
      .divide(BigDecimal(asset.usefulLifeMonths), 0, RoundingMode.HALF_UP)
      .toLong()
      .coerceAtLeast(1L)
    return minOf(monthly, remainingToDepreciate)
  }

  fun computeDisposalGainLoss(asset: FixedAsset, proceeds: Long): Long =
    proceeds - asset.bookValue

  fun validateShuAllocations(allocations: List<ShuAllocationItem>): Pair<Boolean, Int> {
    val totalBps = allocations.sumOf { it.percentBps }
    return (totalBps == 10_000) to totalBps
  }

  fun computeAllocatedAmounts(netShu: Long, allocations: List<ShuAllocationItem>): List<ShuAllocationItem> {
    if (netShu <= 0L) return allocations.map { it.copy(allocatedAmount = 0L) }
    var running = 0L
    return allocations.mapIndexed { idx, item ->
      val amt = if (idx == allocations.lastIndex) {
        (netShu - running).coerceAtLeast(0L)
      } else {
        BigDecimal(netShu)
          .multiply(BigDecimal(item.percentBps))
          .divide(BigDecimal(10_000), 0, RoundingMode.HALF_UP)
          .toLong()
      }
      running += amt
      item.copy(allocatedAmount = amt)
    }
  }

  fun computeMemberShuShares(
    coopId: String,
    staffUids: List<String>,
    shuId: String,
    allocations: List<ShuAllocationItem>,
    members: List<Member>,
    memberBusinessVolume: Map<String, Long>,
  ): List<MemberShuShare> {
    val activeMembers = members.filter { it.status == "ACTIVE" }
    if (activeMembers.isEmpty()) return emptyList()

    val capitalPool = allocations.firstOrNull { it.code == "MEMBER_CAPITAL" }?.allocatedAmount ?: 0L
    val businessPool = allocations.firstOrNull { it.code == "MEMBER_BUSINESS" }?.allocatedAmount ?: 0L

    val totalSavingsAll = activeMembers.sumOf { it.principalBalance + it.mandatoryBalance }.coerceAtLeast(1L)
    val totalBizAll = activeMembers.sumOf { memberBusinessVolume[it.id] ?: 0L }

    return activeMembers.map { m ->
      val mSavings = m.principalBalance + m.mandatoryBalance
      val mBiz = memberBusinessVolume[m.id] ?: 0L
      val capShu = BigDecimal(capitalPool)
        .multiply(BigDecimal(mSavings))
        .divide(BigDecimal(totalSavingsAll), 0, RoundingMode.HALF_UP)
        .toLong()
      val bizShu = if (totalBizAll > 0L) {
        BigDecimal(businessPool)
          .multiply(BigDecimal(mBiz))
          .divide(BigDecimal(totalBizAll), 0, RoundingMode.HALF_UP)
          .toLong()
      } else 0L

      MemberShuShare(
        id = "${shuId}_${m.id}",
        coopId = coopId,
        staffUids = staffUids,
        shuId = shuId,
        memberId = m.id,
        memberName = m.fullName,
        savingsContribution = mSavings,
        businessContribution = mBiz,
        capitalShu = capShu,
        businessShu = bizShu,
        totalShu = capShu + bizShu,
        paidAmount = 0L,
        status = "UNPAID",
      )
    }
  }

  fun computeFinancialRatios(
    statements: FinancialStatements,
    coop: Cooperative?,
    periodLabel: String,
  ): List<FinancialRatioMetric> {
    val minLiq = (coop?.minLiquidityPct ?: 150).toDouble()
    val minRoa = (coop?.minRoaPct ?: 5).toDouble()

    val currentLiab = statements.shortTermLiabilities
    val currentRatioPct = if (currentLiab > 0L) {
      (statements.totalCurrentAssets.toDouble() / currentLiab.toDouble()) * 100.0
    } else if (statements.totalCurrentAssets > 0L) 999.0 else 0.0

    val solvencyPct = if (statements.totalLiabilities > 0L) {
      (statements.totalAssets.toDouble() / statements.totalLiabilities.toDouble()) * 100.0
    } else if (statements.totalAssets > 0L) 999.0 else 0.0

    val roaPct = if (statements.totalAssets > 0L) {
      (statements.netShu.toDouble() / statements.totalAssets.toDouble()) * 100.0
    } else 0.0

    val roePct = if (statements.totalEquity > 0L) {
      (statements.netShu.toDouble() / statements.totalEquity.toDouble()) * 100.0
    } else 0.0

    val bopoPct = if (statements.totalRevenue > 0L) {
      ((statements.cogs + statements.operatingExpenses + statements.cooperativeExpenses).toDouble() / statements.totalRevenue.toDouble()) * 100.0
    } else 0.0

    return listOf(
      FinancialRatioMetric(
        name = "Current Ratio (Liquidity)",
        formula = "Current Assets / Short-Term Liabilities × 100%",
        valueDisplay = if (currentLiab == 0L && statements.totalCurrentAssets > 0L) "No ST Debt" else String.format("%.1f%%", currentRatioPct),
        numericValue = currentRatioPct,
        periodLabel = periodLabel,
        dataSource = "Balance Sheet (Posted Journals)",
        interpretation = "Measures short-term obligation coverage against threshold ${minLiq.toInt()}%.",
        status = when {
          currentRatioPct >= minLiq -> "GOOD"
          currentRatioPct >= 100.0 -> "WATCH"
          else -> "CRITICAL"
        },
      ),
      FinancialRatioMetric(
        name = "Solvency Ratio",
        formula = "Total Assets / Total Liabilities × 100%",
        valueDisplay = if (statements.totalLiabilities == 0L && statements.totalAssets > 0L) "Debt-Free" else String.format("%.1f%%", solvencyPct),
        numericValue = solvencyPct,
        periodLabel = periodLabel,
        dataSource = "Balance Sheet (Posted Journals)",
        interpretation = "Ability of total cooperative assets to cover all external & member liabilities.",
        status = if (solvencyPct >= 110.0) "GOOD" else if (solvencyPct >= 100.0) "WATCH" else "CRITICAL",
      ),
      FinancialRatioMetric(
        name = "Return on Assets (ROA)",
        formula = "Net SHU / Total Assets × 100%",
        valueDisplay = String.format("%.2f%%", roaPct),
        numericValue = roaPct,
        periodLabel = periodLabel,
        dataSource = "Operating Results & Balance Sheet",
        interpretation = "Asset productivity compared to cooperative threshold (${minRoa.toInt()}%).",
        status = if (roaPct >= minRoa) "GOOD" else if (roaPct > 0.0) "WATCH" else "CRITICAL",
      ),
      FinancialRatioMetric(
        name = "Return on Equity (ROE)",
        formula = "Net SHU / Total Equity × 100%",
        valueDisplay = String.format("%.2f%%", roePct),
        numericValue = roePct,
        periodLabel = periodLabel,
        dataSource = "Operating Results & Member Equity",
        interpretation = "Surplus generated relative to member capital & cooperative reserves.",
        status = if (roePct >= minRoa) "GOOD" else if (roePct > 0.0) "WATCH" else "CRITICAL",
      ),
      FinancialRatioMetric(
        name = "Operating Efficiency (BOPO)",
        formula = "(COGS + Operating & Coop Expenses) / Total Revenue × 100%",
        valueDisplay = String.format("%.1f%%", bopoPct),
        numericValue = bopoPct,
        periodLabel = periodLabel,
        dataSource = "Operating Results Statement",
        interpretation = "Lower ratio indicates tighter cost control (< 85% target).",
        status = when {
          statements.totalRevenue == 0L -> "WATCH"
          bopoPct <= 85.0 -> "GOOD"
          bopoPct <= 100.0 -> "WATCH"
          else -> "CRITICAL"
        },
      ),
    )
  }

  fun computeUnitPerformances(
    units: List<BusinessUnit>,
    accounts: List<com.example.data.model.Account>,
    journals: List<JournalEntry>,
    periodId: String?,
  ): List<UnitPerformanceMetric> {
    val raw = units.map { u ->
      val stmt = AccountingReportEngine.computeStatements(accounts, journals, periodId = periodId, unitId = u.id)
      val exp = stmt.cogs + stmt.operatingExpenses + stmt.cooperativeExpenses + stmt.taxExpenses
      Triple(u, stmt.totalRevenue, stmt.netShu to exp)
    }
    val totalRev = raw.sumOf { it.second }.coerceAtLeast(1L)
    return raw.map { (u, rev, shuExp) ->
      UnitPerformanceMetric(
        unit = u,
        revenue = rev,
        expenses = shuExp.second,
        shu = shuExp.first,
        contributionPct = (rev.toDouble() / totalRev.toDouble()) * 100.0,
      )
    }
  }

  fun diagnoseCooperativeHealth(
    statements: FinancialStatements,
    loans: List<MemberLoan>,
    unitPerfs: List<UnitPerformanceMetric>,
    budgets: List<BudgetItem>,
  ): List<DiagnosisItem> {
    val list = mutableListOf<DiagnosisItem>()
    val totalCash = statements.cashBalance + statements.bankBalance
    if (totalCash <= 0L) {
      list += DiagnosisItem(
        title = "Low Liquid Cash & Bank Reserves",
        severity = "CRITICAL",
        explanation = "Combined cash and bank balances are zero or negative; verify cash collections or postpone discretionary payouts.",
        indicatorDetail = "Cash + Bank = ${formatIdr(totalCash)}",
      )
    }
    if (statements.receivablesNet > totalCash && statements.receivablesNet > 0L) {
      list += DiagnosisItem(
        title = "Receivables Exceed Liquid Cash",
        severity = "WARNING",
        explanation = "High receivables relative to cash can tighten working capital; prioritize collection of credit sales and loan installments.",
        indicatorDetail = "Receivables Net = ${formatIdr(statements.receivablesNet)} vs Cash/Bank = ${formatIdr(totalCash)}",
      )
    }
    val overdueLoans = loans.filter { it.status == "OVERDUE" }
    if (overdueLoans.isNotEmpty()) {
      list += DiagnosisItem(
        title = "Overdue Member Loans Detected",
        severity = "WARNING",
        explanation = "${overdueLoans.size} member loan(s) are marked overdue. Schedule collection follow-ups and evaluate allowance adequacy.",
        indicatorDetail = "Overdue Principal = ${formatIdr(overdueLoans.sumOf { it.remainingPrincipal })}",
      )
    }
    val lossUnits = unitPerfs.filter { it.shu < 0L }
    if (lossUnits.isNotEmpty()) {
      list += DiagnosisItem(
        title = "Loss-Making Business Unit(s)",
        severity = "WARNING",
        explanation = "Review pricing, COGS, and overhead in: ${lossUnits.joinToString { it.unit.name }}.",
        indicatorDetail = "Combined unit deficit = ${formatIdr(lossUnits.sumOf { it.shu })}",
      )
    }
    val plannedRev = budgets.filter { it.kind == "RAPB" && it.category == "REVENUE" }.sumOf { it.plannedAmount }
    if (plannedRev > 0L && statements.totalRevenue < (plannedRev * 0.7).toLong()) {
      list += DiagnosisItem(
        title = "Revenue Below RAPB Target",
        severity = "INFO",
        explanation = "Actual revenue is currently below 70% of the annual RAPB revenue plan.",
        indicatorDetail = "Actual ${formatIdr(statements.totalRevenue)} vs Plan ${formatIdr(plannedRev)}",
      )
    }
    if (list.isEmpty()) {
      list += DiagnosisItem(
        title = "Cooperative Books Healthy & Balanced",
        severity = "INFO",
        explanation = "No liquidity deficits, overdue loans, or loss-making units detected from current database records.",
        indicatorDetail = "Assets = ${formatIdr(statements.totalAssets)}, Net SHU = ${formatIdr(statements.netShu)}",
      )
    }
    return list
  }

  fun evaluateAutomatedRatCheck(
    autoCheckKey: String,
    coop: Cooperative?,
    units: List<BusinessUnit>,
    members: List<Member>,
    journals: List<JournalEntry>,
    reconciliations: List<ReconciliationRecord>,
    assets: List<FixedAsset>,
    statements: FinancialStatements,
    shuPeriods: List<ShuPeriod>,
  ): Boolean {
    return when (autoCheckKey) {
      "AUTO_PROFILE" -> coop != null && coop.name.isNotBlank() && units.size >= 8
      "AUTO_MEMBERS" -> members.isNotEmpty()
      "AUTO_JOURNALS" -> journals.isNotEmpty() && journals.all { it.totalDebit == it.totalCredit }
      "AUTO_RECON" -> reconciliations.isNotEmpty()
      "AUTO_DEPRECIATION" -> assets.none { !it.isLand && it.status == "ACTIVE" } ||
        assets.filter { !it.isLand && it.status == "ACTIVE" }.all { it.lastDepMonth.isNotBlank() }
      "AUTO_REPORTS" -> statements.isBalanced && journals.isNotEmpty()
      "AUTO_SHU" -> shuPeriods.any { it.status in listOf("APPROVED", "DISTRIBUTED") && validateShuAllocations(it.allocations).first }
      else -> false
    }
  }
}
