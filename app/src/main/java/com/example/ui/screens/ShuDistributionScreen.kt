@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.core.formatIdr
import com.example.core.isValidIsoDate
import com.example.core.parseDoubleStrictOrNull
import com.example.core.parseNonNegativeLongOrNull
import com.example.core.todayIso
import com.example.data.model.MemberShuShare
import com.example.domain.AutoJournalEngine
import com.example.domain.DefaultCoopTemplates
import com.example.domain.DepreciationAndShuEngine
import com.example.domain.LoanAndReceiptEngine
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CoopAccentContainer
import com.example.ui.components.CoopCard
import com.example.ui.components.CoopModalSheet
import com.example.ui.components.CoopPillButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineErrorText
import com.example.ui.components.MoneyText
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.SearchFilterField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.LocalCoopStrings
import kotlin.math.roundToInt

private fun formatPctText(percentBps: Int): String {
  val pct = percentBps / 100.0
  return if (percentBps % 100 == 0) "${percentBps / 100}" else String.format("%.2f", pct).trimEnd('0').trimEnd('.')
}

@Composable
fun ShuDistributionScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val coop = data.activeCoop ?: return
  val context = LocalContext.current
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canManage = data.currentRole.canManageAccounting()
  val allocations = remember { mutableStateListOf(*DefaultCoopTemplates.defaultShuAllocations().toTypedArray()) }
  val pctTexts = remember { mutableStateListOf(*allocations.map { formatPctText(it.percentBps) }.toTypedArray()) }
  var ratBasis by remember(data.activePeriod?.year, isId) {
    mutableStateOf(
      if (isId) "Keputusan RAT Tahun ${data.activePeriod?.year ?: 2026}"
      else "RAT Annual Decision FY ${data.activePeriod?.year ?: 2026}",
    )
  }
  var payTarget by remember { mutableStateOf<MemberShuShare?>(null) }
  var confirmApproveShu by remember { mutableStateOf(false) }
  var memberQuery by remember { mutableStateOf("") }

  val allPctInputsValid = pctTexts.all { raw ->
    val t = raw.trim()
    t.isEmpty() || (parseDoubleStrictOrNull(t)?.let { it in 0.0..100.0 } == true)
  }
  val (validPct, totalBps) = DepreciationAndShuEngine.validateShuAllocations(allocations.toList())
  val ratValid = ratBasis.trim().length >= 3
  val currentShu = data.shuPeriods.firstOrNull { it.periodId == data.activePeriod?.id }
  val previewAllocs = DepreciationAndShuEngine.computeAllocatedAmounts(data.statements.netShu, allocations.toList())
  val deltaPct = (10000 - totalBps) / 100.0
  val filteredShares = remember(data.memberShuShares, memberQuery) {
    val q = memberQuery.trim().lowercase()
    if (q.isBlank()) data.memberShuShares
    else data.memberShuShares.filter { it.memberName.lowercase().contains(q) || it.status.lowercase().contains(q) }
  }

  LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp).testTag("shu_list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (!canManage) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(
        s.shuScreenTitle,
        if (isId) "SHU Bersih tersedia: ${formatIdr(data.statements.netShu)}" else "Net SHU available: ${formatIdr(data.statements.netShu)}",
        action = {
          StatusChip(
            text = currentShu?.status ?: String.format("%.1f%%", totalBps / 100.0),
            icon = if (validPct || currentShu != null) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            containerColor = if (validPct || currentShu != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
            contentColor = if (validPct || currentShu != null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
          )
        },
      )
    }

    if (currentShu == null) {
      item {
        CoopAccentContainer {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text(
                if (isId) "Atur Persentase SHU (Total = 100%)" else "Set SHU Percentages (Total = 100%)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = {
                  val defaults = DefaultCoopTemplates.defaultShuAllocations()
                  allocations.clear()
                  allocations.addAll(defaults)
                  pctTexts.clear()
                  pctTexts.addAll(defaults.map { formatPctText(it.percentBps) })
                },
                modifier = Modifier.testTag("reset_shu_default_button"),
              ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isId) "Reset" else "Reset")
              }
            }
            LinearProgressIndicator(
              progress = { (totalBps.toFloat() / 10000f).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(),
              color = if (validPct) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
            )
            if (!allPctInputsValid) {
              InlineErrorText(if (isId) "Masukkan persentase angka valid (0–100%)." else "Enter valid numeric percentages (0–100%).")
            } else if (!validPct) {
              InlineErrorText(
                if (deltaPct > 0) {
                  if (isId) "Kurang ${String.format("%.2f%%", deltaPct)} lagi untuk mencapai 100%." else "Remaining ${String.format("%.2f%%", deltaPct)} needed to reach 100%."
                } else {
                  if (isId) "Melebihi 100% sebesar ${String.format("%.2f%%", -deltaPct)}." else "Exceeded 100% by ${String.format("%.2f%%", -deltaPct)}."
                },
              )
            }
            allocations.forEachIndexed { idx, item ->
              val previewAmt = previewAllocs.getOrNull(idx)?.allocatedAmount ?: 0L
              val rawText = pctTexts.getOrElse(idx) { "" }
              val rowInvalid = rawText.isNotBlank() && (parseDoubleStrictOrNull(rawText)?.let { it in 0.0..100.0 } != true)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1.3f)) {
                  Text(item.label, style = MaterialTheme.typography.bodySmall)
                  Text(if (isId) "Alokasi: ${formatIdr(previewAmt)}" else "Allocated: ${formatIdr(previewAmt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                  value = rawText,
                  onValueChange = { raw ->
                    if (idx in pctTexts.indices) pctTexts[idx] = raw
                    val pct = if (raw.isBlank()) 0.0 else (parseDoubleStrictOrNull(raw) ?: 0.0)
                    allocations[idx] = item.copy(percentBps = (pct * 100.0).roundToInt().coerceAtLeast(0))
                  },
                  label = { Text("%") },
                  placeholder = { Text("0") },
                  isError = rowInvalid,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.weight(0.6f),
                  singleLine = true,
                )
              }
            }
            OutlinedTextField(
              value = ratBasis,
              onValueChange = { ratBasis = it },
              label = { Text(if (isId) "Dasar Keputusan RAT *" else "RAT Decision Reference *") },
              isError = !ratValid,
              modifier = Modifier.fillMaxWidth(),
            )
            if (!ratValid) {
              InlineErrorText(if (isId) "Dasar keputusan RAT minimal 3 karakter." else "RAT decision basis must be at least 3 characters.")
            } else if (data.statements.netShu <= 0L) {
              InlineErrorText(if (isId) "SHU Bersih harus bernilai positif sebelum disahkan." else "Positive Net SHU is required before approval.")
            }
            CoopPillButton(
              text = if (isId) "Sahkan & Kunci Alokasi SHU (Jurnal JU)" else "Approve & Lock SHU Allocation (JU Journal)",
              icon = Icons.Filled.PieChart,
              enabled = canManage && allPctInputsValid && validPct && ratValid && data.statements.netShu > 0L,
              onClick = { confirmApproveShu = true },
              modifier = Modifier.fillMaxWidth().testTag("approve_shu_button"),
            )
          }
        }
      }
    } else {
      item {
        CoopAccentContainer {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              if (isId) "SHU Disahkan Tahun ${currentShu.periodYear} • ${currentShu.ratBasis}" else "Approved SHU FY ${currentShu.periodYear} • ${currentShu.ratBasis}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            currentShu.allocations.forEach { a ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${a.label} (${a.percentBps / 100.0}%)", style = MaterialTheme.typography.bodySmall)
                MoneyText(a.allocatedAmount)
              }
            }
          }
        }
      }
    }

    item {
      SectionHeader(
        if (isId) "Rincian SHU Anggota (${data.memberShuShares.size})"
        else "Member SHU Shares (${data.memberShuShares.size})",
      )
    }
    if (data.memberShuShares.isNotEmpty()) {
      item {
        SearchFilterField(
          query = memberQuery,
          onQueryChange = { memberQuery = it },
          placeholder = if (isId) "Cari nama anggota atau status" else "Search member name or status",
          modifier = Modifier.testTag("search_shu_member_input"),
        )
      }
    }
    if (filteredShares.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Filled.PieChart,
          title = if (data.memberShuShares.isEmpty()) (if (isId) "Belum Ada Hitungan SHU Anggota" else "No Member SHU Shares Yet")
          else (if (isId) "Anggota Tidak Ditemukan" else "No Matching Members"),
          description = if (isId) "Sahkan alokasi SHU di atas saat SHU Bersih positif untuk menghitung bagian tiap anggota." else "Approve SHU allocation above once Net SHU is positive to compute member shares.",
          actionLabel = if (memberQuery.isNotBlank()) s.clearFiltersLabel else null,
          onAction = if (memberQuery.isNotBlank()) { { memberQuery = "" } } else null,
        )
      }
    } else {
      items(filteredShares, key = { it.id }) { ms ->
        val remaining = (ms.totalShu - ms.paidAmount).coerceAtLeast(0L)
        CoopCard {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
              Text(ms.memberName, style = MaterialTheme.typography.titleSmall)
              Text(
                if (isId) "Jasa Modal: ${formatIdr(ms.capitalShu)} + Jasa Usaha: ${formatIdr(ms.businessShu)}" else "Capital: ${formatIdr(ms.capitalShu)} + Business: ${formatIdr(ms.businessShu)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                if (isId) "Total: ${formatIdr(ms.totalShu)} • Dibayar: ${formatIdr(ms.paidAmount)}" else "Total: ${formatIdr(ms.totalShu)} • Paid: ${formatIdr(ms.paidAmount)}",
                style = MaterialTheme.typography.labelSmall,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              IconButton(
                onClick = {
                  val slip = LoanAndReceiptEngine.formatShuReceipt(coop, ms, currentShu?.periodYear ?: (data.activePeriod?.year ?: 2026), s.language)
                  sharePlainTextReceipt(context, "${if (isId) "Slip SHU" else "SHU Slip"}: ${ms.memberName}", slip)
                },
                modifier = Modifier.testTag("share_shu_slip_${ms.memberId}"),
              ) {
                Icon(CoopIcons.ShareReceipt, contentDescription = if (isId) "Bagikan Slip SHU" else "Share SHU Slip", modifier = Modifier.size(18.dp))
              }
              if (canManage && remaining > 0L) {
                OutlinedButton(onClick = { payTarget = ms }) { Text(if (isId) "Bayar" else "Pay") }
              } else {
                StatusChip(ms.status, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  if (confirmApproveShu) {
    ConfirmActionDialog(
      title = if (isId) "Sahkan & Kunci Pembagian SHU?" else "Approve & Lock SHU Distribution?",
      message = if (isId) {
        "Alokasi SHU sebesar ${formatIdr(data.statements.netShu)} akan dikunci, dibukukan ke Jurnal JU, dan porsi SHU tiap anggota akan dihitung."
      } else {
        "SHU allocation of ${formatIdr(data.statements.netShu)} will be locked, posted to JU Journal, and member shares computed."
      },
      confirmLabel = if (isId) "Sahkan SHU" else "Approve SHU",
      onConfirm = {
        confirmApproveShu = false
        viewModel.approveShu(data, allocations.toList(), ratBasis.trim())
      },
      onDismiss = { confirmApproveShu = false },
    )
  }

  payTarget?.let { share ->
    val remaining = (share.totalShu - share.paidAmount).coerceAtLeast(0L)
    var payStr by remember(share.id) { mutableStateOf(remaining.toString()) }
    var payDateStr by remember(share.id) { mutableStateOf(todayIso()) }
    var payErr by remember(share.id) { mutableStateOf<String?>(null) }

    val previewPay = parseNonNegativeLongOrNull(payStr) ?: 0L
    CoopModalSheet(
      title = if (isId) "Pencairan SHU: ${share.memberName}" else "Pay SHU: ${share.memberName}",
      subtitle = "${if (isId) "Kas Tersedia" else "Available Cash"}: ${formatIdr(data.statements.cashBalance)}",
      onDismiss = { payTarget = null },
      footer = {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(if (isId) "Nominal Dicairkan" else "Payout Total", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
          MoneyText(previewPay, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        CoopPillButton(
          text = if (isId) "Bayar SHU Anggota" else "Pay SHU",
          onClick = {
            if (!viewModel.checkPeriodOpen(data)) return@CoopPillButton
            val cashAcc = AutoJournalEngine.findAccountByRole(data.accounts, "CASH")
            val payableAcc = AutoJournalEngine.findAccountByRole(data.accounts, "SHU_PAYABLE")
            val amt = parseNonNegativeLongOrNull(payStr)
            val cleanDate = payDateStr.trim()
            if (amt == null || amt !in 1L..remaining) {
              payErr = if (isId) "Nominal harus antara Rp 1 s/d ${formatIdr(remaining)}." else "Payout must be between Rp 1 and ${formatIdr(remaining)}."
              return@CoopPillButton
            }
            if (!isValidIsoDate(cleanDate)) {
              payErr = if (isId) "Format tanggal harus yyyy-MM-dd." else "Payment date must use yyyy-MM-dd format."
              return@CoopPillButton
            }
            if (amt > data.statements.cashBalance) {
              payErr = if (isId) "Saldo kas (${formatIdr(data.statements.cashBalance)}) tidak mencukupi." else "Cash balance (${formatIdr(data.statements.cashBalance)}) is insufficient."
              return@CoopPillButton
            }
            if (cashAcc == null || payableAcc == null || data.activePeriod == null) {
              payErr = if (isId) "Akun Kas atau Hutang SHU tidak ditemukan." else "Missing Cash or SHU Payable COA account."
              return@CoopPillButton
            }
            viewModel.runWrite(if (isId) "Pencairan SHU ${share.memberName} berhasil dicatat." else "SHU payout recorded for ${share.memberName}.") {
              viewModel.writes.payMemberShu(
                share = share,
                amount = amt,
                paymentDate = cleanDate,
                periodId = data.activePeriod.id,
                journalNo = viewModel.nextJournalNo("JU", data.journals),
                shuPayableAcc = payableAcc,
                cashAcc = cashAcc,
                actorRole = data.currentRole.name,
              )
            }
            payTarget = null
          },
          modifier = Modifier.fillMaxWidth(),
        )
      },
    ) {
      Text(if (isId) "Sisa Hak SHU: ${formatIdr(remaining)}" else "Remaining Payable: ${formatIdr(remaining)}")
      OutlinedTextField(
        value = payStr,
        onValueChange = { payStr = it; payErr = null },
        label = { Text(if (isId) "Nominal Pembayaran (IDR)" else "Payout Amount (IDR)") },
        isError = payErr != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = payDateStr,
        onValueChange = { payDateStr = it; payErr = null },
        label = { Text(if (isId) "Tanggal Bayar (yyyy-MM-dd)" else "Payment Date (yyyy-MM-dd)") },
        isError = !isValidIsoDate(payDateStr.trim()),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      InlineErrorText(payErr)
    }
  }
}
