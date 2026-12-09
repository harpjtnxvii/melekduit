package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.currentMonthIso
import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.ui.CoopRoute
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.BalanceRatioBar
import com.example.ui.components.BarChartPoint
import com.example.ui.components.CoopAccentContainer
import com.example.ui.components.CoopCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroBannerHeader
import com.example.ui.components.KpiSummaryCard
import com.example.ui.components.MoneyText
import com.example.ui.components.SectionHeader
import com.example.ui.components.SimpleBarChartCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.LocalCoopStrings
import com.example.ui.theme.LocalHighContrast

@Composable
fun DashboardScreen(
  data: CoopWorkspaceData,
  modifier: Modifier = Modifier,
  onNavigate: (CoopRoute) -> Unit = {},
) {
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val st = data.statements
  val activeMembers = data.members.count { it.status == "ACTIVE" }
  val inactiveMembers = data.members.count { it.status != "ACTIVE" }
  val totalSavings = data.members.sumOf { it.totalSavings }
  val activeLoans = data.loans.filter { it.status in listOf("ACTIVE", "OVERDUE") }
  val overdueLoans = data.loans.filter { it.status == "OVERDUE" }
  val unbalancedJournals = data.journals.count { it.totalDebit != it.totalCredit }
  val activeUnits = data.businessUnits.count { it.status == "ACTIVE" }
  val unitName = if (data.selectedUnitId.isBlank()) {
    if (isId) "Semua Unit (Konsolidasi)" else "All Units (Consolidated)"
  } else {
    data.businessUnits.firstOrNull { it.id == data.selectedUnitId }?.name ?: data.selectedUnitId
  }

  val thisMonth = remember { currentMonthIso() }
  val paidMandatoryMemberIds = remember(data.savingsMutations, thisMonth) {
    data.savingsMutations
      .filter { it.savingsType == "MANDATORY" && it.direction == "DEPOSIT" && it.billingMonth == thisMonth }
      .map { it.memberId }
      .toSet()
  }
  val unpaidMandatoryCount = remember(data.members, paidMandatoryMemberIds) {
    data.members.count { it.status == "ACTIVE" && !it.exemptMandatory && it.id !in paidMandatoryMemberIds }
  }

  val ratDone = data.ratChecklist.count { it.completed }
  val ratTotal = data.ratChecklist.size.coerceAtLeast(1)
  val stageChecklist = listOf(
    (if (isId) "Atur" else "Setup") to (data.accounts.isNotEmpty() && data.businessUnits.isNotEmpty()),
    (if (isId) "Anggota" else "Members") to data.members.isNotEmpty(),
    (if (isId) "Jurnal" else "Ledger") to data.journals.isNotEmpty(),
    (if (isId) "Rekon" else "Recon") to data.reconciliations.isNotEmpty(),
    "SHU" to data.shuPeriods.any { it.status != "DRAFT" },
    "RAT" to (ratDone == data.ratChecklist.size && data.ratChecklist.isNotEmpty()),
  )
  val completedStages = stageChecklist.count { it.second }
  val primaryChartColor = MaterialTheme.colorScheme.primary
  val unitPoints = remember(data.unitPerformances, primaryChartColor) {
    data.unitPerformances.filter { it.revenue > 0L || it.shu != 0L }.map {
      BarChartPoint(
        label = "${it.unit.code} ${it.unit.name} (${String.format("%.1f%%", it.contributionPct)})",
        value = it.revenue,
        color = primaryChartColor,
      )
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Spacer(Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = s.dashboardTitle,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        StatusChip(
          text = s.offlineReadyBadge,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          icon = CoopIcons.CheckBadge,
        )
      }
      Spacer(Modifier.height(10.dp))
      val isHealthy = st.isBalanced && unbalancedJournals == 0
      HeroBannerHeader(
        title = data.activeCoop?.name ?: "Cooperative Workspace",
        subtitle = "${data.activePeriod?.name ?: s.allPeriodsLabel} • $unitName",
        badgeText = if (isHealthy) s.balanceSheetOk else s.checkBalance,
        badgeContainer = if (isHealthy) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        badgeContent = if (isHealthy) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
      )
    }

    // 1-Tap Quick Actions Bento Row
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        QuickActionTile(
          label = s.quickTx,
          icon = CoopIcons.Transaction,
          tint = MaterialTheme.colorScheme.primary,
          container = MaterialTheme.colorScheme.primaryContainer,
          onClick = { onNavigate(CoopRoute.TRANSACTIONS) },
          modifier = Modifier.weight(1f).testTag("quick_tx_button"),
        )
        QuickActionTile(
          label = s.quickMembers,
          icon = CoopIcons.Members,
          tint = MaterialTheme.colorScheme.secondary,
          container = MaterialTheme.colorScheme.secondaryContainer,
          onClick = { onNavigate(CoopRoute.MEMBERS_LOANS) },
          modifier = Modifier.weight(1f).testTag("quick_members_button"),
        )
        QuickActionTile(
          label = s.quickReports,
          icon = CoopIcons.Statements,
          tint = MaterialTheme.colorScheme.tertiary,
          container = MaterialTheme.colorScheme.tertiaryContainer,
          onClick = { onNavigate(CoopRoute.FINANCIAL_REPORTS) },
          modifier = Modifier.weight(1f).testTag("quick_reports_button"),
        )
        QuickActionTile(
          label = s.quickRat,
          icon = CoopIcons.RatChecklist,
          tint = MaterialTheme.colorScheme.primary,
          container = MaterialTheme.colorScheme.primaryContainer,
          onClick = { onNavigate(CoopRoute.RAT_CHECKLIST) },
          modifier = Modifier.weight(1f).testTag("quick_rat_button"),
        )
      }
    }

    // Cooperative Action Center (Overdue Loans + Monthly Mandatory Dues)
    item {
      val hasAttention = unpaidMandatoryCount > 0 || overdueLoans.isNotEmpty()
      val accent = when {
        overdueLoans.isNotEmpty() -> MaterialTheme.colorScheme.error
        unpaidMandatoryCount > 0 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
      }
      CoopAccentContainer(
        accentColor = accent,
        modifier = Modifier.fillMaxWidth().testTag("action_center_card"),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(s.actionCenterTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(s.actionCenterSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
              imageVector = if (hasAttention) CoopIcons.AlertTriangle else CoopIcons.CheckBadge,
              contentDescription = null,
              tint = accent,
              modifier = Modifier.size(20.dp),
            )
          }

          if (!hasAttention) {
            Text(
              text = s.allClearAlert,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.secondary,
            )
          } else {
            if (unpaidMandatoryCount > 0) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "• $unpaidMandatoryCount ${s.unpaidMandatoryAlert} ($thisMonth)",
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                OutlinedButton(onClick = { onNavigate(CoopRoute.MEMBERS_LOANS) }) {
                  Text(s.collectNowLabel)
                }
              }
            }
            if (overdueLoans.isNotEmpty()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "• ${overdueLoans.size} ${s.overdueLoansAlert} (${formatIdr(overdueLoans.sumOf { it.remainingPrincipal })})",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                OutlinedButton(onClick = { onNavigate(CoopRoute.MEMBERS_LOANS) }) {
                  Text(s.reviewLoansLabel)
                }
              }
            }
          }
        }
      }
    }

    // Financial Position Bento Grid (4 Core Metrics + Balance Ratio)
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        KpiSummaryCard(
          title = s.kpiTotalAssets,
          value = formatIdr(st.totalAssets),
          subtitle = "L+E: ${formatIdr(st.totalLiabilities + st.totalEquity)}",
          icon = CoopIcons.Cooperative,
          accentColor = MaterialTheme.colorScheme.primary,
          onClick = { onNavigate(CoopRoute.FINANCIAL_REPORTS) },
          modifier = Modifier.weight(1f),
        )
        KpiSummaryCard(
          title = s.kpiNetShu,
          value = formatIdr(st.netShu),
          subtitle = "${if (isId) "Pend." else "Rev"} ${formatIdr(st.totalRevenue)}",
          icon = CoopIcons.TrendingUp,
          accentColor = if (st.netShu >= 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
          onClick = { onNavigate(CoopRoute.SHU_DISTRIBUTION) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        KpiSummaryCard(
          title = s.kpiCashBank,
          value = formatIdr(st.cashBalance + st.bankBalance),
          subtitle = "${if (isId) "Kas" else "Cash"} ${formatIdr(st.cashBalance)} | Bank ${formatIdr(st.bankBalance)}",
          icon = CoopIcons.Wallet,
          accentColor = MaterialTheme.colorScheme.secondary,
          onClick = { onNavigate(CoopRoute.RECONCILIATION) },
          modifier = Modifier.weight(1f),
        )
        KpiSummaryCard(
          title = s.kpiMembersLoans,
          value = "$activeMembers ${s.activeLabel} ($inactiveMembers ${s.otherLabel})",
          subtitle = "${if (isId) "Simp." else "Savings"} ${formatIdr(totalSavings)} • ${activeLoans.size} ${if (isId) "Pinj." else "Loans"}",
          icon = CoopIcons.Members,
          accentColor = if (overdueLoans.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          onClick = { onNavigate(CoopRoute.MEMBERS_LOANS) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Liabilities vs Member Equity Ratio Visualizer
    if (st.totalAssets > 0L || (st.totalLiabilities + st.totalEquity) > 0L) {
      item {
        BalanceRatioBar(
          leftLabel = s.balanceRatioLiab,
          leftAmount = st.totalLiabilities,
          rightLabel = s.balanceRatioEquity,
          rightAmount = st.totalEquity,
          leftColor = MaterialTheme.colorScheme.tertiary,
          rightColor = MaterialTheme.colorScheme.secondary,
        )
      }
    }

    // 6-Stage Cooperative Accounting Cycle Progress
    item {
      CoopCard(modifier = Modifier.fillMaxWidth(), onClick = { onNavigate(CoopRoute.RAT_CHECKLIST) }) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(s.cycleReadinessTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("$completedStages / 6 ${s.stagesLabel} • RAT $ratDone/$ratTotal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
          }
          LinearProgressIndicator(
            progress = { (completedStages.toFloat() / 6f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
          )
          @OptIn(ExperimentalLayoutApi::class)
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            stageChecklist.forEach { (label, done) ->
              StatusChip(
                text = label,
                containerColor = if (done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (done) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Revenue vs Expense & Business Unit Contribution Charts
    item {
      SimpleBarChartCard(
        title = s.chartPeriodPerfTitle,
        points = listOf(
          BarChartPoint(s.revLabel, st.totalRevenue, MaterialTheme.colorScheme.secondary),
          BarChartPoint(s.cogsLabel, st.cogs, MaterialTheme.colorScheme.tertiary),
          BarChartPoint(s.opexLabel, st.operatingExpenses + st.cooperativeExpenses, MaterialTheme.colorScheme.error),
          BarChartPoint(s.currentShuLabel, st.netShu.coerceAtLeast(0L), MaterialTheme.colorScheme.primary),
        ),
      )
    }

    if (unitPoints.isNotEmpty()) {
      item {
        SimpleBarChartCard(
          title = "${s.chartUnitContribTitle} ($activeUnits Unit)",
          points = unitPoints,
        )
      }
    }

    // 6 Latest Journals
    item {
      SectionHeader(
        title = s.latestJournalsTitle,
        subtitle = s.latestJournalsSubtitle,
        action = if (data.journals.isNotEmpty()) {
          {
            TextButton(onClick = { onNavigate(CoopRoute.GENERAL_JOURNAL) }) {
              Text(s.viewAllLabel)
            }
          }
        } else null,
      )
    }
    if (data.journals.isEmpty()) {
      item {
        EmptyStateCard(
          icon = CoopIcons.Journal,
          title = s.noJournalsTitle,
          description = s.noJournalsDesc,
          actionLabel = s.recordFirstTxLabel,
          onAction = { onNavigate(CoopRoute.TRANSACTIONS) },
        )
      }
    } else {
      items(data.journals.take(6), key = { it.id }) { j ->
        CoopCard(onClick = { onNavigate(CoopRoute.GENERAL_JOURNAL) }) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text("${j.journalNo} (${j.journalType}) • ${formatDateId(j.entryDate)}", style = MaterialTheme.typography.labelLarge)
              Text(j.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
              MoneyText(j.totalDebit)
              Spacer(Modifier.height(3.dp))
              StatusChip(
                text = j.status,
                containerColor = if (j.status == "POSTED") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                contentColor = if (j.status == "POSTED") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun QuickActionTile(
  label: String,
  icon: ImageVector,
  tint: Color,
  container: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val highContrast = LocalHighContrast.current
  CoopCard(
    onClick = onClick,
    modifier = modifier,
    borderColor = if (highContrast) tint else MaterialTheme.colorScheme.outlineVariant,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 13.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        color = container,
        shape = RoundedCornerShape(14.dp),
        border = if (highContrast) BorderStroke(1.dp, tint.copy(alpha = 0.5f)) else null,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = tint,
          modifier = Modifier.padding(10.dp).size(20.dp),
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}
