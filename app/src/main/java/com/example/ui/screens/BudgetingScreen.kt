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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.currentYearInt
import com.example.core.formatIdr
import com.example.core.parseDoubleStrictOrNull
import com.example.core.parseNonNegativeLongOrNull
import com.example.data.model.BudgetItem
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.ConfirmActionDialog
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

@Composable
fun BudgetingScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canEdit = data.currentRole.canManageAccounting()
  var tab by remember { mutableIntStateOf(0) }
  // Consolidated from 4 redundant tabs into 3 focused operational tabs: RAPB Realization, Business Unit RAB, and Targets & Forecast
  val tabLabels = listOf(s.budgetTabRapb, s.budgetTabRab, s.budgetTabTargets)
  var showDialog by remember { mutableStateOf(false) }
  var editingItem by remember { mutableStateOf<BudgetItem?>(null) }
  var deleteTarget by remember { mutableStateOf<BudgetItem?>(null) }

  val filtered = remember(data.budgets, tab) {
    when (tab) {
      0 -> data.budgets.filter { it.kind == "RAPB" }
      1 -> data.budgets.filter { it.kind == "RAB" }
      else -> data.budgets.filter { it.kind == "TARGET" || it.kind == "PROJECTION" }
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    SecondaryTabRow(selectedTabIndex = tab) {
      tabLabels.forEachIndexed { idx, label -> Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label) }) }
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      if (!canEdit) {
        item { RoleReadOnlyBanner(data.currentRole.label) }
      }
      item {
        SectionHeader(
          tabLabels[tab],
          "${if (isId) "Tahun Buku" else "FY"} ${data.activePeriod?.year ?: currentYearInt()}",
          action = {
            if (canEdit) {
              OutlinedButton(onClick = { editingItem = null; showDialog = true }, modifier = Modifier.testTag("add_budget_button")) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(s.addLabel)
              }
            }
          },
        )
      }
      if (filtered.isEmpty()) {
        item {
          EmptyStateCard(
            Icons.Filled.Add,
            if (isId) "Belum Ada Data ${tabLabels[tab]}" else "No ${tabLabels[tab]} Entries",
            if (isId) "Tambahkan rencana anggaran untuk dibandingkan otomatis dengan realisasi buku besar."
            else "Add planning items to compare budget plans against actual ledger realization.",
            actionLabel = if (canEdit) "${s.addLabel} ${tabLabels[tab]}" else null,
            onAction = if (canEdit) { { editingItem = null; showDialog = true } } else null,
          )
        }
      } else {
        items(filtered, key = { it.id }) { item ->
          val actual = when {
            item.kind == "RAPB" && item.category == "REVENUE" -> data.statements.totalRevenue
            item.kind == "RAPB" && item.category == "EXPENSE" -> data.statements.cogs + data.statements.operatingExpenses + data.statements.cooperativeExpenses
            else -> 0L
          }
          val pct = if (item.plannedAmount > 0L && actual > 0L) (actual.toFloat() / item.plannedAmount.toFloat()).coerceIn(0f, 1.5f) else 0f
          CoopCard {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                  Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  if (item.kind == "TARGET" || item.kind == "PROJECTION") {
                    StatusChip(
                      text = if (item.kind == "PROJECTION") (if (isId) "PROYEKSI" else "FORECAST") else "TARGET",
                      containerColor = MaterialTheme.colorScheme.primaryContainer,
                      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
                MoneyText(item.plannedAmount)
              }
              if (item.kind == "RAB") {
                Text(
                  "${item.quantity} ${item.unitLabel} × ${formatIdr(item.unitPrice)} • ${if (isId) "Sumber" else "Source"}: ${item.fundingSource}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else if (item.kind == "PROJECTION" || item.growthRatePct > 0.0) {
                val projected = (item.plannedAmount * (1.0 + item.growthRatePct / 100.0)).toLong()
                Text(
                  if (isId) "Pertumbuhan ${item.growthRatePct}% -> Proyeksi Tahun Depan: ${formatIdr(projected)}"
                  else "Growth ${item.growthRatePct}% -> Next Year Projected: ${formatIdr(projected)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              } else if (item.kind == "RAPB") {
                LinearProgressIndicator(progress = { pct.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text(
                  if (isId) "Realisasi: ${formatIdr(actual)} (${String.format("%.1f%%", pct * 100f)}) • Selisih: ${formatIdr(actual - item.plannedAmount)}"
                  else "Actual: ${formatIdr(actual)} (${String.format("%.1f%%", pct * 100f)}) • Variance: ${formatIdr(actual - item.plannedAmount)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (item.notes.isNotBlank()) {
                Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (canEdit) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                  IconButton(onClick = { editingItem = item; showDialog = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = s.editLabel)
                  }
                  IconButton(onClick = { deleteTarget = item }) {
                    Icon(Icons.Filled.Delete, contentDescription = s.deleteLabel, tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
      item { Spacer(Modifier.height(20.dp)) }
    }
  }

  if (showDialog) {
    val activeKind = when (tab) {
      0 -> "RAPB"
      1 -> "RAB"
      else -> editingItem?.kind?.takeIf { it in listOf("TARGET", "PROJECTION") } ?: "TARGET"
    }
    val base = editingItem ?: BudgetItem(
      coopId = coop.id,
      staffUids = coop.staffUids,
      kind = activeKind,
      periodYear = data.activePeriod?.year ?: currentYearInt(),
      unitId = data.selectedUnitId,
    )
    var kindChoice by remember(base.id) { mutableStateOf(activeKind) }
    var title by remember(base.id) { mutableStateOf(base.title) }
    var category by remember(base.id) { mutableStateOf(base.category.ifBlank { "REVENUE" }) }
    var qtyStr by remember(base.id) { mutableStateOf(base.quantity.coerceAtLeast(1).toString()) }
    var unitLabel by remember(base.id) { mutableStateOf(base.unitLabel.ifBlank { "pcs" }) }
    var unitPriceStr by remember(base.id) { mutableStateOf((if (base.unitPrice > 0) base.unitPrice else 500_000L).toString()) }
    var plannedStr by remember(base.id) { mutableStateOf((if (base.plannedAmount > 0) base.plannedAmount else 10_000_000L).toString()) }
    var growthStr by remember(base.id) { mutableStateOf(base.growthRatePct.toString()) }
    var funding by remember(base.id) { mutableStateOf(base.fundingSource.ifBlank { if (isId) "Modal Koperasi" else "Cooperative Equity" }) }
    var notes by remember(base.id) { mutableStateOf(base.notes) }
    var submitted by remember(base.id) { mutableStateOf(false) }

    val parsedQty = qtyStr.trim().toIntOrNull()
    val parsedUp = parseNonNegativeLongOrNull(unitPriceStr)
    val parsedPlanned = parseNonNegativeLongOrNull(plannedStr)
    val parsedGrowth = if (kindChoice == "PROJECTION" || kindChoice == "TARGET") parseDoubleStrictOrNull(growthStr) else 0.0

    val qtyValid = parsedQty != null && parsedQty in 1..1_000_000
    val upValid = parsedUp != null && parsedUp > 0L
    val rabUnitValid = unitLabel.trim().isNotEmpty()
    val plannedAmount = if (kindChoice == "RAB") {
      if (qtyValid && upValid) parsedQty!!.toLong() * parsedUp!! else 0L
    } else {
      parsedPlanned ?: 0L
    }
    val growthValid = parsedGrowth != null && parsedGrowth in -100.0..1000.0
    val valid = title.trim().length >= 2 &&
      (if (kindChoice == "RAB") (qtyValid && upValid && rabUnitValid) else (parsedPlanned != null && parsedPlanned > 0L)) &&
      plannedAmount > 0L && growthValid

    CoopModalSheet(
      title = if (editingItem == null) "${s.addLabel} ${tabLabels[tab]}" else "${s.editLabel} ${tabLabels[tab]}",
      subtitle = "${if (isId) "Tahun Buku" else "FY"} ${data.activePeriod?.year ?: currentYearInt()}",
      onDismiss = { showDialog = false; editingItem = null },
      footer = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              if (isId) "Total Rencana Anggaran" else "Planned Total",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MoneyText(plannedAmount, style = MaterialTheme.typography.titleMedium)
          }
          CoopPillButton(
            text = s.saveLabel,
            onClick = {
              submitted = true
              if (valid) {
                val item = base.copy(
                  kind = kindChoice,
                  title = title.trim(),
                  category = category,
                  quantity = parsedQty ?: 1,
                  unitLabel = unitLabel.trim().ifBlank { "pcs" },
                  unitPrice = parsedUp ?: 0L,
                  plannedAmount = plannedAmount,
                  growthRatePct = parsedGrowth ?: 0.0,
                  fundingSource = funding.trim(),
                  notes = notes.trim(),
                )
                viewModel.runWrite(if (isId) "Anggaran disimpan." else "Budget item saved.") {
                  viewModel.writes.saveBudgetItem(item, data.currentRole.name)
                }
                showDialog = false; editingItem = null
              }
            },
          )
        }
      },
    ) {
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text(if (isId) "Judul *" else "Title *") },
        isError = submitted && title.trim().length < 2,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      if (tab == 2) {
        DropdownSelector(
          label = if (isId) "Jenis Perencanaan" else "Plan Type",
          selectedLabel = kindChoice,
          options = listOf("TARGET", "PROJECTION"),
          optionLabel = { it },
          onSelect = { kindChoice = it },
        )
      }
      if (kindChoice == "RAPB") {
        DropdownSelector(if (isId) "Kategori" else "Category", category, listOf("REVENUE", "EXPENSE"), { it }, { category = it })
      }
      if (kindChoice == "RAB") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = qtyStr,
            onValueChange = { qtyStr = it },
            label = { Text(if (isId) "Jml" else "Qty") },
            isError = submitted && !qtyValid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(0.8f),
            singleLine = true,
          )
          OutlinedTextField(
            value = unitLabel,
            onValueChange = { unitLabel = it },
            label = { Text(if (isId) "Satuan" else "Unit") },
            isError = submitted && !rabUnitValid,
            modifier = Modifier.weight(0.8f),
            singleLine = true,
          )
          OutlinedTextField(
            value = unitPriceStr,
            onValueChange = { unitPriceStr = it },
            label = { Text(if (isId) "Harga Satuan" else "Unit Price") },
            isError = submitted && !upValid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1.2f),
            singleLine = true,
          )
        }
        OutlinedTextField(
          value = funding,
          onValueChange = { funding = it },
          label = { Text(if (isId) "Sumber Dana" else "Funding Source") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      } else {
        OutlinedTextField(
          value = plannedStr,
          onValueChange = { plannedStr = it },
          label = { Text(if (isId) "Nominal Rencana (IDR) *" else "Planned Amount (IDR) *") },
          isError = submitted && (parsedPlanned == null || parsedPlanned <= 0L),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (kindChoice == "PROJECTION" || kindChoice == "TARGET") {
        OutlinedTextField(
          value = growthStr,
          onValueChange = { growthStr = it },
          label = { Text(if (isId) "Target Pertumbuhan %" else "Growth %") },
          isError = submitted && !growthValid,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text(if (isId) "Catatan / Asumsi" else "Notes / Assumptions") },
        maxLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )
      if (submitted && !valid) {
        InlineErrorText(
          when {
            !growthValid -> if (isId) "Persentase pertumbuhan harus antara -100% s/d 1000%." else "Growth percentage must be between -100% and 1000%."
            kindChoice == "RAB" && (!qtyValid || !upValid || !rabUnitValid) ->
              if (isId) "Jumlah (1–1.000.000), satuan, dan harga satuan > Rp 0 wajib valid." else "Quantity (1–1,000,000), unit, and unit price > Rp 0 are required."
            else -> if (isId) "Judul (min 2 huruf) & nominal positif wajib diisi." else "Title (>= 2 chars) and positive amount are required."
          },
        )
      }
    }
  }

  deleteTarget?.let { target ->
    ConfirmActionDialog(
      title = if (isId) "Hapus Item Anggaran?" else "Delete Budget Item?",
      message = "${target.title} (${formatIdr(target.plannedAmount)})?",
      confirmLabel = s.deleteLabel,
      isDestructive = true,
      onConfirm = {
        viewModel.runWrite(if (isId) "Anggaran dihapus." else "Budget item deleted.") {
          viewModel.writes.deleteBudgetItem(target, data.currentRole.name)
        }
        deleteTarget = null
      },
      onDismiss = { deleteTarget = null },
    )
  }
}
