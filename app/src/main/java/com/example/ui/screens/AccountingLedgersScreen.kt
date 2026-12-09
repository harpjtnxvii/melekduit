package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.core.todayIso
import com.example.domain.AccountingReportEngine
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CoopCard
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.SearchFilterField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalCoopStrings

@Composable
fun GeneralJournalScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canReverse = data.currentRole.canManageAccounting()
  var filterType by remember { mutableStateOf("ALL") }
  var query by remember { mutableStateOf("") }
  var reverseTarget by remember { mutableStateOf<com.example.data.model.JournalEntry?>(null) }

  val filtered = remember(data.journals, filterType, query) {
    val q = query.trim().lowercase()
    data.journals.filter { j ->
      (filterType == "ALL" || j.journalType == filterType) &&
        (q.isBlank() || j.journalNo.lowercase().contains(q) || j.description.lowercase().contains(q) || j.referenceNo.lowercase().contains(q))
    }
  }

  LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!canReverse) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(s.journalScreenTitle, s.journalScreenSubtitle)
    }
    item {
      SearchFilterField(
        query = query,
        onQueryChange = { query = it },
        placeholder = if (isId) "Cari nomor jurnal, uraian, atau referensi" else "Search journal no, description, or reference",
      )
    }
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("ALL", "JU", "AJ", "SA", "JK")) { t ->
          FilterChip(selected = filterType == t, onClick = { filterType = t }, label = { Text(t) })
        }
      }
    }
    if (filtered.isEmpty()) {
      item {
        EmptyStateCard(
          Icons.Filled.MenuBook,
          if (isId) "Belum Ada Entri Jurnal" else "No Journal Entries",
          if (isId) "Jurnal terbentuk otomatis saat Anda mencatat transaksi, simpanan, pinjaman, atau penyusutan."
          else "Journals appear automatically when you record transactions, savings, loans, or depreciation.",
        )
      }
    } else {
      items(filtered, key = { it.id }) { j ->
        CoopCard {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${j.journalNo} [${j.journalType}] • ${formatDateId(j.entryDate)}", style = MaterialTheme.typography.titleSmall)
                Text(j.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              StatusChip(
                text = j.status,
                containerColor = if (j.status == "POSTED") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                contentColor = if (j.status == "POSTED") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
              )
            }
            HorizontalDivider()
            j.lines.forEach { line ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${line.accountCode} ${line.accountName}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.3f))
                Text(if (line.debit > 0) "D ${formatIdr(line.debit)}" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(0.8f))
                Text(if (line.credit > 0) "C ${formatIdr(line.credit)}" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(0.8f))
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text(
                "${if (isId) "Total D/K" else "Total D/C"}: ${formatIdr(j.totalDebit)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
              )
              if (canReverse && j.status == "POSTED" && j.reversesJournalId.isBlank()) {
                OutlinedButton(
                  onClick = { reverseTarget = j },
                  modifier = Modifier.testTag("reverse_journal_${j.journalNo}"),
                ) {
                  Icon(Icons.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                  Text(if (isId) "Jurnal Balik" else "Reverse")
                }
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  reverseTarget?.let { target ->
    ConfirmActionDialog(
      title = if (isId) "Jurnal Balik ${target.journalNo}?" else "Reverse Journal ${target.journalNo}?",
      message = if (isId) {
        "Membuat jurnal pembalik otomatis dengan menukar posisi Debit dan Kredit tanpa menghapus jejak audit."
      } else {
        "Creates a contra-reversal entry swapping all Debit and Credit lines without deleting the audit trail."
      },
      confirmLabel = if (isId) "Posting Balik" else "Post Reversal",
      isDestructive = true,
      onConfirm = {
        if (viewModel.checkPeriodOpen(data)) {
          viewModel.runWrite(if (isId) "Jurnal ${target.journalNo} dibalik." else "Journal ${target.journalNo} reversed.") {
            viewModel.writes.reversePostedJournal(
              journal = target,
              reversalNo = viewModel.nextJournalNo(target.journalType, data.journals),
              reversalDate = todayIso(),
              actorRole = data.currentRole.name,
            )
          }
        }
        reverseTarget = null
      },
      onDismiss = { reverseTarget = null },
    )
  }
}

@Composable
fun GeneralLedgerScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var selectedAcc by remember(data.accounts) { mutableStateOf(data.accounts.firstOrNull()) }
  val unitFilter = data.selectedUnitId.ifBlank { null }
  val ledgerRows = remember(selectedAcc, data.journals, unitFilter) {
    val acc = selectedAcc
    if (acc == null) emptyList()
    else AccountingReportEngine.buildAccountLedger(acc, data.journals, unitFilter)
  }
  val totalDebit = ledgerRows.sumOf { it.debit }
  val totalCredit = ledgerRows.sumOf { it.credit }
  val endingBalance = ledgerRows.lastOrNull()?.runningBalance ?: 0L

  val csvExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
    val acc = selectedAcc
    if (uri != null && acc != null) {
      val csv = buildString {
        appendLine("Date,JournalNo,Type,Description,Debit,Credit,RunningBalance")
        ledgerRows.forEach { r ->
          appendLine("${r.entryDate},${r.journalNo},${r.journalType},\"${r.description.replace("\"", "'")}\",${r.debit},${r.credit},${r.runningBalance}")
        }
      }
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
          ?: error("Cannot open output stream")
      }.onSuccess {
        viewModel.showMessage(if (isId) "CSV buku besar akun ${acc.code} diekspor." else "Exported ledger CSV for ${acc.code}.")
      }.onFailure { err ->
        viewModel.showMessage(if (isId) "Gagal ekspor CSV: ${err.message}" else "CSV export failed: ${err.message}")
      }
    }
  }

  LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      SectionHeader(
        s.ledgerScreenTitle,
        s.ledgerScreenSubtitle,
        action = {
          if (selectedAcc != null) {
            OutlinedButton(
              onClick = { csvExporter.launch("ledger_${selectedAcc!!.code}.csv") },
              modifier = Modifier.testTag("export_ledger_csv_button"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("CSV")
            }
          }
        },
      )
    }
    if (data.accounts.isNotEmpty()) {
      item {
        DropdownSelector(
          label = if (isId) "Pilih Akun COA" else "Select COA Account",
          selectedLabel = selectedAcc?.let { "${it.code} - ${it.name}" } ?: "-",
          options = data.accounts,
          optionLabel = { "${it.code} - ${it.name}" },
          onSelect = { selectedAcc = it },
        )
      }
    }
    selectedAcc?.let { acc ->
      item {
        CoopCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
              Text("Total Debit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              MoneyText(totalDebit, color = MaterialTheme.colorScheme.primary)
            }
            Column {
              Text(if (isId) "Total Kredit" else "Total Credit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              MoneyText(totalCredit, color = MaterialTheme.colorScheme.secondary)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("${if (isId) "Akhir" else "Ending"} (${acc.normalBalance})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              MoneyText(endingBalance, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
    if (ledgerRows.isEmpty()) {
      item {
        EmptyStateCard(
          Icons.Filled.MenuBook,
          if (isId) "Belum Ada Posting Buku Besar" else "No Ledger Postings",
          if (isId) "Pilih akun yang memiliki baris jurnal terposting untuk melihat saldo berjalannya."
          else "Select an account with posted journal lines to inspect its running balance.",
        )
      }
    } else {
      itemsIndexed(ledgerRows, key = { idx, r -> "${r.journalNo}_${r.entryDate}_$idx" }) { _, r ->
        CoopCard {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${formatDateId(r.entryDate)} • ${r.journalNo} (${r.journalType})", style = MaterialTheme.typography.labelLarge)
              MoneyText(r.runningBalance, color = MaterialTheme.colorScheme.primary)
            }
            Text(r.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Text("Debit: ${formatIdr(r.debit)}", style = MaterialTheme.typography.labelSmall)
              Text("${if (isId) "Kredit" else "Credit"}: ${formatIdr(r.credit)}", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }
}

@Composable
fun TrialBalanceScreen(
  data: CoopWorkspaceData,
  modifier: Modifier = Modifier,
) {
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val rows = data.trialBalance
  var columnFilter by remember { mutableStateOf("ALL") } // ALL, ADJUSTED, ADJUSTMENTS
  val unadjD = rows.sumOf { it.unadjustedDebit }
  val unadjC = rows.sumOf { it.unadjustedCredit }
  val adjD = rows.sumOf { it.adjustedDebit }
  val adjC = rows.sumOf { it.adjustedCredit }
  val balanced = adjD == adjC

  val displayedRows = remember(rows, columnFilter) {
    if (columnFilter == "ADJUSTMENTS") rows.filter { it.adjustmentDebit > 0L || it.adjustmentCredit > 0L }
    else rows
  }

  LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      SectionHeader(
        s.trialBalanceTitle,
        "${rows.size} ${if (isId) "akun aktif" else "active accounts"} • ${data.activePeriod?.name ?: s.allPeriodsLabel}",
        action = {
          StatusChip(
            text = if (balanced) "D == C OK" else (if (isId) "Selisih" else "Out of Balance"),
            containerColor = if (balanced) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
            contentColor = if (balanced) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
          )
        },
      )
    }
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = columnFilter == "ALL",
            onClick = { columnFilter = "ALL" },
            label = { Text(if (isId) "Semua Kolom" else "All Columns") },
          )
        }
        item {
          FilterChip(
            selected = columnFilter == "ADJUSTMENTS",
            onClick = { columnFilter = "ADJUSTMENTS" },
            label = { Text(if (isId) "Hanya Penyesuaian" else "Adjustments Only") },
          )
        }
        item {
          FilterChip(
            selected = columnFilter == "ADJUSTED",
            onClick = { columnFilter = "ADJUSTED" },
            label = { Text(if (isId) "Saldo Akhir" else "Final Balances") },
          )
        }
      }
    }
    item {
      CoopCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(if (isId) "Ringkasan Total" else "Totals Summary", style = MaterialTheme.typography.titleSmall)
          Text(
            "${if (isId) "Sebelum Adj" else "Unadjusted"}: D ${formatIdr(unadjD)} | ${if (isId) "K" else "C"} ${formatIdr(unadjC)}",
            style = MaterialTheme.typography.bodySmall,
          )
          Text(
            "${if (isId) "Setelah Adj" else "Adjusted"}: D ${formatIdr(adjD)} | ${if (isId) "K" else "C"} ${formatIdr(adjC)}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
    if (displayedRows.isEmpty()) {
      item {
        EmptyStateCard(
          Icons.Filled.MenuBook,
          if (isId) "Neraca Saldo Kosong" else "Empty Trial Balance",
          if (isId) "Posting jurnal seimbang untuk mengisi Kertas Kerja Neraca Saldo." else "Post balanced journals to populate the Trial Balance Worksheet.",
        )
      }
    } else {
      items(displayedRows, key = { it.account.id }) { row ->
        CoopCard {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${row.account.code} — ${row.account.name}", style = MaterialTheme.typography.titleSmall)
            if (columnFilter != "ADJUSTED") {
              Text(
                "${if (isId) "Sblm Adj D/K" else "Unadj D/C"}: ${formatIdr(row.unadjustedDebit)} / ${formatIdr(row.unadjustedCredit)}",
                style = MaterialTheme.typography.labelSmall,
              )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              if (columnFilter != "ADJUSTED") {
                Text(
                  "${if (isId) "Adj D/K" else "Adj D/C"}: ${formatIdr(row.adjustmentDebit)} / ${formatIdr(row.adjustmentCredit)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                "${if (isId) "Akhir" else "Final"}: ${if (row.adjustedDebit > 0) "D ${formatIdr(row.adjustedDebit)}" else "${if (isId) "K" else "C"} ${formatIdr(row.adjustedCredit)}"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }
}
