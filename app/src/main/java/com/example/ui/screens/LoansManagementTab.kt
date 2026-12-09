@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.addMonthsIso
import com.example.core.compareIsoDates
import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.core.isValidIsoDate
import com.example.core.parseDoubleStrictOrNull
import com.example.core.parseNonNegativeLongOrNull
import com.example.core.todayIso
import com.example.data.model.MemberLoan
import com.example.domain.AutoJournalEngine
import com.example.domain.LoanAndReceiptEngine
import com.example.domain.LoanCalculationMethod
import com.example.domain.TxSubType
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CoopAccentContainer
import com.example.ui.components.CoopCard
import com.example.ui.components.CoopModalSheet
import com.example.ui.components.CoopPillButton
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineErrorText
import com.example.ui.components.MoneyText
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.LocalCoopStrings

private data class LoanScheduleTarget(
  val loanNo: String,
  val memberName: String,
  val principal: Long,
  val ratePct: Double,
  val termMonths: Int,
  val initialMethod: LoanCalculationMethod,
)

@Composable
fun LoansManagementTab(data: CoopWorkspaceData, viewModel: CoopViewModel, canEdit: Boolean) {
  val coop = data.activeCoop ?: return
  val context = LocalContext.current
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val todayDate = remember { todayIso() }

  var showDisburse by remember { mutableStateOf(false) }
  var prefillPrincipal by remember { mutableStateOf("2000000") }
  var prefillRate by remember { mutableStateOf("1.5") }
  var prefillTerm by remember { mutableStateOf("12") }
  var payLoan by remember { mutableStateOf<MemberLoan?>(null) }
  var historyLoan by remember { mutableStateOf<MemberLoan?>(null) }
  var statusConfirmLoan by remember { mutableStateOf<MemberLoan?>(null) }
  var scheduleTarget by remember { mutableStateOf<LoanScheduleTarget?>(null) }

  // Interactive Loan Simulator state
  var showSimulator by remember { mutableStateOf(true) }
  var simAmountStr by remember { mutableStateOf("5000000") }
  var simRateStr by remember { mutableStateOf("1.5") }
  var simTermStr by remember { mutableStateOf("12") }
  var simMethod by remember { mutableStateOf(LoanCalculationMethod.FLAT) }

  val parsedSimPrincipal = parseNonNegativeLongOrNull(simAmountStr)
  val parsedSimRate = parseDoubleStrictOrNull(simRateStr)
  val parsedSimTerm = simTermStr.trim().toIntOrNull()
  val simValid = parsedSimPrincipal != null && parsedSimPrincipal > 0L &&
    parsedSimRate != null && parsedSimRate in 0.0..100.0 &&
    parsedSimTerm != null && parsedSimTerm in 1..360

  val simSummary = remember(parsedSimPrincipal, parsedSimRate, parsedSimTerm, simMethod) {
    LoanAndReceiptEngine.simulateLoan(
      principal = (parsedSimPrincipal ?: 0L).coerceAtLeast(0L),
      monthlyRatePct = (parsedSimRate ?: 0.0).coerceIn(0.0, 100.0),
      termMonths = (parsedSimTerm ?: 1).coerceIn(1, 360),
      method = simMethod,
    )
  }

  val activeMembers = remember(data.members) { data.members.filter { it.status == "ACTIVE" } }

  LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!canEdit) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      CoopAccentContainer(accentColor = MaterialTheme.colorScheme.primary) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(CoopIcons.Calculator, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
              Column {
                Text(s.loanSimulatorTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(s.loanSimulatorSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            TextButton(onClick = { showSimulator = !showSimulator }, modifier = Modifier.testTag("toggle_loan_simulator_button")) {
              Text(if (showSimulator) (if (isId) "Tutup" else "Hide") else (if (isId) "Buka" else "Open"))
            }
          }
          AnimatedVisibility(visible = showSimulator) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = simMethod == LoanCalculationMethod.FLAT,
                  onClick = { simMethod = LoanCalculationMethod.FLAT },
                  label = { Text(s.methodFlatLabel) },
                )
                FilterChip(
                  selected = simMethod == LoanCalculationMethod.EFFECTIVE,
                  onClick = { simMethod = LoanCalculationMethod.EFFECTIVE },
                  label = { Text(s.methodEffectiveLabel) },
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = simAmountStr,
                  onValueChange = { simAmountStr = it },
                  label = { Text(if (isId) "Pokok (Rp)" else "Principal") },
                  isError = parsedSimPrincipal == null || parsedSimPrincipal <= 0L,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  modifier = Modifier.weight(1.3f).testTag("sim_principal_input"),
                  singleLine = true,
                )
                OutlinedTextField(
                  value = simRateStr,
                  onValueChange = { simRateStr = it },
                  label = { Text(if (isId) "Jasa %/bln" else "Rate %/mo") },
                  isError = parsedSimRate == null || parsedSimRate !in 0.0..100.0,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.weight(0.9f),
                  singleLine = true,
                )
                OutlinedTextField(
                  value = simTermStr,
                  onValueChange = { simTermStr = it },
                  label = { Text(if (isId) "Tenor" else "Months") },
                  isError = parsedSimTerm == null || parsedSimTerm !in 1..360,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  modifier = Modifier.weight(0.8f),
                  singleLine = true,
                )
              }
              if (!simValid) {
                InlineErrorText(
                  if (isId) "Pokok > Rp 0, jasa 0–100%, dan tenor 1–360 bulan wajib valid."
                  else "Principal > Rp 0, rate 0–100%, and term 1–360 months must be valid.",
                )
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                  Text(s.monthlyInstallmentLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(formatIdr(simSummary.firstMonthInstallment), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Column {
                  Text(s.totalInterestLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(formatIdr(simSummary.totalInterest), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(s.totalRepaymentLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(formatIdr(simSummary.totalRepayment), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                }
              }
              if (simSummary.schedule.isNotEmpty() && simValid) {
                val first = simSummary.schedule.first()
                Text(
                  if (isId) {
                    "Bln 1: Pokok ${formatIdr(first.principalPart)} + Jasa ${formatIdr(first.interestPart)}"
                  } else {
                    "Mo 1: Principal ${formatIdr(first.principalPart)} + Interest ${formatIdr(first.interestPart)}"
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                  onClick = {
                    scheduleTarget = LoanScheduleTarget(
                      loanNo = "",
                      memberName = if (isId) "Simulasi Pinjaman" else "Loan Simulation",
                      principal = parsedSimPrincipal ?: 0L,
                      ratePct = parsedSimRate ?: 0.0,
                      termMonths = parsedSimTerm ?: 1,
                      initialMethod = simMethod,
                    )
                  },
                  enabled = simValid,
                  modifier = Modifier.weight(1f).testTag("view_sim_schedule_button"),
                ) {
                  Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(if (isId) "Lihat Jadwal" else "Schedule", maxLines = 1)
                }
                if (canEdit && activeMembers.isNotEmpty()) {
                  OutlinedButton(
                    onClick = {
                      prefillPrincipal = simAmountStr
                      prefillRate = simRateStr
                      prefillTerm = simTermStr
                      showDisburse = true
                    },
                    enabled = simValid,
                    modifier = Modifier.weight(1f).testTag("apply_sim_to_disburse_button"),
                  ) {
                    Text(s.applyToLoanFormLabel, maxLines = 1)
                  }
                }
              }
            }
          }
        }
      }
    }

    item {
      SectionHeader(
        if (isId) "Daftar Pinjaman Anggota" else "Member Loans",
        if (isId) "Pokok dan pendapatan jasa tercatat terpisah" else "Separates principal and interest income",
        action = {
          if (canEdit && activeMembers.isNotEmpty()) {
            OutlinedButton(onClick = { showDisburse = true }, modifier = Modifier.testTag("disburse_loan_button")) {
              Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(s.disburseLoanLabel)
            }
          }
        },
      )
    }
    if (data.loans.isEmpty()) {
      item {
        EmptyStateCard(
          Icons.Filled.Payments,
          if (isId) "Belum Ada Pinjaman" else "No Loans Yet",
          if (isId) "Hitung cicilan di atas lalu cairkan pinjaman untuk anggota aktif." else "Use the calculator above or disburse a loan to an active member.",
        )
      }
    } else {
      items(data.loans, key = { it.id }) { loan ->
        val paidRatio = if (loan.principalAmount > 0L) (loan.principalPaid.toFloat() / loan.principalAmount.toFloat()).coerceIn(0f, 1f) else 0f
        val isPastDue = loan.status == "ACTIVE" && loan.remainingPrincipal > 0L && compareIsoDates(loan.dueDate, todayDate) < 0
        CoopCard {
          Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("${loan.loanNo} — ${loan.memberName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  "${if (isId) "Cair" else "Disbursed"} ${formatDateId(loan.disbursementDate)} • ${loan.termMonths} ${if (isId) "bln" else "mo"} @ ${loan.interestRatePct}%",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              StatusChip(
                text = when {
                  loan.status == "PAID_OFF" -> if (isId) "LUNAS" else "PAID OFF"
                  loan.status == "OVERDUE" -> if (isId) "MENUNGGAK" else "OVERDUE"
                  isPastDue -> if (isId) "LEWAT TEMPO" else "PAST DUE"
                  else -> if (isId) "AKTIF" else "ACTIVE"
                },
                containerColor = when {
                  loan.status == "PAID_OFF" -> MaterialTheme.colorScheme.secondaryContainer
                  loan.status == "OVERDUE" || isPastDue -> MaterialTheme.colorScheme.errorContainer
                  else -> MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = when {
                  loan.status == "PAID_OFF" -> MaterialTheme.colorScheme.onSecondaryContainer
                  loan.status == "OVERDUE" || isPastDue -> MaterialTheme.colorScheme.onErrorContainer
                  else -> MaterialTheme.colorScheme.onPrimaryContainer
                },
              )
            }
            LinearProgressIndicator(progress = { paidRatio }, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${if (isId) "Pokok" else "Principal"}: ${formatIdr(loan.principalAmount)}", style = MaterialTheme.typography.labelSmall)
              Text("${if (isId) "Sisa" else "Remaining"}: ${formatIdr(loan.remainingPrincipal)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
            Text(
              "${if (isId) "Jatuh Tempo" else "Due"}: ${formatDateId(loan.dueDate)}",
              style = MaterialTheme.typography.labelSmall,
              color = if (isPastDue || loan.status == "OVERDUE") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              if (canEdit && loan.remainingPrincipal > 0L) {
                OutlinedButton(onClick = { payLoan = loan }, modifier = Modifier.testTag("pay_installment_${loan.loanNo}")) {
                  Text(s.payInstallmentLabel)
                }
                OutlinedButton(onClick = { statusConfirmLoan = loan }) {
                  Text(
                    if (loan.status == "OVERDUE") (if (isId) "Aktifkan" else "Mark Active")
                    else (if (isId) "Tunggak" else "Overdue")
                  )
                }
              }
              OutlinedButton(
                onClick = {
                  scheduleTarget = LoanScheduleTarget(
                    loanNo = loan.loanNo,
                    memberName = loan.memberName,
                    principal = loan.principalAmount,
                    ratePct = loan.interestRatePct,
                    termMonths = loan.termMonths,
                    initialMethod = LoanCalculationMethod.FLAT,
                  )
                },
                modifier = Modifier.testTag("schedule_loan_${loan.loanNo}"),
              ) {
                Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isId) "Jadwal" else "Schedule")
              }
              OutlinedButton(onClick = { historyLoan = loan }) {
                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isId) "Riwayat" else "History")
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  statusConfirmLoan?.let { loan ->
    val nextStatus = if (loan.status == "OVERDUE") "ACTIVE" else "OVERDUE"
    val isMarkingOverdue = nextStatus == "OVERDUE"
    ConfirmActionDialog(
      title = if (isId) {
        if (isMarkingOverdue) "Tandai Pinjaman Menunggak?" else "Pulihkan Status Pinjaman Aktif?"
      } else {
        if (isMarkingOverdue) "Mark Loan Overdue?" else "Restore Loan to Active?"
      },
      message = "${loan.loanNo} — ${loan.memberName} (${formatIdr(loan.remainingPrincipal)})",
      confirmLabel = if (isMarkingOverdue) (if (isId) "Tunggak" else "Mark Overdue") else (if (isId) "Aktifkan" else "Mark Active"),
      isDestructive = isMarkingOverdue,
      onConfirm = {
        viewModel.runWrite(if (isId) "Status ${loan.loanNo}: $nextStatus." else "Loan ${loan.loanNo} marked $nextStatus.") {
          viewModel.writes.updateLoanStatus(loan, nextStatus, data.currentRole.name)
        }
        statusConfirmLoan = null
      },
      onDismiss = { statusConfirmLoan = null },
    )
  }

  if (showDisburse && activeMembers.isNotEmpty()) {
    val today = remember { todayIso() }
    val initTerm = prefillTerm.trim().toIntOrNull()?.coerceIn(1, 360) ?: 12
    var member by remember { mutableStateOf(activeMembers.first()) }
    var principalStr by remember(prefillPrincipal) { mutableStateOf(prefillPrincipal) }
    var rateStr by remember(prefillRate) { mutableStateOf(prefillRate) }
    var termStr by remember(prefillTerm) { mutableStateOf(prefillTerm) }
    var dueDateStr by remember(prefillTerm) { mutableStateOf(addMonthsIso(today, initTerm)) }
    var notes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val previewPrincipal = parseNonNegativeLongOrNull(principalStr) ?: 0L
    val previewRate = parseDoubleStrictOrNull(rateStr) ?: 0.0
    val previewTerm = (termStr.trim().toIntOrNull() ?: 1).coerceIn(1, 360)
    val previewMonthly = LoanAndReceiptEngine.simulateLoan(
      principal = previewPrincipal.coerceAtLeast(0L),
      monthlyRatePct = previewRate.coerceIn(0.0, 100.0),
      termMonths = previewTerm,
      method = LoanCalculationMethod.FLAT,
    ).firstMonthInstallment

    CoopModalSheet(
      title = s.disburseLoanLabel,
      subtitle = member.fullName,
      onDismiss = { showDisburse = false },
      footer = {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(s.monthlyInstallmentLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          MoneyText(previewMonthly, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        CoopPillButton(
          text = if (isId) "Cairkan Pinjaman" else "Disburse Loan",
          icon = Icons.Filled.Payments,
          onClick = {
            if (!viewModel.checkPeriodOpen(data)) return@CoopPillButton
            val amt = parseNonNegativeLongOrNull(principalStr)
            val rate = parseDoubleStrictOrNull(rateStr)
            val term = termStr.trim().toIntOrNull()
            val dueClean = dueDateStr.trim()
            if (amt == null || amt <= 0L) {
              formError = if (isId) "Pokok pinjaman harus berupa angka lebih dari Rp 0." else "Principal must be a valid amount greater than Rp 0."
              return@CoopPillButton
            }
            if (term == null || term !in 1..360 || rate == null || rate < 0.0 || rate > 100.0) {
              formError = if (isId) "Tenor wajib 1–360 bulan dan jasa 0–100%." else "Term must be 1–360 months and rate 0–100%."
              return@CoopPillButton
            }
            if (!isValidIsoDate(dueClean) || compareIsoDates(today, dueClean) > 0) {
              formError = if (isId) "Jatuh tempo harus tanggal valid (yyyy-MM-dd) >= tanggal cair." else "Due date must be valid (yyyy-MM-dd) >= disbursement date."
              return@CoopPillButton
            }
            val nextNum = (data.loans.mapNotNull { it.loanNo.removePrefix("LN-").toIntOrNull() }.maxOrNull() ?: data.loans.size) + 1
            val loanNo = "LN-${nextNum.toString().padStart(4, '0')}"
            val build = AutoJournalEngine.buildForSubType(
              subType = TxSubType.LOAN_DISBURSEMENT,
              amount = amt,
              unitId = "bu_02",
              memo = "Loan Disbursement $loanNo - ${member.fullName}",
              accounts = data.accounts,
              currentCashBalance = data.statements.cashBalance,
              currentInventoryBalance = data.statements.inventoryBalance,
            )
            if (!build.isValid) {
              formError = build.errorMessage ?: "Invalid loan journal"
              return@CoopPillButton
            }
            viewModel.runWrite(if (isId) "Pinjaman $loanNo dicairkan." else "Loan $loanNo disbursed.") {
              viewModel.writes.disburseLoan(
                coopId = coop.id,
                staffUids = coop.staffUids,
                actorRole = data.currentRole.name,
                member = member,
                loanNo = loanNo,
                principal = amt,
                interestRatePct = rate,
                termMonths = term,
                disburseDate = today,
                dueDate = dueClean,
                periodId = data.activePeriod!!.id,
                journalNo = viewModel.nextJournalNo("JU", data.journals),
                lines = build.lines,
                notes = notes.trim(),
              )
            }
            showDisburse = false
          },
          modifier = Modifier.fillMaxWidth(),
        )
      },
    ) {
      DropdownSelector(
        label = if (isId) "Anggota Aktif" else "Active Member",
        selectedLabel = "${member.memberNo} - ${member.fullName}",
        options = activeMembers,
        optionLabel = { "${it.memberNo} - ${it.fullName}" },
        onSelect = { member = it; formError = null },
      )
      OutlinedTextField(
        value = principalStr,
        onValueChange = { principalStr = it; formError = null },
        label = { Text(if (isId) "Pokok Pinjaman (IDR)" else "Principal (IDR)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = rateStr,
          onValueChange = { rateStr = it; formError = null },
          label = { Text(if (isId) "Jasa %/bln" else "Rate %/mo") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f),
          singleLine = true,
        )
        OutlinedTextField(
          value = termStr,
          onValueChange = { raw ->
            termStr = raw
            formError = null
            raw.trim().toIntOrNull()?.takeIf { it in 1..360 }?.let { months ->
              dueDateStr = addMonthsIso(today, months)
            }
          },
          label = { Text(if (isId) "Tenor (bln)" else "Term (mo)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
          singleLine = true,
        )
      }
      OutlinedTextField(
        value = dueDateStr,
        onValueChange = { dueDateStr = it; formError = null },
        label = { Text(if (isId) "Jatuh Tempo (yyyy-MM-dd)" else "Due Date (yyyy-MM-dd)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text(if (isId) "Keperluan / Catatan" else "Purpose / Notes") },
        modifier = Modifier.fillMaxWidth(),
      )
      InlineErrorText(formError)
    }
  }

  payLoan?.let { loan ->
    val stdPrincipal = (loan.principalAmount / loan.termMonths.coerceAtLeast(1)).coerceAtMost(loan.remainingPrincipal)
    val stdInterest = ((loan.principalAmount * loan.interestRatePct) / 100.0).toLong()
    var principalStr by remember { mutableStateOf(stdPrincipal.toString()) }
    var interestStr by remember { mutableStateOf(stdInterest.toString()) }
    var penaltyStr by remember { mutableStateOf("0") }
    var paymentDateStr by remember { mutableStateOf(todayDate) }
    var formError by remember { mutableStateOf<String?>(null) }

    val previewTotal = (parseNonNegativeLongOrNull(principalStr) ?: 0L) +
      (parseNonNegativeLongOrNull(interestStr) ?: 0L) +
      (parseNonNegativeLongOrNull(penaltyStr) ?: 0L)

    CoopModalSheet(
      title = "${s.payInstallmentLabel}: ${loan.loanNo}",
      subtitle = "${loan.memberName} • ${if (isId) "Sisa Pokok" else "Remaining"}: ${formatIdr(loan.remainingPrincipal)}",
      onDismiss = { payLoan = null },
      footer = {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(if (isId) "Total Bayar" else "Total Payment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
          MoneyText(previewTotal, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        CoopPillButton(
          text = if (isId) "Bayar Angsuran" else "Post Payment",
          icon = Icons.Filled.Payments,
          onClick = {
            if (!viewModel.checkPeriodOpen(data)) return@CoopPillButton
            val pPaid = parseNonNegativeLongOrNull(principalStr)
            val iPaid = parseNonNegativeLongOrNull(interestStr)
            val penPaid = parseNonNegativeLongOrNull(penaltyStr)
            val payDateClean = paymentDateStr.trim()
            if (pPaid == null || iPaid == null || penPaid == null) {
              formError = if (isId) "Semua nominal harus berupa angka >= 0." else "All amount fields must be valid numbers >= 0."
              return@CoopPillButton
            }
            if (pPaid + iPaid + penPaid <= 0L) {
              formError = if (isId) "Total bayar harus lebih dari Rp 0." else "Total payment must exceed Rp 0."
              return@CoopPillButton
            }
            if (pPaid > loan.remainingPrincipal) {
              formError = if (isId) "Pokok melebihi sisa pinjaman (${formatIdr(loan.remainingPrincipal)})." else "Principal exceeds remaining (${formatIdr(loan.remainingPrincipal)})."
              return@CoopPillButton
            }
            if (!isValidIsoDate(payDateClean)) {
              formError = if (isId) "Format tanggal bayar harus yyyy-MM-dd." else "Payment date must use yyyy-MM-dd format."
              return@CoopPillButton
            }
            if (compareIsoDates(loan.disbursementDate, payDateClean) > 0) {
              formError = if (isId) "Tanggal bayar tidak boleh sebelum tanggal cair (${loan.disbursementDate})." else "Payment date cannot be earlier than disbursement (${loan.disbursementDate})."
              return@CoopPillButton
            }
            val build = AutoJournalEngine.buildLoanInstallmentLines(
              principalPaid = pPaid,
              interestPaid = iPaid,
              penaltyPaid = penPaid,
              unitId = "bu_02",
              memo = "Installment ${loan.loanNo} - ${loan.memberName}",
              accounts = data.accounts,
            )
            if (!build.isValid) {
              formError = build.errorMessage ?: "Invalid installment"
              return@CoopPillButton
            }
            viewModel.runWrite(if (isId) "Angsuran ${loan.loanNo} dicatat." else "Installment recorded for ${loan.loanNo}.") {
              viewModel.writes.recordLoanPayment(
                loan = loan,
                principalPaid = pPaid,
                interestPaid = iPaid,
                penaltyPaid = penPaid,
                paymentDate = payDateClean,
                periodId = data.activePeriod!!.id,
                journalNo = viewModel.nextJournalNo("JU", data.journals),
                lines = build.lines,
                actorRole = data.currentRole.name,
              )
            }
            payLoan = null
          },
          modifier = Modifier.fillMaxWidth().testTag("confirm_pay_installment_button"),
        )
      },
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SuggestionChip(
          onClick = {
            principalStr = stdPrincipal.toString()
            interestStr = stdInterest.toString()
            penaltyStr = "0"
            formError = null
          },
          label = { Text(s.presetOneInstallment) },
        )
        SuggestionChip(
          onClick = {
            principalStr = loan.remainingPrincipal.toString()
            interestStr = stdInterest.toString()
            formError = null
          },
          label = { Text(s.presetFullPayoff) },
        )
      }
      OutlinedTextField(principalStr, { principalStr = it; formError = null }, label = { Text(if (isId) "Bayar Pokok (IDR)" else "Principal Paid (IDR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(interestStr, { interestStr = it; formError = null }, label = { Text(if (isId) "Bayar Jasa/Bunga (IDR)" else "Interest Paid (IDR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(penaltyStr, { penaltyStr = it; formError = null }, label = { Text(if (isId) "Denda (IDR)" else "Penalty Paid (IDR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(
        value = paymentDateStr,
        onValueChange = { paymentDateStr = it; formError = null },
        label = { Text(if (isId) "Tanggal Bayar (yyyy-MM-dd)" else "Payment Date (yyyy-MM-dd)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("installment_date_input"),
      )
      InlineErrorText(formError)
    }
  }

  historyLoan?.let { loan ->
    val payments = data.loanPayments.filter { it.loanId == loan.id }
    CoopModalSheet(
      title = "${if (isId) "Riwayat Angsuran" else "Installment History"} • ${loan.loanNo}",
      subtitle = "${loan.memberName} • ${if (isId) "Terbayar" else "Paid"} ${formatIdr(loan.principalPaid)} / ${formatIdr(loan.principalAmount)}",
      onDismiss = { historyLoan = null },
      footer = {
        CoopPillButton(
          text = s.closeLabel,
          onClick = { historyLoan = null },
          useAccentCta = false,
          modifier = Modifier.fillMaxWidth(),
        )
      },
    ) {
      if (payments.isEmpty()) {
        Text(if (isId) "Belum ada angsuran tercatat." else "No installments recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      } else {
        payments.take(15).forEach { p ->
          CoopCard {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(formatDateId(p.paymentDate), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text("P: ${formatIdr(p.principalPaid)} | J: ${formatIdr(p.interestPaid)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              IconButton(
                onClick = {
                  val receipt = LoanAndReceiptEngine.formatLoanInstallmentReceipt(coop, loan, p, s.language)
                  sharePlainTextReceipt(context, "${s.shareReceiptLabel}: ${loan.loanNo}", receipt)
                },
              ) {
                Icon(CoopIcons.ShareReceipt, contentDescription = s.shareReceiptLabel, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }
  }

  scheduleTarget?.let { target ->
    var schedMethod by remember(target) { mutableStateOf(target.initialMethod) }
    val summary = remember(target, schedMethod) {
      LoanAndReceiptEngine.simulateLoan(
        principal = target.principal,
        monthlyRatePct = target.ratePct,
        termMonths = target.termMonths,
        method = schedMethod,
      )
    }
    CoopModalSheet(
      title = if (isId) "Jadwal Cicilan Bulanan" else "Monthly Installment Schedule",
      subtitle = buildString {
        if (target.loanNo.isNotBlank()) append("${target.loanNo} • ")
        append(target.memberName)
        append(" (${target.termMonths} ${if (isId) "bln" else "mo"})")
      },
      onDismiss = { scheduleTarget = null },
      footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = {
              val text = LoanAndReceiptEngine.formatLoanSchedule(coop, target.loanNo, target.memberName, summary, s.language)
              sharePlainTextReceipt(
                context,
                if (isId) "Jadwal Cicilan ${target.loanNo.ifBlank { target.memberName }}" else "Loan Schedule ${target.loanNo.ifBlank { target.memberName }}",
                text,
              )
            },
            modifier = Modifier.weight(1f).testTag("share_loan_schedule_button"),
          ) {
            Icon(CoopIcons.ShareReceipt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (isId) "Bagikan" else "Share", maxLines = 1)
          }
          CoopPillButton(
            text = s.closeLabel,
            onClick = { scheduleTarget = null },
            useAccentCta = false,
            modifier = Modifier.weight(1f).testTag("close_schedule_sheet_button"),
          )
        }
      },
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = schedMethod == LoanCalculationMethod.FLAT,
          onClick = { schedMethod = LoanCalculationMethod.FLAT },
          label = { Text(s.methodFlatLabel) },
          modifier = Modifier.testTag("schedule_method_flat"),
        )
        FilterChip(
          selected = schedMethod == LoanCalculationMethod.EFFECTIVE,
          onClick = { schedMethod = LoanCalculationMethod.EFFECTIVE },
          label = { Text(s.methodEffectiveLabel) },
          modifier = Modifier.testTag("schedule_method_effective"),
        )
      }
      CoopAccentContainer {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(if (isId) "Pokok" else "Principal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatIdr(summary.principal), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
          Column {
            Text(s.totalInterestLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatIdr(summary.totalInterest), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
          }
          Column(horizontalAlignment = Alignment.End) {
            Text(s.totalRepaymentLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatIdr(summary.totalRepayment), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
      summary.schedule.forEach { row ->
        CoopCard {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                if (isId) "Bulan ke-${row.month}" else "Month ${row.month}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                "${if (isId) "Pokok" else "Prin"} ${formatIdr(row.principalPart)} + ${if (isId) "Jasa" else "Int"} ${formatIdr(row.interestPart)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              MoneyText(row.totalInstallment, fontWeight = FontWeight.Bold)
              Text(
                "${if (isId) "Sisa" else "Rem"}: ${formatIdr(row.remainingPrincipal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
