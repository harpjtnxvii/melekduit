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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.currentMonthIso
import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.core.parseNonNegativeLongOrNull
import com.example.core.todayIso
import com.example.data.model.FixedAsset
import com.example.data.model.JournalLine
import com.example.data.model.ReconciliationRecord
import com.example.domain.AutoJournalEngine
import com.example.domain.DepreciationAndShuEngine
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
import com.example.ui.theme.LocalCoopStrings
import kotlin.math.abs

@Composable
fun ReconciliationScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canAdjust = data.currentRole.canManageAccounting()
  var tab by remember { mutableIntStateOf(0) }
  val reconTypes = listOf("CASH", "BANK", "STOCK_OPNAME", "ADJUSTMENT")
  val tabLabels = if (isId) {
    listOf("Hitung Kas", "Rekon Bank", "Stok Opname", "Penyesuaian")
  } else {
    listOf("Cash Count", "Bank Recon", "Stock Opname", "Adjustments")
  }

  val bankAccounts = remember(data.bankAccounts) { data.bankAccounts.filter { !it.cashAccount && it.status == "ACTIVE" } }
  var selectedBank by remember(bankAccounts) { mutableStateOf(bankAccounts.firstOrNull()) }

  val selectedBankLedgerBalance = remember(selectedBank?.id, data.trialBalance, data.statements.bankBalance) {
    val linkedId = selectedBank?.linkedAccountId.orEmpty()
    if (linkedId.isNotBlank()) {
      data.trialBalance.firstOrNull { it.account.id == linkedId }?.netBalance ?: 0L
    } else {
      data.statements.bankBalance
    }
  }
  val bookBalance = when (tab) {
    0 -> data.statements.cashBalance
    1 -> selectedBankLedgerBalance
    2 -> data.statements.inventoryBalance
    else -> 0L
  }
  var actualStr by remember(tab, selectedBank?.id, bookBalance) {
    mutableStateOf(if (tab < 3) bookBalance.toString() else "0")
  }
  var notes by remember { mutableStateOf("") }
  var officer by remember { mutableStateOf(data.userProfile?.displayName ?: "Treasurer") }
  var adjAmountStr by remember { mutableStateOf("50000") }
  var debitAcc by remember(data.accounts) { mutableStateOf(AutoJournalEngine.findAccountByRole(data.accounts, "OPEX") ?: data.accounts.firstOrNull()) }
  var creditAcc by remember(data.accounts) { mutableStateOf(AutoJournalEngine.findAccountByRole(data.accounts, "ACCRUED_EXP") ?: data.accounts.lastOrNull()) }
  var formError by remember(tab) { mutableStateOf<String?>(null) }

  val parsedActual = parseNonNegativeLongOrNull(actualStr)
  val actualBalance = parsedActual ?: 0L
  val difference = actualBalance - bookBalance
  val parsedAdjAmt = parseNonNegativeLongOrNull(adjAmountStr)

  Column(modifier = modifier.fillMaxSize()) {
    SecondaryScrollableTabRow(selectedTabIndex = tab) {
      tabLabels.forEachIndexed { idx, label -> Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label) }) }
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (!canAdjust) {
        item { RoleReadOnlyBanner(data.currentRole.label) }
      }
      item {
        CoopAccentContainer {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(
              tabLabels[tab],
              if (isId) "Cocokkan buku besar vs fisik/rekening koran & buat AJ jika ada selisih" else "Reconcile book vs. physical/statement & post AJ if needed",
            )
            if (tab == 1 && bankAccounts.isNotEmpty()) {
              DropdownSelector(
                label = if (isId) "Rekening Bank" else "Bank Account",
                selectedLabel = selectedBank?.let { "${it.bankName} (${it.accountNumber})" } ?: (if (isId) "Pilih Bank" else "Select Bank"),
                options = bankAccounts,
                optionLabel = { "${it.bankName} - ${it.accountNumber}" },
                onSelect = { selectedBank = it },
              )
            }
            if (tab < 3) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isId) "Saldo Buku Besar:" else "Ledger Book Balance:", style = MaterialTheme.typography.bodyMedium)
                MoneyText(bookBalance)
              }
              OutlinedTextField(
                value = actualStr,
                onValueChange = { actualStr = it; formError = null },
                label = {
                  Text(
                    if (tab == 1) (if (isId) "Saldo Rekening Koran (IDR)" else "Bank Statement Balance (IDR)")
                    else (if (isId) "Nilai Hitung Fisik (IDR)" else "Physical Count Value (IDR)"),
                  )
                },
                isError = parsedActual == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("recon_actual_input"),
                singleLine = true,
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isId) "Selisih (Aktual - Buku):" else "Variance (Actual - Book):", style = MaterialTheme.typography.bodyMedium)
                MoneyText(
                  difference,
                  color = if (difference == 0L) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                )
              }
            } else {
              if (debitAcc != null && creditAcc != null) {
                DropdownSelector(if (isId) "Akun Debit" else "Debit Account", "${debitAcc!!.code} ${debitAcc!!.name}", data.accounts, { "${it.code} - ${it.name}" }, { debitAcc = it; formError = null })
                DropdownSelector(if (isId) "Akun Kredit" else "Credit Account", "${creditAcc!!.code} ${creditAcc!!.name}", data.accounts, { "${it.code} - ${it.name}" }, { creditAcc = it; formError = null })
              }
              OutlinedTextField(
                value = adjAmountStr,
                onValueChange = { adjAmountStr = it; formError = null },
                label = { Text(if (isId) "Nominal Penyesuaian (IDR)" else "Adjustment Amount (IDR)") },
                isError = parsedAdjAmt == null || parsedAdjAmt <= 0L,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
              )
            }
            OutlinedTextField(
              value = officer,
              onValueChange = { officer = it; formError = null },
              label = { Text(if (isId) "Petugas Pemeriksa *" else "Verifying Officer *") },
              isError = officer.trim().length < 2,
              modifier = Modifier.fillMaxWidth(),
              singleLine = true,
            )
            OutlinedTextField(
              value = notes,
              onValueChange = { notes = it },
              label = { Text(if (isId) "Temuan / Catatan" else "Findings / Notes") },
              modifier = Modifier.fillMaxWidth(),
            )
            InlineErrorText(formError)

            CoopPillButton(
              text = if (tab < 3 && difference == 0L) {
                if (isId) "Konfirmasi Sesuai (Nihil Selisih)" else "Confirm Reconciled (No Variance)"
              } else {
                if (isId) "Simpan & Posting Penyesuaian (AJ)" else "Save & Post Adjustment (AJ)"
              },
              icon = Icons.Filled.FactCheck,
              enabled = canAdjust,
              modifier = Modifier.fillMaxWidth().testTag("save_reconciliation_button"),
              onClick = {
                if (!viewModel.checkPeriodOpen(data)) return@CoopPillButton
                if (officer.trim().length < 2) {
                  formError = if (isId) "Nama petugas pemeriksa minimal 2 karakter." else "Verifying officer name must be at least 2 characters."
                  return@CoopPillButton
                }
                if (tab < 3 && parsedActual == null) {
                  formError = if (isId) "Masukkan angka saldo aktual yang valid (>= 0)." else "Enter a valid non-negative actual balance."
                  return@CoopPillButton
                }
                if (tab == 3) {
                  val adjAmt = parsedAdjAmt ?: 0L
                  if (adjAmt <= 0L || debitAcc == null || creditAcc == null || debitAcc!!.id == creditAcc!!.id) {
                    formError = if (isId) "Penyesuaian membutuhkan akun Debit & Kredit berbeda serta nominal > Rp 0." else "Adjustment requires distinct Debit & Credit accounts and amount > Rp 0."
                    return@CoopPillButton
                  }
                }
                val rType = reconTypes[tab]
                val lines = mutableListOf<JournalLine>()
                val targetRole = when (tab) {
                  0 -> "CASH"
                  1 -> "BANK"
                  2 -> "INVENTORY"
                  else -> ""
                }
                val resolvedAccountId = when {
                  tab == 1 && selectedBank != null && selectedBank!!.linkedAccountId.isNotBlank() -> selectedBank!!.linkedAccountId
                  tab < 3 -> AutoJournalEngine.findAccountByRole(data.accounts, targetRole)?.id ?: "acc_1101"
                  else -> debitAcc?.id ?: data.accounts.firstOrNull()?.id ?: "acc_5201"
                }
                if (tab < 3 && difference != 0L) {
                  val targetAcc = data.accounts.firstOrNull { it.id == resolvedAccountId }
                    ?: AutoJournalEngine.findAccountByRole(data.accounts, targetRole)
                  val counterAcc = if (difference > 0L) AutoJournalEngine.findAccountByRole(data.accounts, "OTHER_REV") else AutoJournalEngine.findAccountByRole(data.accounts, "LOSS_EXPENSE")
                  if (targetAcc == null || counterAcc == null || targetAcc.id == counterAcc.id) {
                    formError = if (isId) "Akun COA lawan selisih tidak ditemukan atau sama." else "Missing distinct COA accounts to post the variance adjustment."
                    return@CoopPillButton
                  }
                  val amt = abs(difference)
                  if (difference > 0L) {
                    lines += JournalLine(targetAcc.id, targetAcc.code, targetAcc.name, data.selectedUnitId, debit = amt, credit = 0L, memo = "$rType Overage")
                    lines += JournalLine(counterAcc.id, counterAcc.code, counterAcc.name, data.selectedUnitId, debit = 0L, credit = amt, memo = "$rType Overage")
                  } else {
                    lines += JournalLine(counterAcc.id, counterAcc.code, counterAcc.name, data.selectedUnitId, debit = amt, credit = 0L, memo = "$rType Shortage")
                    lines += JournalLine(targetAcc.id, targetAcc.code, targetAcc.name, data.selectedUnitId, debit = 0L, credit = amt, memo = "$rType Shortage")
                  }
                } else if (tab == 3 && debitAcc != null && creditAcc != null && debitAcc!!.id != creditAcc!!.id) {
                  val amt = parsedAdjAmt ?: 0L
                  lines += JournalLine(debitAcc!!.id, debitAcc!!.code, debitAcc!!.name, data.selectedUnitId, debit = amt, credit = 0L, memo = notes.ifBlank { "Period Adjustment" })
                  lines += JournalLine(creditAcc!!.id, creditAcc!!.code, creditAcc!!.name, data.selectedUnitId, debit = 0L, credit = amt, memo = notes.ifBlank { "Period Adjustment" })
                }
                val rec = ReconciliationRecord(
                  coopId = coop.id,
                  staffUids = coop.staffUids,
                  reconType = rType,
                  reconDate = todayIso(),
                  unitId = data.selectedUnitId,
                  accountId = resolvedAccountId,
                  bankAccountId = if (tab == 1) selectedBank?.id.orEmpty() else "",
                  bookBalance = bookBalance,
                  physicalOrStatementBalance = if (tab < 3) actualBalance else (parsedAdjAmt ?: 0L),
                  difference = if (tab < 3) difference else 0L,
                  officerName = officer.trim(),
                  notes = notes.trim(),
                )
                viewModel.runWrite(if (isId) "Catatan ${tabLabels[tab]} berhasil disimpan." else "Saved ${tabLabels[tab]} record.") {
                  viewModel.writes.saveReconciliationWithAdjustment(
                    recon = rec,
                    periodId = data.activePeriod!!.id,
                    journalNo = viewModel.nextJournalNo("AJ", data.journals),
                    lines = lines,
                    actorRole = data.currentRole.name,
                  )
                }
              },
            )
          }
        }
      }
      item { SectionHeader(if (isId) "Riwayat Rekonsiliasi (${data.reconciliations.size})" else "Reconciliation History (${data.reconciliations.size})") }
      if (data.reconciliations.isEmpty()) {
        item {
          EmptyStateCard(
            Icons.Filled.FactCheck,
            if (isId) "Belum Ada Rekonsiliasi" else "No Reconciliations Yet",
            if (isId) "Konfirmasi hitung kas, rekening koran, atau stok opname di atas." else "Confirm cash counts, bank statements, or stock opnames above.",
          )
        }
      } else {
        items(data.reconciliations.take(15), key = { it.id }) { rec ->
          CoopCard {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${rec.reconType} • ${formatDateId(rec.reconDate)}", style = MaterialTheme.typography.titleSmall)
                Text(
                  "${rec.officerName}: ${rec.notes.ifBlank { if (isId) "Tanpa catatan" else "No notes" }}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              MoneyText(rec.difference, color = if (rec.difference == 0L) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
            }
          }
        }
      }
      item { Spacer(Modifier.height(20.dp)) }
    }
  }
}

