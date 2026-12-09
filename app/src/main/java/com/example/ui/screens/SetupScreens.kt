@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.isValidEmailOrBlank
import com.example.core.isValidPhoneOrBlank
import com.example.core.parseNonNegativeLongOrNull
import com.example.core.todayIso
import com.example.data.model.BusinessUnit
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CoopAccentContainer
import com.example.ui.components.CoopCard
import com.example.ui.components.CoopModalSheet
import com.example.ui.components.CoopPillButton
import com.example.ui.components.InlineErrorText
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.LocalCoopStrings

@Composable
fun CoopSetupScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  if (data.activeCoop == null) return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canManageProfile = data.currentRole.canManageProfileAndUsers()
  val canManageAcc = data.currentRole.canManageAccounting()
  var tab by remember { mutableIntStateOf(0) }
  val tabs = if (isId) {
    listOf("Profil & Tampilan", "Unit (${data.businessUnits.size})", "Bank (${data.bankAccounts.size})", "Periode", "Pengurus")
  } else {
    listOf("Profile & Display", "Units (${data.businessUnits.size})", "Banks (${data.bankAccounts.size})", "Periods", "Staff RBAC")
  }

  Column(modifier = modifier.fillMaxSize()) {
    SecondaryScrollableTabRow(selectedTabIndex = tab) {
      tabs.forEachIndexed { idx, label ->
        Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label) })
      }
    }
    when (tab) {
      0 -> CoopProfileTab(data, viewModel, canManageProfile)
      1 -> BusinessUnitsTab(data, viewModel, canManageProfile)
      2 -> BankAccountsTab(data, viewModel, canManageAcc)
      3 -> PeriodsTab(data, viewModel, canManageProfile, canManageAcc)
      else -> StaffRbacTab(data, viewModel, canManageProfile)
    }
  }
}

