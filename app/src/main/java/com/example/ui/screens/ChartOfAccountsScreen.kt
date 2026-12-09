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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Account
import com.example.data.model.AccountCategory
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CoopCard
import com.example.ui.components.CoopModalSheet
import com.example.ui.components.CoopPillButton
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineErrorText
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.SearchFilterField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalCoopStrings

@Composable
fun ChartOfAccountsScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canEdit = data.currentRole.canManageAccounting()
  var selectedCat by remember { mutableStateOf("ALL") }
  var query by remember { mutableStateOf("") }
  var showDialog by remember { mutableStateOf(false) }
  var editingAcc by remember { mutableStateOf<Account?>(null) }
  var deleteTarget by remember { mutableStateOf<Account?>(null) }

  val filtered = remember(data.accounts, selectedCat, query, data.selectedUnitId) {
    val q = query.trim().lowercase()
    data.accounts.filter { acc ->
      (selectedCat == "ALL" || acc.category == selectedCat) &&
        (data.selectedUnitId.isBlank() || acc.unitId.isBlank() || acc.unitId == data.selectedUnitId) &&
        (q.isBlank() || acc.code.lowercase().contains(q) || acc.name.lowercase().contains(q) || acc.subcategory.lowercase().contains(q))
    }
  }

  LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!canEdit) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(
        if (isId) "Bagan Akun (COA)" else "Chart of Accounts (COA)",
        if (isId) "${data.accounts.size} total akun • Akun terpakai tidak bisa dihapus" else "${data.accounts.size} total accounts • Used accounts cannot be deleted",
        action = {
          if (canEdit) {
            OutlinedButton(onClick = { editingAcc = null; showDialog = true }, modifier = Modifier.testTag("add_coa_button")) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(if (isId) "Tambah COA" else "Add COA")
            }
          }
        },
      )
    }
    item {
      SearchFilterField(
        query = query,
        onQueryChange = { query = it },
        placeholder = if (isId) "Cari kode, nama akun, atau subkategori" else "Search code, account name, or subcategory",
        modifier = Modifier.testTag("search_coa_input"),
      )
    }
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val cats = listOf("ALL") + AccountCategory.entries.map { it.name }
        items(cats) { cat ->
          FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat) })
        }
      }
    }
    if (filtered.isEmpty()) {
      val hasFilter = query.isNotBlank() || selectedCat != "ALL"
      item {
        EmptyStateCard(
          icon = Icons.Filled.AccountTree,
          title = if (isId) "Akun Tidak Ditemukan" else "No Matching Accounts",
          description = if (isId) "Sesuaikan pencarian atau kategori, atau tambah akun baru." else "Adjust your search or category filter, or add a new COA account.",
          actionLabel = if (hasFilter) s.clearFiltersLabel else null,
          onAction = if (hasFilter) { { query = ""; selectedCat = "ALL" } } else null,
        )
      }
    } else {
      items(filtered, key = { it.id }) { acc ->
        CoopCard {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("${acc.code} — ${acc.name}", style = MaterialTheme.typography.titleSmall)
              Text(
                "${acc.category} • ${acc.normalBalance}${if (acc.contraAccount) (if (isId) " (Kontra)" else " (Contra)") else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusChip(
                  text = acc.status,
                  containerColor = if (acc.status == "ACTIVE") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                  contentColor = if (acc.status == "ACTIVE") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (acc.usedInJournal) {
                  StatusChip(
                    text = if (isId) "TERPAKAI" else "IN USE",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }
            if (canEdit) {
              Row {
                IconButton(onClick = { editingAcc = acc; showDialog = true }) { Icon(Icons.Filled.Edit, contentDescription = s.editLabel) }
                IconButton(onClick = { deleteTarget = acc }) {
                  Icon(Icons.Filled.Delete, contentDescription = s.deleteLabel, tint = if (acc.usedInJournal) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                }
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  deleteTarget?.let { acc ->
    ConfirmActionDialog(
      title = if (acc.usedInJournal) (if (isId) "Nonaktifkan Akun ${acc.code}?" else "Deactivate Account ${acc.code}?")
      else (if (isId) "Hapus Akun ${acc.code}?" else "Delete Account ${acc.code}?"),
      message = if (acc.usedInJournal) {
        if (isId) "Akun '${acc.name}' sudah dipakai di jurnal sehingga akan dinonaktifkan (bukan dihapus permanen)."
        else "Account '${acc.name}' has journal postings, so it will be marked INACTIVE instead of deleted."
      } else {
        if (isId) "Hapus akun '${acc.name}' secara permanen dari Bagan Akun?"
        else "Permanently delete unused account '${acc.name}' from the Chart of Accounts?"
      },
      confirmLabel = if (acc.usedInJournal) (if (isId) "Nonaktifkan" else "Deactivate") else s.deleteLabel,
      isDestructive = true,
      onConfirm = {
        viewModel.runWrite(
          if (acc.usedInJournal) (if (isId) "Akun terpakai dinonaktifkan." else "Used account deactivated.")
          else (if (isId) "Akun yang belum terpakai dihapus." else "Unused account deleted.")
        ) {
          viewModel.writes.deleteOrDeactivateAccount(acc, data.currentRole.name)
        }
        deleteTarget = null
      },
      onDismiss = { deleteTarget = null },
    )
  }

  if (showDialog) {
    val base = editingAcc ?: Account(coopId = coop.id, staffUids = coop.staffUids)
    var code by remember(base.id) { mutableStateOf(base.code) }
    var name by remember(base.id) { mutableStateOf(base.name) }
    var cat by remember(base.id) { mutableStateOf(AccountCategory.fromString(base.category)) }
    var sub by remember(base.id) { mutableStateOf(base.subcategory) }
    var unitId by remember(base.id) { mutableStateOf(base.unitId) }
    var contra by remember(base.id) { mutableStateOf(base.contraAccount) }
    var submitted by remember(base.id) { mutableStateOf(false) }

    val duplicateCode = data.accounts.any { it.id != base.id && it.code.equals(code.trim(), ignoreCase = true) }
    val valid = code.trim().length >= 2 && name.trim().length >= 2 && !duplicateCode

    CoopModalSheet(
      title = if (editingAcc == null) (if (isId) "Tambah Akun COA" else "Add COA Account") else (if (isId) "Ubah Akun COA" else "Edit COA Account"),
      onDismiss = { showDialog = false },
      footer = {
        CoopPillButton(
          text = s.saveLabel,
          onClick = {
            submitted = true
            if (valid) {
              val normal = if (contra) {
                if (cat.defaultNormalBalance == "DEBIT") "CREDIT" else "DEBIT"
              } else cat.defaultNormalBalance
              val next = base.copy(
                code = code.trim(),
                name = name.trim(),
                category = cat.name,
                subcategory = sub.trim(),
                unitId = unitId,
                normalBalance = normal,
                contraAccount = contra,
              )
              viewModel.runWrite(if (isId) "Akun COA disimpan." else "COA account saved.") { viewModel.writes.saveAccount(next, data.currentRole.name) }
              showDialog = false
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )
      },
    ) {
      OutlinedTextField(code, { code = it }, label = { Text(if (isId) "Kode Akun (mis. 1109) *" else "Account Code (e.g. 1109) *") }, isError = submitted && (code.trim().length < 2 || duplicateCode), singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(name, { name = it }, label = { Text(if (isId) "Nama Akun *" else "Account Name *") }, isError = submitted && name.trim().length < 2, singleLine = true, modifier = Modifier.fillMaxWidth())
      DropdownSelector(
        label = if (isId) "Kategori" else "Category",
        selectedLabel = cat.label,
        options = AccountCategory.entries,
        optionLabel = { "${it.label} (${it.defaultNormalBalance})" },
        onSelect = { cat = it },
      )
      OutlinedTextField(sub, { sub = it }, label = { Text(if (isId) "Subkategori" else "Subcategory") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      if (data.businessUnits.isNotEmpty()) {
        val unitOpts = listOf("" to (if (isId) "Umum Koperasi (Semua Unit)" else "General Cooperative (Shared)")) + data.businessUnits.map { it.id to "${it.code} ${it.name}" }
        DropdownSelector(
          label = if (isId) "Pemetaan Unit Usaha" else "Business Unit Mapping",
          selectedLabel = unitOpts.firstOrNull { it.first == unitId }?.second ?: (if (isId) "Umum" else "General"),
          options = unitOpts,
          optionLabel = { it.second },
          onSelect = { unitId = it.first },
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = contra, onCheckedChange = { contra = it })
        Text(if (isId) "Akun Kontra" else "Contra Account", style = MaterialTheme.typography.bodySmall)
      }
      if (submitted && !valid) {
        InlineErrorText(
          if (duplicateCode) (if (isId) "Kode akun ${code.trim()} sudah terdaftar." else "Account code ${code.trim()} already exists.")
          else (if (isId) "Kode dan Nama Akun minimal 2 karakter." else "Code and Account Name must be at least 2 characters.")
        )
      }
    }
  }
}