@Composable
fun FixedAssetsScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canEdit = data.currentRole.canManageAccounting()
  var showAdd by remember { mutableStateOf(false) }
  var disposeTarget by remember { mutableStateOf<FixedAsset?>(null) }
  var confirmDepMonth by remember { mutableStateOf<String?>(null) }
  val currentMonth = currentMonthIso()

  val totalCost = data.fixedAssets.filter { it.status == "ACTIVE" }.sumOf { it.acquisitionCost }
  val totalAccum = data.fixedAssets.filter { it.status == "ACTIVE" }.sumOf { it.accumulatedDep }
  val totalBook = (totalCost - totalAccum).coerceAtLeast(0L)
  val eligibleDepAssets = remember(data.fixedAssets, currentMonth) {
    data.fixedAssets.filter { !it.isLand && it.status == "ACTIVE" && it.lastDepMonth != currentMonth }
  }

  LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!canEdit) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(
        s.fixedAssetsTitle,
        if (isId) "Harga Perolehan ${formatIdr(totalCost)} • Nilai Buku ${formatIdr(totalBook)}" else "Cost ${formatIdr(totalCost)} • Net Book ${formatIdr(totalBook)}",
        action = {
          if (canEdit) {
            OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_asset_button")) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(if (isId) "Tambah Aset" else "Add Asset")
            }
          }
        },
      )
    }
    item {
      CoopPillButton(
        text = if (isId) "Jalankan Penyusutan Garis Lurus ($currentMonth)" else "Run Straight-Line Depreciation ($currentMonth)",
        icon = Icons.Filled.Calculate,
        enabled = canEdit && eligibleDepAssets.isNotEmpty(),
        onClick = { confirmDepMonth = currentMonth },
        modifier = Modifier.fillMaxWidth().testTag("run_depreciation_button"),
      )
    }
    if (data.fixedAssets.isEmpty()) {
      item {
        EmptyStateCard(
          Icons.Filled.Business,
          if (isId) "Belum Ada Aset Tetap" else "No Fixed Assets Registered",
          if (isId) "Catat tanah, bangunan, kendaraan, atau peralatan koperasi untuk memantau nilai buku dan penyusutan bulanan."
          else "Register cooperative land, buildings, vehicles, or equipment to track book value and monthly depreciation.",
          actionLabel = if (canEdit) (if (isId) "Daftar Aset Tetap" else "Register Fixed Asset") else null,
          onAction = if (canEdit) { { showAdd = true } } else null,
        )
      }
    } else {
      items(data.fixedAssets, key = { it.id }) { asset ->
        val monthly = DepreciationAndShuEngine.computeMonthlyDepreciation(asset)
        CoopCard {
          Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${asset.assetCode} — ${asset.name}", style = MaterialTheme.typography.titleSmall)
                Text("${asset.category} • ${if (isId) "Perolehan" else "Acq"} ${formatDateId(asset.acquisitionDate)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              StatusChip(
                text = asset.status,
                containerColor = if (asset.status == "ACTIVE") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (asset.status == "ACTIVE") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${if (isId) "Harga" else "Cost"}: ${formatIdr(asset.acquisitionCost)}", style = MaterialTheme.typography.labelSmall)
              Text("${if (isId) "Akum" else "Accum"}: ${formatIdr(asset.accumulatedDep)}", style = MaterialTheme.typography.labelSmall)
              Text("${if (isId) "Buku" else "Book"}: ${formatIdr(asset.bookValue)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(
              if (asset.isLand) (if (isId) "Tanah tidak disusutkan" else "Land is non-depreciable")
              else "${if (isId) "Susut/bln" else "Monthly Dep"}: ${formatIdr(monthly)} • ${if (isId) "Terakhir" else "Last"}: ${asset.lastDepMonth.ifBlank { if (isId) "Belum pernah" else "Never" }}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canEdit && asset.status == "ACTIVE") {
              OutlinedButton(onClick = { disposeTarget = asset }) { Text(if (isId) "Lepas / Jual Aset" else "Dispose / Sell Asset") }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  confirmDepMonth?.let { month ->
    ConfirmActionDialog(
      title = if (isId) "Posting Penyusutan Bulan $month?" else "Post $month Depreciation?",
      message = if (isId) {
        "Menghitung dan memposting jurnal penyusutan (AJ) untuk ${eligibleDepAssets.size} aset aktif yang belum disusutkan bulan ini."
      } else {
        "Computes and posts AJ depreciation journal for ${eligibleDepAssets.size} active assets not yet depreciated this month."
      },
      confirmLabel = if (isId) "Jalankan" else "Run Posting",
      onConfirm = {
        confirmDepMonth = null
        viewModel.runMonthlyDepreciation(data, month)
      },
      onDismiss = { confirmDepMonth = null },
    )
  }

  if (showAdd) {
    var code by remember { mutableStateOf("FA-${(data.fixedAssets.size + 1).toString().padStart(3, '0')}") }
    var name by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("EQUIPMENT") }
    var costStr by remember { mutableStateOf("12000000") }
    var residualStr by remember { mutableStateOf("0") }
    var lifeStr by remember { mutableStateOf("60") }
    var submitted by remember { mutableStateOf(false) }

    val codeTrim = code.trim()
    val duplicateCode = data.fixedAssets.any { it.assetCode.equals(codeTrim, ignoreCase = true) }
    val costVal = parseNonNegativeLongOrNull(costStr)
    val residualVal = parseNonNegativeLongOrNull(residualStr)
    val lifeVal = if (cat == "LAND") 0 else lifeStr.trim().toIntOrNull()
    val valid = codeTrim.length >= 2 &&
      !duplicateCode &&
      name.trim().length >= 2 &&
      costVal != null && costVal > 0L &&
      residualVal != null && residualVal <= costVal &&
      (cat == "LAND" || (lifeVal != null && lifeVal in 1..1200))

    val monthlyEst = if (cat == "LAND" || costVal == null || residualVal == null || lifeVal == null || lifeVal <= 0) 0L
      else ((costVal - residualVal).coerceAtLeast(0L)) / lifeVal

    CoopModalSheet(
      title = if (isId) "Daftarkan Aset Tetap" else "Register Fixed Asset",
      subtitle = if (isId) "Penyusutan metode garis lurus otomatis" else "Automatic straight-line depreciation",
      onDismiss = { showAdd = false },
      footer = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              if (cat == "LAND") (if (isId) "Status Penyusutan" else "Depreciation")
              else (if (isId) "Estimasi Susut / Bulan" else "Est. Monthly Dep"),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (cat == "LAND") {
              Text(if (isId) "Tanah (Non-Susut)" else "Land (Non-Depreciable)", style = MaterialTheme.typography.titleSmall)
            } else {
              MoneyText(monthlyEst, style = MaterialTheme.typography.titleMedium)
            }
          }
          CoopPillButton(
            text = s.saveLabel,
            onClick = {
              submitted = true
              if (valid && costVal != null && residualVal != null) {
                val faAccId = AutoJournalEngine.findAccountByRole(
                  data.accounts,
                  if (cat == "LAND") "FIXED_ASSET_LAND" else "FIXED_ASSET",
                )?.id.orEmpty()
                val depExpId = if (cat == "LAND") "" else AutoJournalEngine.findAccountByRole(data.accounts, "DEP_EXPENSE")?.id.orEmpty()
                val accumId = if (cat == "LAND") "" else AutoJournalEngine.findAccountByRole(data.accounts, "ACCUM_DEP")?.id.orEmpty()
                val asset = FixedAsset(
                  coopId = coop.id,
                  staffUids = coop.staffUids,
                  assetCode = codeTrim,
                  name = name.trim(),
                  category = cat,
                  unitId = data.selectedUnitId,
                  acquisitionDate = todayIso(),
                  depreciationStartDate = todayIso(),
                  acquisitionCost = costVal,
                  residualValue = residualVal,
                  usefulLifeMonths = lifeVal ?: 0,
                  assetAccountId = faAccId,
                  depExpenseAccountId = depExpId,
                  accumDepAccountId = accumId,
                )
                viewModel.runWrite(if (isId) "Aset tetap ${asset.assetCode} ditambahkan." else "Fixed asset ${asset.assetCode} added.") { viewModel.writes.saveFixedAsset(asset, data.currentRole.name) }
                showAdd = false
              }
            },
          )
        }
      },
    ) {
      OutlinedTextField(
        value = code,
        onValueChange = { code = it },
        label = { Text(if (isId) "Kode Aset *" else "Asset Code *") },
        isError = submitted && (codeTrim.length < 2 || duplicateCode),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(if (isId) "Nama Aset *" else "Asset Name *") },
        isError = submitted && name.trim().length < 2,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      DropdownSelector(
        label = if (isId) "Kategori" else "Category",
        selectedLabel = cat,
        options = listOf("EQUIPMENT", "VEHICLE", "BUILDING", "WAREHOUSE", "MACHINERY", "REFRIGERATION", "LAND", "OTHER"),
        optionLabel = { it },
        onSelect = { cat = it },
      )
      OutlinedTextField(
        value = costStr,
        onValueChange = { costStr = it },
        label = { Text(if (isId) "Harga Perolehan (IDR) *" else "Acquisition Cost (IDR) *") },
        isError = submitted && (costVal == null || costVal <= 0L),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = residualStr,
          onValueChange = { residualStr = it },
          label = { Text(if (isId) "Nilai Residu" else "Residual") },
          isError = submitted && (residualVal == null || (costVal != null && residualVal > costVal)),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
          singleLine = true,
        )
        OutlinedTextField(
          value = lifeStr,
          onValueChange = { lifeStr = it },
          label = { Text(if (isId) "Umur (bln)" else "Life (mo)") },
          isError = submitted && cat != "LAND" && (lifeVal == null || lifeVal !in 1..1200),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          enabled = cat != "LAND",
          modifier = Modifier.weight(1f),
          singleLine = true,
        )
      }
      if (submitted && !valid) {
        InlineErrorText(
          when {
            duplicateCode -> if (isId) "Kode aset '$codeTrim' sudah terdaftar." else "Asset code '$codeTrim' already exists."
            else -> if (isId) "Lengkapi Kode/Nama (min 2), Harga > 0, Residu <= Harga, dan Umur 1–1200 bln." else "Provide valid Code/Name (>= 2), Cost > 0, Residual <= Cost, and Life 1–1200 mo."
          },
        )
      }
    }
  }

  disposeTarget?.let { asset ->
    var proceedsStr by remember { mutableStateOf(asset.bookValue.toString()) }
    var postJournal by remember { mutableStateOf(true) }
    var submitted by remember { mutableStateOf(false) }
    val parsedProceeds = parseNonNegativeLongOrNull(proceedsStr)
    val proceeds = parsedProceeds ?: 0L
    val gainLoss = DepreciationAndShuEngine.computeDisposalGainLoss(asset, proceeds)
    CoopModalSheet(
      title = if (isId) "Pelepasan ${asset.name}" else "Dispose ${asset.name}",
      subtitle = if (isId) "Nilai Buku Saat Ini: ${formatIdr(asset.bookValue)}" else "Current Book Value: ${formatIdr(asset.bookValue)}",
      onDismiss = { disposeTarget = null },
      footer = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              if (gainLoss >= 0) (if (isId) "Laba Pelepasan" else "Gain on Disposal")
              else (if (isId) "Rugi Pelepasan" else "Loss on Disposal"),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MoneyText(
              abs(gainLoss),
              color = if (gainLoss >= 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.titleMedium,
            )
          }
          CoopPillButton(
            text = if (isId) "Konfirmasi" else "Confirm Disposal",
            onClick = {
              submitted = true
              if (parsedProceeds == null) return@CoopPillButton
              if (postJournal && !viewModel.checkPeriodOpen(data)) return@CoopPillButton
              viewModel.disposeFixedAsset(data, asset, parsedProceeds, postJournal)
              disposeTarget = null
            },
          )
        }
      },
    ) {
      OutlinedTextField(
        value = proceedsStr,
        onValueChange = { proceedsStr = it },
        label = { Text(if (isId) "Hasil Penjualan (IDR)" else "Disposal Proceeds (IDR)") },
        supportingText = { Text(if (isId) "Isi 0 jika penghapusan/rusak" else "Enter 0 for write-off/scrap") },
        isError = submitted && parsedProceeds == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      if (submitted && parsedProceeds == null) {
        InlineErrorText(if (isId) "Masukkan angka hasil penjualan >= 0." else "Enter a valid non-negative disposal proceeds amount.")
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = postJournal, onCheckedChange = { postJournal = it })
        Text(if (isId) "Otomatis posting Jurnal Pelepasan (AJ)" else "Post AJ Disposal Journal automatically", style = MaterialTheme.typography.bodySmall)
      }
    }
  }
}