@Composable
private fun CoopProfileTab(data: CoopWorkspaceData, viewModel: CoopViewModel, canEdit: Boolean) {
  val coop = data.activeCoop ?: return
  val context = LocalContext.current
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val isDark by viewModel.darkTheme.collectAsStateWithLifecycle()
  val isContrast by viewModel.highContrast.collectAsStateWithLifecycle()
  val lang by viewModel.appLanguage.collectAsStateWithLifecycle()

  var name by remember(coop.id, coop.name) { mutableStateOf(coop.name) }
  var legalNo by remember(coop.id, coop.legalNo) { mutableStateOf(coop.legalNo) }
  var address by remember(coop.id, coop.address) { mutableStateOf(coop.address) }
  var phone by remember(coop.id, coop.phone) { mutableStateOf(coop.phone) }
  var email by remember(coop.id, coop.email) { mutableStateOf(coop.email) }
  var chairman by remember(coop.id, coop.chairmanName) { mutableStateOf(coop.chairmanName) }
  var treasurer by remember(coop.id, coop.treasurerName) { mutableStateOf(coop.treasurerName) }
  var secretary by remember(coop.id, coop.secretaryName) { mutableStateOf(coop.secretaryName) }
  var supervisor by remember(coop.id, coop.supervisorName) { mutableStateOf(coop.supervisorName) }
  var logoUri by remember(coop.id, coop.logoUri) { mutableStateOf(coop.logoUri) }
  var principalStr by remember(coop.id, coop.defaultPrincipalSavings) { mutableStateOf(coop.defaultPrincipalSavings.toString()) }
  var mandatoryStr by remember(coop.id, coop.defaultMandatorySavings) { mutableStateOf(coop.defaultMandatorySavings.toString()) }
  var submitted by remember { mutableStateOf(false) }

  val prinParsed = parseNonNegativeLongOrNull(principalStr)
  val mandParsed = parseNonNegativeLongOrNull(mandatoryStr)
  val phoneValid = isValidPhoneOrBlank(phone)
  val emailValid = isValidEmailOrBlank(email)
  val nameErr = if (submitted && name.trim().length < 2) {
    if (isId) "Nama koperasi minimal 2 karakter." else "Cooperative name must be at least 2 characters."
  } else null
  val contactErr = if (submitted && (!phoneValid || !emailValid)) {
    if (isId) "Periksa format nomor telepon (7–16 digit) atau email." else "Check phone number (7–16 digits) or email format."
  } else null
  val savingsErr = if (submitted && (prinParsed == null || mandParsed == null)) {
    if (isId) "Default Simpanan Pokok & Wajib harus angka >= 0." else "Default Principal & Mandatory amounts must be numbers >= 0."
  } else null
  val profileValid = name.trim().length >= 2 && phoneValid && emailValid && prinParsed != null && mandParsed != null

  val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      } catch (_: Exception) {}
      logoUri = uri.toString()
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      CoopAccentContainer(accentColor = MaterialTheme.colorScheme.primary) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(s.displaySettingsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(s.displaySettingsSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = lang == AppLanguage.ID,
              onClick = { viewModel.setAppLanguage(AppLanguage.ID) },
              label = { Text("Indonesia") },
            )
            FilterChip(
              selected = lang == AppLanguage.EN,
              onClick = { viewModel.setAppLanguage(AppLanguage.EN) },
              label = { Text("English") },
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = !isDark,
              onClick = { viewModel.setDarkTheme(false) },
              label = { Text(s.lightThemeLabel) },
              leadingIcon = { Icon(CoopIcons.Sun, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            FilterChip(
              selected = isDark,
              onClick = { viewModel.setDarkTheme(true) },
              label = { Text(s.darkThemeLabel) },
              leadingIcon = { Icon(CoopIcons.Moon, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            FilterChip(
              selected = isContrast,
              onClick = { viewModel.toggleHighContrast() },
              label = { Text(s.highContrastLabel) },
              leadingIcon = { Icon(CoopIcons.ContrastMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
          }
        }
      }
    }

    if (!canEdit) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item { SectionHeader(if (isId) "Profil & Aturan Koperasi" else "Cooperative Profile & Settings", "${s.setupProfileSubtitle} • ${data.currentRole.label}") }
    item {
      CoopCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (logoUri.isNotBlank()) {
            AsyncImage(
              model = logoUri,
              contentDescription = "Cooperative Logo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.medium),
            )
          } else {
            Icon(Icons.Filled.AccountBalance, contentDescription = "Default Logo", modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
          }
          OutlinedButton(
            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = canEdit,
            modifier = Modifier.testTag("pick_coop_logo_button"),
          ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isId) "Pilih Logo" else "Select Logo")
          }
        }
      }
    }
    item {
      OutlinedTextField(name, { name = it }, label = { Text(if (isId) "Nama Koperasi *" else "Cooperative Name *") }, isError = nameErr != null, enabled = canEdit, singleLine = true, modifier = Modifier.fillMaxWidth())
      InlineErrorText(nameErr)
    }
    item { OutlinedTextField(legalNo, { legalNo = it }, label = { Text(if (isId) "Nomor Badan Hukum (AHU)" else "Legal Entity Number") }, enabled = canEdit, singleLine = true, modifier = Modifier.fillMaxWidth()) }
    item { OutlinedTextField(address, { address = it }, label = { Text(if (isId) "Alamat" else "Address") }, enabled = canEdit, modifier = Modifier.fillMaxWidth()) }
    item {
      Column {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(phone, { phone = it }, label = { Text(if (isId) "Telepon" else "Phone") }, isError = submitted && !phoneValid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), enabled = canEdit, singleLine = true, modifier = Modifier.weight(1f))
          OutlinedTextField(email, { email = it }, label = { Text("Email") }, isError = submitted && !emailValid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), enabled = canEdit, singleLine = true, modifier = Modifier.weight(1f))
        }
        InlineErrorText(contactErr)
      }
    }
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(chairman, { chairman = it }, label = { Text(if (isId) "Ketua" else "Chairman") }, enabled = canEdit, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(treasurer, { treasurer = it }, label = { Text(if (isId) "Bendahara" else "Treasurer") }, enabled = canEdit, singleLine = true, modifier = Modifier.weight(1f))
      }
    }
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(secretary, { secretary = it }, label = { Text(if (isId) "Sekretaris" else "Secretary") }, enabled = canEdit, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(supervisor, { supervisor = it }, label = { Text(if (isId) "Pengawas" else "Supervisor") }, enabled = canEdit, singleLine = true, modifier = Modifier.weight(1f))
      }
    }
    item {
      Column {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            principalStr,
            { principalStr = it },
            label = { Text(if (isId) "Default Pokok (IDR)" else "Default Principal (IDR)") },
            isError = submitted && prinParsed == null,
            enabled = canEdit,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            mandatoryStr,
            { mandatoryStr = it },
            label = { Text(if (isId) "Default Wajib (IDR)" else "Default Mandatory (IDR)") },
            isError = submitted && mandParsed == null,
            enabled = canEdit,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
        }
        InlineErrorText(savingsErr)
      }
    }
    item {
      CoopPillButton(
        text = if (isId) "Simpan Profil Koperasi" else "Save Cooperative Profile",
        enabled = canEdit,
        modifier = Modifier.fillMaxWidth().testTag("save_coop_profile_button"),
        onClick = {
          submitted = true
          if (profileValid) {
            val updated = coop.copy(
              name = name.trim(),
              legalNo = legalNo.trim(),
              address = address.trim(),
              phone = phone.trim(),
              email = email.trim(),
              chairmanName = chairman.trim(),
              treasurerName = treasurer.trim(),
              secretaryName = secretary.trim(),
              supervisorName = supervisor.trim(),
              logoUri = logoUri,
              defaultPrincipalSavings = prinParsed!!,
              defaultMandatorySavings = mandParsed!!,
            )
            viewModel.runWrite(if (isId) "Profil koperasi disimpan." else "Cooperative profile saved.") {
              viewModel.writes.updateCooperativeProfile(updated, data.currentRole.name)
            }
          }
        },
      )
    }
    item { Spacer(Modifier.height(20.dp)) }
  }
}

