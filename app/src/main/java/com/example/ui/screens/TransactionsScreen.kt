@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.core.isValidIsoDate
import com.example.core.parseLongInput
import com.example.core.parseNonNegativeLongOrNull
import com.example.core.todayIso
import com.example.data.model.Account
import com.example.data.model.CoopRole
import com.example.data.model.JournalLine
import com.example.data.model.Member
import com.example.domain.AutoJournalEngine
import com.example.domain.TxSubType
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.CoopCard
import com.example.ui.components.CoopPillButton
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineErrorText
import com.example.ui.components.MoneyText
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.SearchFilterField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalCoopStrings

@Composable
fun TransactionsScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canRecord = data.currentRole.canRecordTransactions()
  var mode by remember { mutableStateOf("GUIDED") } // GUIDED, MANUAL, OPENING
  val categories = listOf("REVENUE", "PURCHASE", "EXPENSE", "LOAN", "SAVINGS", "FIXED_ASSET", "EXTERNAL_FUNDING", "CASH_BANK_SHU")
  var selectedCat by remember { mutableStateOf("REVENUE") }
  val subTypes = remember(selectedCat) { TxSubType.byCategory(selectedCat) }
  var selectedSub by remember(selectedCat) { mutableStateOf(subTypes.first()) }

  val scopedUnits = remember(data.businessUnits, data.currentRole, data.assignedUnitIds) {
    val activeUnits = data.businessUnits.filter { it.status == "ACTIVE" }.ifEmpty { data.businessUnits }
    if (data.currentRole == CoopRole.UNIT_MANAGER && data.assignedUnitIds.isNotEmpty()) {
      activeUnits.filter { it.id in data.assignedUnitIds }.ifEmpty { activeUnits }
    } else {
      activeUnits
    }
  }
  var selectedUnit by remember(scopedUnits, data.selectedUnitId) {
    mutableStateOf(scopedUnits.firstOrNull { it.id == data.selectedUnitId } ?: scopedUnits.firstOrNull())
  }
  val activeMembers = remember(data.members) { data.members.filter { it.status == "ACTIVE" } }
  var selectedMember by remember(selectedCat) { mutableStateOf<Member?>(null) }
  var amountStr by remember { mutableStateOf("250000") }
  var txDate by remember { mutableStateOf(todayIso()) }
  var refNo by remember { mutableStateOf("") }
  var desc by remember { mutableStateOf("") }
  var showCoaOverride by remember { mutableStateOf(false) }
  var overrideDebit by remember(selectedSub) { mutableStateOf<Account?>(null) }
  var overrideCredit by remember(selectedSub) { mutableStateOf<Account?>(null) }
  var txQuery by remember { mutableStateOf("") }
  var historyCatFilter by remember { mutableStateOf("ALL") }

  // Manual multi-line state
  val manualLines = remember { mutableStateListOf<JournalLine>() }
  if (manualLines.isEmpty() && data.accounts.size >= 2) {
    manualLines.add(JournalLine(data.accounts[0].id, data.accounts[0].code, data.accounts[0].name, "", debit = 100_000L, credit = 0L))
    manualLines.add(JournalLine(data.accounts[1].id, data.accounts[1].code, data.accounts[1].name, "", debit = 0L, credit = 100_000L))
  }

  val amountStrict = parseNonNegativeLongOrNull(amountStr)
  val parsedAmount = amountStrict ?: 0L
  val dateValid = isValidIsoDate(txDate)
  val guidedPreview = remember(selectedSub, parsedAmount, selectedUnit, desc, data.accounts, data.statements.cashBalance, data.statements.inventoryBalance, overrideDebit, overrideCredit) {
    AutoJournalEngine.buildForSubType(
      subType = selectedSub,
      amount = parsedAmount,
      unitId = selectedUnit?.id.orEmpty(),
      memo = desc.ifBlank { selectedSub.label },
      accounts = data.accounts,
      currentCashBalance = data.statements.cashBalance,
      currentInventoryBalance = data.statements.inventoryBalance,
      overrideDebitAccountId = overrideDebit?.id,
      overrideCreditAccountId = overrideCredit?.id,
    )
  }

  val filteredTx = remember(data.transactions, txQuery, historyCatFilter) {
    val q = txQuery.trim().lowercase()
    data.transactions.filter { tx ->
      (historyCatFilter == "ALL" || tx.category == historyCatFilter) &&
        (q.isBlank() || tx.txNo.lowercase().contains(q) || tx.description.lowercase().contains(q) || tx.category.lowercase().contains(q) || tx.subType.lowercase().contains(q))
    }
  }

  LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp).testTag("transactions_list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (!canRecord) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(s.txScreenTitle, s.txScreenSubtitle)
    }
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = mode == "GUIDED", onClick = { mode = "GUIDED" }, label = { Text(if (isId) "Terpandu A–H" else "Guided A–H") }, modifier = Modifier.testTag("tx_mode_guided"))
        FilterChip(selected = mode == "MANUAL", onClick = { mode = "MANUAL" }, label = { Text(if (isId) "Jurnal Manual" else "Manual (I)") }, modifier = Modifier.testTag("tx_mode_manual"))
        FilterChip(selected = mode == "OPENING", onClick = { mode = "OPENING" }, label = { Text(if (isId) "Saldo Awal" else "Opening (J)") }, modifier = Modifier.testTag("tx_mode_opening"))
      }
    }

    if (mode == "GUIDED") {
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(categories) { cat ->
            FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat) })
          }
        }
      }
      item {
        CoopCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DropdownSelector(
              label = if (isId) "Jenis Transaksi" else "Transaction Type",
              selectedLabel = selectedSub.label,
              options = subTypes,
              optionLabel = { it.label },
              onSelect = { selectedSub = it },
            )
            if (scopedUnits.isNotEmpty()) {
              DropdownSelector(
                label = if (isId) "Unit Usaha" else "Business Unit",
                selectedLabel = selectedUnit?.let { "${it.code} ${it.name}" } ?: (if (isId) "Kantor Pusat" else "Head Office"),
                options = scopedUnits,
                optionLabel = { "${it.code} - ${it.name}" },
                onSelect = { selectedUnit = it },
              )
            }
            if (selectedCat in listOf("REVENUE", "LOAN", "SAVINGS") && activeMembers.isNotEmpty()) {
              val memberOpts: List<Member?> = listOf(null) + activeMembers
              DropdownSelector(
                label = if (isId) "Terkait Anggota (Opsional, untuk Jasa Usaha SHU)" else "Link Member (Optional, for SHU patronage)",
                selectedLabel = selectedMember?.let { "${it.memberNo} - ${it.fullName}" }
                  ?: (if (isId) "Umum / Bukan Anggota" else "General / Non-Member"),
                options = memberOpts,
                optionLabel = { m ->
                  if (m == null) (if (isId) "Umum / Bukan Anggota" else "General / Non-Member")
                  else "${m.memberNo} - ${m.fullName}"
                },
                onSelect = { selectedMember = it },
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                amountStr,
                { amountStr = it },
                label = { Text(if (isId) "Nominal (IDR)" else "Amount (IDR)") },
                isError = amountStrict == null || parsedAmount <= 0L,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag("tx_amount_input"),
                singleLine = true,
              )
              OutlinedTextField(
                txDate,
                { txDate = it },
                label = { Text(if (isId) "Tanggal (yyyy-MM-dd)" else "Date (yyyy-MM-dd)") },
                isError = !dateValid,
                modifier = Modifier.weight(1f),
                singleLine = true,
              )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              val presets = listOf("50rb" to "50000", "100rb" to "100000", "500rb" to "500000", "1jt" to "1000000", "5jt" to "5000000")
              items(presets) { (label, raw) ->
                SuggestionChip(onClick = { amountStr = raw }, label = { Text(label) })
              }
            }
            OutlinedTextField(refNo, { refNo = it }, label = { Text(if (isId) "No. Referensi / Faktur" else "Reference / Invoice No.") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(desc, { desc = it }, label = { Text(if (isId) "Uraian Transaksi" else "Description") }, modifier = Modifier.fillMaxWidth().testTag("tx_description_input"))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(onClick = { showCoaOverride = !showCoaOverride }) {
                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                  if (showCoaOverride) (if (isId) "Tutup Ubah Akun" else "Hide Custom Mapping")
                  else (if (isId) "Ubah Akun COA" else "Customize COA")
                )
              }
              if (overrideDebit != null || overrideCredit != null) {
                TextButton(onClick = { overrideDebit = null; overrideCredit = null }) {
                  Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.size(4.dp))
                  Text(if (isId) "Reset Akun" else "Reset Overrides")
                }
              }
            }

            AnimatedVisibility(visible = showCoaOverride && data.accounts.isNotEmpty()) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val activeAccs = data.accounts.filter { it.status == "ACTIVE" }
                val defaultD = overrideDebit ?: AutoJournalEngine.findAccountByRole(activeAccs, selectedSub.debitRole)
                val defaultC = overrideCredit ?: AutoJournalEngine.findAccountByRole(activeAccs, selectedSub.creditRole)
                DropdownSelector(
                  label = if (isId) "Akun Debit (Kustom)" else "Debit Account (Override)",
                  selectedLabel = defaultD?.let { "${it.code} ${it.name}" } ?: "Auto",
                  options = activeAccs,
                  optionLabel = { "${it.code} - ${it.name}" },
                  onSelect = { overrideDebit = it },
                )
                DropdownSelector(
                  label = if (isId) "Akun Kredit (Kustom)" else "Credit Account (Override)",
                  selectedLabel = defaultC?.let { "${it.code} ${it.name}" } ?: "Auto",
                  options = activeAccs,
                  optionLabel = { "${it.code} - ${it.name}" },
                  onSelect = { overrideCredit = it },
                )
              }
            }

            // Live Journal Preview
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = MaterialTheme.shapes.small,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (isId) "Pratinjau Jurnal Otomatis" else "Live Auto-Journal Preview", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (!dateValid) {
                  InlineErrorText(if (isId) "Masukkan tanggal kalender valid (yyyy-MM-dd)." else "Enter a valid calendar date in yyyy-MM-dd format.")
                } else if (guidedPreview.isValid) {
                  guidedPreview.lines.forEach { line ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("${line.accountCode} ${line.accountName}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                      Text(
                        if (line.debit > 0) "D ${formatIdr(line.debit)}" else "K ${formatIdr(line.credit)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (line.debit > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                      )
                    }
                  }
                } else {
                  InlineErrorText(guidedPreview.errorMessage ?: (if (isId) "Transaksi tidak valid" else "Invalid transaction"))
                }
              }
            }

            CoopPillButton(
              text = if (isId) "Simpan Transaksi" else "Save Transaction",
              icon = Icons.Filled.PostAdd,
              enabled = canRecord && dateValid && guidedPreview.isValid,
              onClick = {
                if (!viewModel.checkPeriodOpen(data)) return@CoopPillButton
                viewModel.runWrite(if (isId) "Transaksi & jurnal berhasil dicatat." else "Transaction & journal posted.") {
                  viewModel.writes.postAtomicTransactionAndJournal(
                    coopId = coop.id,
                    staffUids = coop.staffUids,
                    actorRole = data.currentRole.name,
                    txCategory = selectedCat,
                    txSubType = selectedSub.name,
                    txDate = txDate.trim(),
                    periodId = data.activePeriod!!.id,
                    unitId = selectedUnit?.id.orEmpty(),
                    memberId = selectedMember?.id.orEmpty(),
                    amount = parsedAmount,
                    referenceNo = refNo.trim(),
                    description = desc.trim().ifBlank { selectedSub.label },
                    journalType = "JU",
                    journalNo = viewModel.nextJournalNo("JU", data.journals),
                    lines = guidedPreview.lines,
                  )
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("post_transaction_button"),
            )
          }
        }
      }
    } else {
      val jType = if (mode == "OPENING") "SA" else "JU"
      val validation = AutoJournalEngine.validateManualLines(manualLines.toList())
      item {
        CoopCard {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              if (mode == "OPENING") (if (isId) "Entri Saldo Awal (SA)" else "Opening Balance Entry (SA)")
              else (if (isId) "Jurnal Manual Multi-Baris (JU)" else "Manual Multi-Line Journal (JU)"),
              style = MaterialTheme.typography.titleSmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(txDate, { txDate = it }, label = { Text(if (isId) "Tanggal (yyyy-MM-dd)" else "Date (yyyy-MM-dd)") }, isError = !dateValid, modifier = Modifier.weight(1f), singleLine = true)
              OutlinedTextField(refNo, { refNo = it }, label = { Text(if (isId) "No. Referensi" else "Reference No.") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            OutlinedTextField(desc, { desc = it }, label = { Text(if (isId) "Keterangan Jurnal" else "Journal Description") }, modifier = Modifier.fillMaxWidth())
            val activeAccs = data.accounts.filter { it.status == "ACTIVE" }.ifEmpty { data.accounts }
            manualLines.forEachIndexed { idx, line ->
              val acc = activeAccs.firstOrNull { it.id == line.accountId } ?: activeAccs.firstOrNull()
              if (acc != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  DropdownSelector(
                    label = "${if (isId) "Baris" else "Line"} ${idx + 1} COA",
                    selectedLabel = "${acc.code} ${acc.name}",
                    options = activeAccs,
                    optionLabel = { "${it.code} - ${it.name}" },
                    onSelect = { chosen ->
                      manualLines[idx] = line.copy(accountId = chosen.id, accountCode = chosen.code, accountName = chosen.name)
                    },
                    modifier = Modifier.weight(1.3f),
                  )
                  OutlinedTextField(
                    value = if (line.debit == 0L) "" else line.debit.toString(),
                    onValueChange = { manualLines[idx] = line.copy(debit = parseLongInput(it).coerceAtLeast(0L), credit = 0L) },
                    label = { Text("Debit") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.75f),
                    singleLine = true,
                  )
                  OutlinedTextField(
                    value = if (line.credit == 0L) "" else line.credit.toString(),
                    onValueChange = { manualLines[idx] = line.copy(credit = parseLongInput(it).coerceAtLeast(0L), debit = 0L) },
                    label = { Text(if (isId) "Kredit" else "Credit") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.75f),
                    singleLine = true,
                  )
                  if (manualLines.size > 2) {
                    IconButton(onClick = { manualLines.removeAt(idx) }) {
                      Icon(Icons.Filled.Close, contentDescription = s.deleteLabel, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  activeAccs.firstOrNull()?.let { first ->
                    manualLines.add(JournalLine(first.id, first.code, first.name, "", 0L, 0L))
                  }
                },
                enabled = manualLines.size < 30,
              ) { Text(if (isId) "+ Baris" else "+ Line") }
              if (manualLines.size > 2) {
                OutlinedButton(onClick = { manualLines.removeAt(manualLines.lastIndex) }) { Text(if (isId) "- Baris" else "- Line") }
              }
            }
            if (!dateValid) {
              InlineErrorText(if (isId) "Masukkan tanggal valid berformat yyyy-MM-dd." else "Enter a valid date in yyyy-MM-dd format.")
            } else if (validation.isValid) {
              Text(
                "${if (isId) "Seimbang:" else "Balanced:"} ${formatIdr(validation.totalDebit)} == ${formatIdr(validation.totalCredit)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
              )
            } else {
              InlineErrorText(validation.errorMessage ?: (if (isId) "Baris jurnal belum valid" else "Invalid lines"))
            }
            CoopPillButton(
              text = if (isId) "Posting Entri $jType Seimbang" else "Post Balanced $jType Entry",
              icon = Icons.Filled.PostAdd,
              enabled = canRecord && dateValid && validation.isValid,
              onClick = {
                if (!viewModel.checkPeriodOpen(data)) return@CoopPillButton
                viewModel.runWrite(if (isId) "Entri jurnal $jType berhasil diposting." else "Posted $jType journal entry.") {
                  viewModel.writes.postAtomicTransactionAndJournal(
                    coopId = coop.id,
                    staffUids = coop.staffUids,
                    actorRole = data.currentRole.name,
                    txCategory = if (mode == "OPENING") "OPENING_BALANCE" else "MANUAL_JOURNAL",
                    txSubType = jType,
                    txDate = txDate.trim(),
                    periodId = data.activePeriod!!.id,
                    unitId = selectedUnit?.id.orEmpty(),
                    memberId = "",
                    amount = validation.totalDebit,
                    referenceNo = refNo.trim(),
                    description = desc.trim().ifBlank { if (mode == "OPENING") "Opening Balances" else "Manual Entry" },
                    journalType = jType,
                    journalNo = viewModel.nextJournalNo(jType, data.journals),
                    lines = validation.lines,
                  )
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("post_manual_journal_button"),
            )
          }
        }
      }
    }

    item { SectionHeader(if (isId) "Riwayat Transaksi (${data.transactions.size})" else "Recent Transactions (${data.transactions.size})") }
    if (data.transactions.isNotEmpty()) {
      item {
        SearchFilterField(
          query = txQuery,
          onQueryChange = { txQuery = it },
          placeholder = if (isId) "Cari nomor, kategori, atau keterangan" else "Search number, category, or memo",
        )
      }
      item {
        val historyFilters = listOf("ALL", "REVENUE", "PURCHASE", "EXPENSE", "LOAN", "SAVINGS", "FIXED_ASSET")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(historyFilters) { cat ->
            FilterChip(
              selected = historyCatFilter == cat,
              onClick = { historyCatFilter = cat },
              label = { Text(if (cat == "ALL" && isId) "Semua" else cat) },
              modifier = Modifier.testTag("tx_history_filter_$cat"),
            )
          }
        }
      }
    }
    if (filteredTx.isEmpty()) {
      val hasFilter = txQuery.isNotBlank() || historyCatFilter != "ALL"
      item {
        EmptyStateCard(
          icon = Icons.Filled.PostAdd,
          title = if (data.transactions.isEmpty()) (if (isId) "Belum Ada Transaksi" else "No Transactions") else (if (isId) "Transaksi Tidak Ditemukan" else "No Matching Transactions"),
          description = if (isId) "Catat pemasukan atau pengeluaran menggunakan form di atas." else "Post a Guided, Manual, or Opening Balance entry above.",
          actionLabel = if (hasFilter) s.clearFiltersLabel else null,
          onAction = if (hasFilter) { { txQuery = ""; historyCatFilter = "ALL" } } else null,
        )
      }
    } else {
      items(filteredTx.take(20), key = { it.id }) { tx ->
        val memberLabel = if (tx.memberId.isNotBlank()) {
          data.members.firstOrNull { it.id == tx.memberId }?.fullName
        } else null
        CoopCard {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text("${tx.txNo} • ${tx.category}", style = MaterialTheme.typography.labelLarge)
              Text(
                "${formatDateId(tx.txDate)} • ${tx.description}${if (memberLabel != null) " ($memberLabel)" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              MoneyText(tx.amount)
              Spacer(Modifier.height(2.dp))
              StatusChip(tx.subType, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }
}
