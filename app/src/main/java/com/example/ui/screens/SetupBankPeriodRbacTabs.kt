@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.compareIsoDates
import com.example.core.currentYearInt
import com.example.core.isValidEmailOrBlank
import com.example.core.isValidIsoDate
import com.example.core.isValidPhoneOrBlank
import com.example.data.model.AccountingPeriod
import com.example.data.model.BankAccount
import com.example.data.model.CoopRole
import com.example.data.model.StaffMembership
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
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalCoopStrings

@Composable
internal fun BankAccountsTab(data: CoopWorkspaceData, viewModel: CoopViewModel, canEdit: Boolean) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var showAdd by remember { mutableStateOf(false) }
  var editingBank by remember { mutableStateOf<BankAccount?>(null) }

  LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!canEdit) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(
        if (isId) "Rekening Kas & Bank" else "Cash & Bank Accounts",
        if (isId) "Terhubung ke COA Kas/Bank untuk rekonsiliasi" else "Linked to Cash/Bank COA for reconciliation",
        action = {
          if (canEdit) {
            OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_bank_button")) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(s.addLabel)
            }
          }
        },
      )
    }
    if (data.bankAccounts.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Filled.AccountBalance,
          title = if (isId) "Belum Ada Rekening Terhubung" else "No Bank Accounts Linked",
          description = if (isId) "Tambahkan rekening bank atau brankas kas koperasi." else "Add cooperative bank or vault accounts linked to your Chart of Accounts.",
          actionLabel = if (canEdit) (if (isId) "Tambah Rekening" else "Add Bank Account") else null,
          onAction = if (canEdit) { { showAdd = true } } else null,
        )
      }
    } else {
      items(data.bankAccounts, key = { it.id }) { bank ->
        CoopCard {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(bank.bankName, style = MaterialTheme.typography.titleSmall)
              Text(
                "${if (isId) "No. Rek" else "Acct"}: ${bank.accountNumber.ifBlank { "-" }} • ${bank.holderName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              StatusChip(
                text = if (bank.cashAccount) "CASH" else "BANK",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              if (canEdit) {
                IconButton(onClick = { editingBank = bank }) {
                  Icon(Icons.Filled.Edit, contentDescription = s.editLabel)
                }
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  val dialogTarget = editingBank ?: if (showAdd) {
    BankAccount(coopId = coop.id, staffUids = coop.staffUids, holderName = coop.name)
  } else null

  if (dialogTarget != null) {
    var bName by remember(dialogTarget.id) { mutableStateOf(dialogTarget.bankName) }
    var accNo by remember(dialogTarget.id) { mutableStateOf(dialogTarget.accountNumber) }
    var holder by remember(dialogTarget.id) { mutableStateOf(dialogTarget.holderName) }
    val bankCoas = data.accounts.filter { it.role in listOf("CASH", "BANK") || it.category == "ASSET" }
    var linkedAcc by remember(dialogTarget.id) {
      mutableStateOf(bankCoas.firstOrNull { it.id == dialogTarget.linkedAccountId } ?: bankCoas.firstOrNull())
    }
    var submitted by remember(dialogTarget.id) { mutableStateOf(false) }

    val isCashVault = linkedAcc?.role == "CASH"
    val accNoMissing = !isCashVault && accNo.trim().length < 4
    val duplicateAccNo = accNo.trim().isNotBlank() &&
      data.bankAccounts.any { it.id != dialogTarget.id && it.accountNumber.equals(accNo.trim(), ignoreCase = true) }
    val valid = bName.trim().length >= 2 && linkedAcc != null && !accNoMissing && !duplicateAccNo

    CoopModalSheet(
      title = if (editingBank != null) (if (isId) "Ubah Rekening" else "Edit Bank / Cash Account") else (if (isId) "Tambah Rekening" else "Add Bank / Cash Account"),
      onDismiss = { showAdd = false; editingBank = null },
      footer = {
        CoopPillButton(
          text = s.saveLabel,
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            submitted = true
            if (valid) {
              val bank = dialogTarget.copy(
                bankName = bName.trim(),
                accountNumber = accNo.trim(),
                holderName = holder.trim(),
                linkedAccountId = linkedAcc!!.id,
                cashAccount = isCashVault,
              )
              viewModel.runWrite(if (isId) "Rekening bank disimpan." else "Bank account saved.") {
                viewModel.writes.saveBankAccount(bank, data.currentRole.name)
              }
              showAdd = false; editingBank = null
            }
          },
        )
      },
    ) {
      OutlinedTextField(bName, { bName = it }, label = { Text(if (isId) "Nama Bank / Kas *" else "Bank / Vault Name *") }, isError = submitted && bName.trim().length < 2, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(
        accNo,
        { accNo = it },
        label = { Text(if (isId) (if (isCashVault) "Kode Brankas (Opsional)" else "Nomor Rekening *") else (if (isCashVault) "Vault Code (Optional)" else "Account Number *")) },
        isError = submitted && (accNoMissing || duplicateAccNo),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(holder, { holder = it }, label = { Text(if (isId) "Atas Nama" else "Holder Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      DropdownSelector(
        label = if (isId) "Akun COA Terhubung" else "Linked COA Account",
        selectedLabel = linkedAcc?.let { "${it.code} ${it.name}" } ?: "-",
        options = bankCoas,
        optionLabel = { "${it.code} - ${it.name}" },
        onSelect = { linkedAcc = it },
      )
      if (submitted && !valid) {
        InlineErrorText(
          when {
            duplicateAccNo -> if (isId) "Nomor rekening '${accNo.trim()}' sudah terdaftar." else "Account number '${accNo.trim()}' already exists."
            accNoMissing -> if (isId) "Nomor rekening bank minimal 4 karakter." else "Bank account number requires at least 4 characters."
            else -> if (isId) "Masukkan nama bank dan pilih akun COA." else "Enter a valid name and select a linked COA account."
          }
        )
      }
    }
  }
}

@Composable
internal fun PeriodsTab(data: CoopWorkspaceData, viewModel: CoopViewModel, canToggleLock: Boolean, canCreate: Boolean) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var showCreate by remember { mutableStateOf(false) }
  var confirmTogglePeriod by remember { mutableStateOf<AccountingPeriod?>(null) }

  LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!canToggleLock && !canCreate) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(
        if (isId) "Periode Akuntansi & Kunci Tutup Buku" else "Accounting Periods & Closing Lock",
        if (isId) "Periode tertutup mencegah posting jurnal tidak sengaja" else "Closed periods prevent accidental journal posting",
        action = {
          if (canCreate) {
            OutlinedButton(onClick = { showCreate = true }, modifier = Modifier.testTag("add_period_button")) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(if (isId) "Periode Baru" else "New Period")
            }
          }
        },
      )
    }
    items(data.periods, key = { it.id }) { period ->
      CoopCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(period.name, style = MaterialTheme.typography.titleSmall)
            Text("${period.startDate} — ${period.endDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          StatusChip(
            text = period.status,
            containerColor = if (period.status == "OPEN") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
            contentColor = if (period.status == "OPEN") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
          )
          if (canToggleLock) {
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { confirmTogglePeriod = period }) {
              Icon(if (period.status == "OPEN") Icons.Filled.Lock else Icons.Filled.LockOpen, contentDescription = "Toggle Period Lock")
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  confirmTogglePeriod?.let { period ->
    val closing = period.status == "OPEN"
    ConfirmActionDialog(
      title = if (closing) (if (isId) "Tutup Periode ${period.name}?" else "Close Period ${period.name}?")
      else (if (isId) "Buka Kembali ${period.name}?" else "Reopen Period ${period.name}?"),
      message = if (closing) {
        if (isId) "Menutup periode mengunci seluruh pencatatan transaksi & jurnal untuk tahun buku ini sampai dibuka kembali oleh Admin."
        else "Closing this period locks all new transactions and journal entries for this fiscal period until reopened by Admin."
      } else {
        if (isId) "Periode yang dibuka kembali memungkinkan posting jurnal dan penyesuaian."
        else "Reopening this period allows recording new transactions and adjustment entries."
      },
      confirmLabel = if (closing) (if (isId) "Tutup Periode" else "Close Period") else (if (isId) "Buka Kembali" else "Reopen"),
      isDestructive = closing,
      onConfirm = {
        viewModel.runWrite(if (isId) "Status periode diperbarui." else "Period status updated.") {
          viewModel.writes.togglePeriodStatus(period, data.currentRole.name)
        }
        confirmTogglePeriod = null
      },
      onDismiss = { confirmTogglePeriod = null },
    )
  }

  if (showCreate) {
    val defaultYear = (data.periods.maxOfOrNull { it.year } ?: currentYearInt()) + 1
    var yearStr by remember { mutableStateOf(defaultYear.toString()) }
    var pName by remember { mutableStateOf("FY $defaultYear") }
    var startStr by remember { mutableStateOf("$defaultYear-01-01") }
    var endStr by remember { mutableStateOf("$defaultYear-12-31") }
    var submitted by remember { mutableStateOf(false) }

    val yearInt = yearStr.toIntOrNull()
    val duplicateYear = yearInt != null && data.periods.any { it.year == yearInt || it.id == "fy_$yearInt" }
    val datesValid = isValidIsoDate(startStr) && isValidIsoDate(endStr)
    val dateOrderValid = datesValid && compareIsoDates(startStr, endStr) <= 0
    val valid = yearInt != null && yearInt in 2000..2100 && pName.trim().length >= 2 && !duplicateYear && dateOrderValid

    CoopModalSheet(
      title = if (isId) "Buat Periode Akuntansi" else "Create Accounting Period",
      onDismiss = { showCreate = false },
      footer = {
        CoopPillButton(
          text = if (isId) "Buat" else "Create",
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            submitted = true
            if (valid && yearInt != null) {
              val period = AccountingPeriod(
                id = "fy_$yearInt",
                coopId = coop.id,
                staffUids = coop.staffUids,
                name = pName.trim(),
                year = yearInt,
                startDate = startStr.trim(),
                endDate = endStr.trim(),
                status = "OPEN",
              )
              viewModel.runWrite(if (isId) "Periode ${period.name} dibuat." else "Created period ${period.name}.") {
                viewModel.writes.createAccountingPeriod(period, data.currentRole.name)
              }
              showCreate = false
            }
          },
        )
      },
    ) {
      OutlinedTextField(
        value = yearStr,
        onValueChange = {
          yearStr = it
          pName = "FY $it"
          startStr = "$it-01-01"
          endStr = "$it-12-31"
        },
        label = { Text(if (isId) "Tahun Buku *" else "Fiscal Year *") },
        isError = submitted && (yearInt == null || yearInt !in 2000..2100 || duplicateYear),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(pName, { pName = it }, label = { Text(if (isId) "Label Periode *" else "Period Label *") }, isError = submitted && pName.trim().length < 2, singleLine = true, modifier = Modifier.fillMaxWidth())
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(startStr, { startStr = it }, label = { Text(if (isId) "Mulai (yyyy-MM-dd)" else "Start (yyyy-MM-dd)") }, isError = submitted && !datesValid, modifier = Modifier.weight(1f), singleLine = true)
        OutlinedTextField(endStr, { endStr = it }, label = { Text(if (isId) "Akhir (yyyy-MM-dd)" else "End (yyyy-MM-dd)") }, isError = submitted && !dateOrderValid, modifier = Modifier.weight(1f), singleLine = true)
      }
      if (submitted && !valid) {
        InlineErrorText(
          when {
            duplicateYear -> if (isId) "Tahun $yearInt sudah ada." else "Fiscal year $yearInt already exists."
            !datesValid -> if (isId) "Tanggal mulai & akhir harus valid (yyyy-MM-dd)." else "Start and end dates must be valid calendar yyyy-MM-dd dates."
            !dateOrderValid -> if (isId) "Tanggal akhir harus >= tanggal mulai." else "End date must be on or after start date."
            else -> if (isId) "Masukkan tahun 2000–2100 dan nama periode." else "Enter a valid year (2000-2100) and period name."
          }
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StaffRbacTab(data: CoopWorkspaceData, viewModel: CoopViewModel, canEdit: Boolean) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var editingStaff by remember { mutableStateOf<StaffMembership?>(null) }
  var showAssign by remember { mutableStateOf(false) }

  LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      SectionHeader(
        if (isId) "Pengurus Koperasi & Hak Akses" else "Cooperative Staff & Roles (RBAC)",
        if (isId) "Ganti peran aktif lokal atau daftarkan pengurus unit" else "Switch active role locally or register cooperative officers",
        action = {
          if (canEdit) {
            OutlinedButton(onClick = { editingStaff = null; showAssign = true }, modifier = Modifier.testTag("assign_staff_button")) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(if (isId) "Tambah Pengurus" else "Add Officer")
            }
          }
        },
      )
    }
    item {
      CoopCard {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(if (isId) "Ganti Peran Cepat (Lokal)" else "Instant Local Role Switcher", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
          Text(
            if (isId) "Jalankan fungsi Ketua, Bendahara, Manajer Unit, atau Pengawas tanpa perlu login ulang."
            else "Operate offline as any cooperative officer without logging in.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            CoopRole.entries.forEach { role ->
              val selected = data.currentRole == role
              FilterChip(
                selected = selected,
                onClick = { viewModel.switchActiveRole(role) },
                label = { Text(role.label, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
        }
      }
    }
    items(data.memberships, key = { it.uid }) { m ->
      CoopCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(m.displayName.ifBlank { m.email }, style = MaterialTheme.typography.titleSmall)
            Text("${m.email} • ${m.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (m.assignedUnitIds.isNotEmpty()) {
              Text("${if (isId) "Unit" else "Unit Scope"}: ${m.assignedUnitIds.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(
              text = m.roleEnum.label,
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (canEdit) {
              IconButton(onClick = { editingStaff = m; showAssign = true }) {
                Icon(Icons.Filled.Edit, contentDescription = s.editLabel)
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  if (showAssign) {
    val base = editingStaff
    val autoUid = remember(base?.uid) { base?.uid ?: "staff_${System.currentTimeMillis().toString().takeLast(6)}" }
    var email by remember(base?.uid) { mutableStateOf(base?.email.orEmpty()) }
    var displayName by remember(base?.uid) { mutableStateOf(base?.displayName.orEmpty()) }
    var selectedRole by remember(base?.uid) { mutableStateOf(base?.roleEnum ?: CoopRole.TREASURER) }
    var selectedUnitId by remember(base?.uid) { mutableStateOf(base?.assignedUnitIds?.firstOrNull().orEmpty()) }
    var status by remember(base?.uid) { mutableStateOf(base?.status ?: "ACTIVE") }
    var submitted by remember(base?.uid) { mutableStateOf(false) }

    val contactTrim = email.trim()
    val contactFormatValid = contactTrim.isNotBlank() &&
      ((contactTrim.contains("@") && isValidEmailOrBlank(contactTrim)) || (!contactTrim.contains("@") && isValidPhoneOrBlank(contactTrim)))
    val duplicateContact = contactTrim.isNotBlank() &&
      data.memberships.any { it.uid != autoUid && it.email.equals(contactTrim, ignoreCase = true) }
    val valid = displayName.trim().length >= 2 && contactFormatValid && !duplicateContact

    CoopModalSheet(
      title = if (base != null) (if (isId) "Ubah Peran Pengurus" else "Update Officer Role") else (if (isId) "Tambah Pengurus Koperasi" else "Add Cooperative Officer"),
      onDismiss = { showAssign = false; editingStaff = null },
      footer = {
        CoopPillButton(
          text = s.saveLabel,
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            submitted = true
            if (valid) {
              val units = if (selectedRole == CoopRole.UNIT_MANAGER && selectedUnitId.isNotBlank()) listOf(selectedUnitId) else emptyList()
              val isExisting = data.memberships.any { it.uid == autoUid } || coop.staffUids.contains(autoUid)
              viewModel.runWrite(if (isId) "Peran ${selectedRole.label} diberikan ke ${displayName.trim()}." else "Assigned ${selectedRole.label} to ${displayName.trim()}.") {
                viewModel.writes.upsertStaffMembership(
                  coop = coop,
                  targetUid = autoUid,
                  email = contactTrim,
                  displayName = displayName.trim(),
                  role = selectedRole.name,
                  status = status,
                  actorRole = data.currentRole.name,
                  assignedUnitIds = units,
                  isExisting = isExisting,
                )
              }
              showAssign = false; editingStaff = null
            }
          },
        )
      },
    ) {
      OutlinedTextField(displayName, { displayName = it }, label = { Text(if (isId) "Nama Pengurus *" else "Officer Name *") }, isError = submitted && displayName.trim().length < 2, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(email, { email = it }, label = { Text(if (isId) "Email atau No. HP *" else "Email or Phone *") }, isError = submitted && (!contactFormatValid || duplicateContact), singleLine = true, modifier = Modifier.fillMaxWidth())
      DropdownSelector(
        label = if (isId) "Peran / Jabatan" else "Role",
        selectedLabel = selectedRole.label,
        options = CoopRole.entries,
        optionLabel = { it.label },
        onSelect = { selectedRole = it },
      )
      if (base != null && base.uid != coop.ownerUid) {
        DropdownSelector(
          label = "Status",
          selectedLabel = status,
          options = listOf("ACTIVE", "SUSPENDED"),
          optionLabel = { it },
          onSelect = { status = it },
        )
      }
      if (selectedRole == CoopRole.UNIT_MANAGER && data.businessUnits.isNotEmpty()) {
        val unitOpts = listOf("" to (if (isId) "Semua Unit" else "All Assigned Units")) + data.businessUnits.map { it.id to "${it.code} ${it.name}" }
        DropdownSelector(
          label = if (isId) "Unit Usaha Tugas" else "Assigned Business Unit",
          selectedLabel = unitOpts.firstOrNull { it.first == selectedUnitId }?.second ?: "-",
          options = unitOpts,
          optionLabel = { it.second },
          onSelect = { selectedUnitId = it.first },
        )
      }
      if (submitted && !valid) {
        InlineErrorText(
          when {
            duplicateContact -> if (isId) "Kontak '$contactTrim' sudah terdaftar pada pengurus lain." else "Contact '$contactTrim' is already assigned."
            !contactFormatValid -> if (isId) "Masukkan format email valid atau nomor HP (7–16 digit)." else "Enter a valid email address or 7–16 digit phone number."
            else -> if (isId) "Isi nama pengurus (min 2 huruf) dan kontak/email." else "Provide Officer Name (>= 2 chars) and Contact / Email."
          }
        )
      }
    }
  }
}