@Composable
private fun BusinessUnitsTab(data: CoopWorkspaceData, viewModel: CoopViewModel, canEdit: Boolean) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var showAdd by remember { mutableStateOf(false) }
  var editing by remember { mutableStateOf<BusinessUnit?>(null) }
  var deactivateTarget by remember { mutableStateOf<BusinessUnit?>(null) }

  LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!canEdit) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(
        if (isId) "Unit Usaha Koperasi" else "Cooperative Business Units",
        if (isId) "8 unit standar + unit usaha tambahan" else "8 standard units + custom enterprises",
        action = {
          if (canEdit) {
            OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_unit_button")) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(s.addLabel)
            }
          }
        },
      )
    }
    items(data.businessUnits, key = { it.id }) { unit ->
      CoopCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("${unit.code} — ${unit.name}", style = MaterialTheme.typography.titleSmall)
            Text(unit.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (unit.managerName.isNotBlank()) {
              Text("${if (isId) "Manajer" else "Manager"}: ${unit.managerName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
              checked = unit.status == "ACTIVE",
              enabled = canEdit,
              onCheckedChange = { checked ->
                if (!checked) {
                  deactivateTarget = unit
                } else {
                  val next = unit.copy(status = "ACTIVE")
                  viewModel.runWrite(if (isId) "Unit ${unit.code} diaktifkan." else "Unit ${unit.code} activated.") {
                    viewModel.writes.saveBusinessUnit(next, data.currentRole.name)
                  }
                }
              },
            )
            if (canEdit) {
              IconButton(onClick = { editing = unit }) { Icon(Icons.Filled.Edit, contentDescription = s.editLabel) }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  deactivateTarget?.let { unit ->
    ConfirmActionDialog(
      title = if (isId) "Nonaktifkan Unit ${unit.code}?" else "Deactivate Unit ${unit.code}?",
      message = if (isId) "Unit usaha yang dinonaktifkan tidak muncul di daftar pilihan transaksi baru." else "Inactive business units will be hidden from new transaction selection.",
      confirmLabel = if (isId) "Nonaktifkan" else "Deactivate",
      isDestructive = true,
      onConfirm = {
        viewModel.runWrite(if (isId) "Unit ${unit.code} dinonaktifkan." else "Unit ${unit.code} deactivated.") {
          viewModel.writes.saveBusinessUnit(unit.copy(status = "INACTIVE"), data.currentRole.name)
        }
        deactivateTarget = null
      },
      onDismiss = { deactivateTarget = null },
    )
  }

  val activeDialogUnit = editing ?: if (showAdd) {
    BusinessUnit(
      coopId = coop.id,
      staffUids = coop.staffUids,
      code = "BU-${(data.businessUnits.size + 1).toString().padStart(2, '0')}",
      operatingDate = todayIso(),
    )
  } else null

  if (activeDialogUnit != null) {
    var code by remember(activeDialogUnit.id) { mutableStateOf(activeDialogUnit.code) }
    var uName by remember(activeDialogUnit.id) { mutableStateOf(activeDialogUnit.name) }
    var mgr by remember(activeDialogUnit.id) { mutableStateOf(activeDialogUnit.managerName) }
    var desc by remember(activeDialogUnit.id) { mutableStateOf(activeDialogUnit.description) }
    var submitted by remember(activeDialogUnit.id) { mutableStateOf(false) }
    val duplicateCode = data.businessUnits.any { it.id != activeDialogUnit.id && it.code.equals(code.trim(), ignoreCase = true) }
    val valid = code.trim().length >= 2 && uName.trim().length >= 2 && !duplicateCode

    CoopModalSheet(
      title = if (editing != null) (if (isId) "Ubah Unit Usaha" else "Edit Business Unit") else (if (isId) "Tambah Unit Usaha" else "Add Business Unit"),
      onDismiss = { showAdd = false; editing = null },
      footer = {
        CoopPillButton(
          text = s.saveLabel,
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            submitted = true
            if (valid) {
              val toSave = activeDialogUnit.copy(code = code.trim(), name = uName.trim(), managerName = mgr.trim(), description = desc.trim())
              viewModel.runWrite(if (isId) "Unit usaha disimpan." else "Business unit saved.") { viewModel.writes.saveBusinessUnit(toSave, data.currentRole.name) }
              showAdd = false; editing = null
            }
          },
        )
      },
    ) {
      OutlinedTextField(code, { code = it }, label = { Text(if (isId) "Kode Unit *" else "Unit Code *") }, isError = submitted && (code.trim().length < 2 || duplicateCode), enabled = editing == null, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(uName, { uName = it }, label = { Text(if (isId) "Nama Unit *" else "Unit Name *") }, isError = submitted && uName.trim().length < 2, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(mgr, { mgr = it }, label = { Text(if (isId) "Nama Manajer" else "Manager Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(desc, { desc = it }, label = { Text(if (isId) "Keterangan" else "Description") }, modifier = Modifier.fillMaxWidth())
      if (submitted && !valid) {
        InlineErrorText(
          if (duplicateCode) (if (isId) "Kode unit '${code.trim()}' sudah digunakan." else "Unit code '${code.trim()}' already exists.")
          else (if (isId) "Kode dan Nama Unit minimal 2 huruf." else "Code and Unit Name require at least 2 characters.")
        )
      }
    }
  }
}
