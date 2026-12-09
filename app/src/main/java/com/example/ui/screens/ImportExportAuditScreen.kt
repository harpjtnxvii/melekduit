@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.todayIso
import com.example.domain.MigrationAndExportEngine
import com.example.domain.MigrationPreviewResult
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CoopAccentContainer
import com.example.ui.components.CoopCard
import com.example.ui.components.CoopPillButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.SearchFilterField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalCoopStrings

@Composable
fun ImportExportAuditScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  showAuditInitially: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val coop = data.activeCoop ?: return
  val context = LocalContext.current
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canImport = data.currentRole.canManageAccounting()
  var tab by remember(showAuditInitially) { mutableIntStateOf(if (showAuditInitially) 1 else 0) }
  var preview by remember { mutableStateOf<MigrationPreviewResult?>(null) }
  var pendingImport by remember { mutableStateOf<MigrationPreviewResult?>(null) }
  var chosenFileName by remember { mutableStateOf("") }
  var auditQuery by remember { mutableStateOf("") }
  var auditModuleFilter by remember { mutableStateOf("ALL") }

  fun readDisplayName(uri: Uri): String {
    runCatching {
      context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
      }
    }
    return uri.lastPathSegment ?: "import.csv"
  }

  val xlsExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.ms-excel")) { uri ->
    if (uri != null) {
      runCatching {
        val xml = MigrationAndExportEngine.build11SheetSpreadsheetXml(
          coop = coop,
          accounts = data.accounts,
          journals = data.journals,
          members = data.members,
          mutations = data.savingsMutations,
          assets = data.fixedAssets,
          budgets = data.budgets,
          shuPeriods = data.shuPeriods,
        )
        context.contentResolver.openOutputStream(uri)?.use { it.write(xml.toByteArray()) }
          ?: error("Cannot open output stream")
      }.onSuccess {
        viewModel.showMessage(if (isId) "Workbook Excel XML 11-sheet berhasil diekspor." else "Exported 11-sheet Excel XML workbook.")
      }.onFailure { err ->
        viewModel.showMessage(if (isId) "Gagal ekspor Excel: ${err.message}" else "Excel export failed: ${err.message}")
      }
    }
  }

  val jsonExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    if (uri != null) {
      runCatching {
        val backup = """
          {"cooperative":"${coop.name.replace("\"", "'")}","accounts":${data.accounts.size},"members":${data.members.size},"journals":${data.journals.size},"transactions":${data.transactions.size},"exportedDate":"${todayIso()}"}
        """.trimIndent()
        context.contentResolver.openOutputStream(uri)?.use { it.write(backup.toByteArray()) }
          ?: error("Cannot open output stream")
      }.onSuccess {
        viewModel.showMessage(if (isId) "Ringkasan cadangan JSON berhasil diekspor." else "Exported JSON backup summary.")
      }.onFailure { err ->
        viewModel.showMessage(if (isId) "Gagal ekspor JSON: ${err.message}" else "JSON export failed: ${err.message}")
      }
    }
  }

  val membersTemplateExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
    if (uri != null) {
      runCatching {
        val csv = "memberNo,fullName,phone,address,principalBalance,mandatoryBalance,voluntaryBalance\nANG-101,Budi Santoso,08123456789,Jl. Merdeka No 5,100000,50000,200000\n"
        context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
          ?: error("Cannot open output stream")
      }.onSuccess {
        viewModel.showMessage(if (isId) "Templat CSV Anggota tersimpan." else "Saved sample Members CSV template.")
      }.onFailure { err ->
        viewModel.showMessage(if (isId) "Gagal simpan templat: ${err.message}" else "Template save failed: ${err.message}")
      }
    }
  }

  val coaTemplateExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
    if (uri != null) {
      runCatching {
        val csv = "code,name,category,subcategory\n1110,Bank Mandiri Operasional,ASSET,Current Assets\n"
        context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
          ?: error("Cannot open output stream")
      }.onSuccess {
        viewModel.showMessage(if (isId) "Templat CSV COA tersimpan." else "Saved sample COA CSV template.")
      }.onFailure { err ->
        viewModel.showMessage(if (isId) "Gagal simpan templat: ${err.message}" else "Template save failed: ${err.message}")
      }
    }
  }

  val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      runCatching {
        val fname = readDisplayName(uri)
        chosenFileName = fname
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          ?: error("Cannot read selected file")
        preview = MigrationAndExportEngine.parseCsvImportPreview(fname, text, coop.id, coop.staffUids, data.members, data.accounts)
      }.onFailure { err ->
        viewModel.showMessage(if (isId) "Gagal membaca file impor: ${err.message}" else "Failed to read import file: ${err.message}")
      }
    }
  }

  val auditModules = remember(data.auditLogs) { listOf("ALL") + data.auditLogs.map { it.module }.distinct().sorted() }
  val filteredAudit = remember(data.auditLogs, auditQuery, auditModuleFilter) {
    val q = auditQuery.trim().lowercase()
    data.auditLogs.filter { log ->
      (auditModuleFilter == "ALL" || log.module == auditModuleFilter) &&
        (q.isBlank() || log.summary.lowercase().contains(q) || log.action.lowercase().contains(q) || log.actorEmail.lowercase().contains(q))
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    SecondaryScrollableTabRow(selectedTabIndex = tab) {
      Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(if (isId) "Impor & Ekspor" else "Import & Export") })
      Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("${s.routeAuditLog} (${data.auditLogs.size})") })
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (tab == 0) {
        if (!canImport) {
          item { RoleReadOnlyBanner(data.currentRole.label) }
        }
        item {
          CoopAccentContainer {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              SectionHeader(
                if (isId) "Workbook 11-Sheet & Cadangan JSON" else "11-Sheet Workbook & JSON Backup",
                if (isId) "Kompatibel dengan spreadsheet Excel standar" else "Compatible with standard Excel spreadsheets",
              )
              Text("${if (isId) "Daftar Sheet:" else "Sheets:"} ${MigrationAndExportEngine.SHEET_NAMES.joinToString()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                CoopPillButton(
                  text = if (isId) "Ekspor 11-Sheet" else "Export 11-Sheet",
                  icon = Icons.Filled.CloudDownload,
                  onClick = { xlsExporter.launch("melek_duit_11sheets_${todayIso()}.xls") },
                  modifier = Modifier.weight(1f).testTag("export_11sheet_button"),
                )
                OutlinedButton(
                  onClick = { jsonExporter.launch("melek_duit_backup_${todayIso()}.json") },
                  modifier = Modifier.weight(1f).height(48.dp).testTag("export_json_backup_button"),
                ) {
                  Text(if (isId) "Cadangan JSON" else "JSON Backup")
                }
              }
            }
          }
        }
        item {
          CoopCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              SectionHeader(
                if (isId) "Impor Data CSV (Anggota / COA)" else "Import CSV Data (Members / COA)",
                if (isId) "Menolak .xlsm & .ods; memvalidasi baris sebelum simpan" else "Rejects .xlsm & .ods; validates rows before commit",
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                  onClick = { membersTemplateExporter.launch("sample_members_import.csv") },
                  modifier = Modifier.weight(1f),
                ) { Text(if (isId) "Templat Anggota" else "Members Template") }
                OutlinedButton(
                  onClick = { coaTemplateExporter.launch("sample_coa_import.csv") },
                  modifier = Modifier.weight(1f),
                ) { Text(if (isId) "Templat COA" else "COA Template") }
              }
              OutlinedButton(
                onClick = { importPicker.launch(arrayOf("*/*")) },
                enabled = canImport,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_import_file_button"),
              ) {
                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isId) "Pilih File CSV untuk Pratinjau Validasi" else "Select CSV File for Validation Preview")
              }
              preview?.let { res ->
                Surface(
                  color = if (res.valid) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                  shape = MaterialTheme.shapes.small,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${if (isId) "Berkas" else "File"}: $chosenFileName (${res.format})", style = MaterialTheme.typography.labelLarge)
                    Text("${if (isId) "Terbaca" else "Parsed"}: ${res.sheetCounts.entries.joinToString { "${it.key}: ${it.value}" }}", style = MaterialTheme.typography.bodySmall)
                    res.errors.forEach { err ->
                      Text("${if (isId) "Galat" else "Error"}: $err", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    res.warnings.forEach { w ->
                      Text("${if (isId) "Peringatan" else "Warning"}: $w", style = MaterialTheme.typography.bodySmall)
                    }
                  }
                }
                if (res.valid && canImport) {
                  CoopPillButton(
                    text = if (isId) "Simpan Data Impor Tervalidasi" else "Commit Validated Import",
                    icon = Icons.Filled.TaskAlt,
                    onClick = { pendingImport = res },
                    modifier = Modifier.fillMaxWidth().testTag("commit_import_button"),
                  )
                }
              }
            }
          }
        }
        item { SectionHeader(if (isId) "Riwayat Impor (${data.importLogs.size})" else "Import History (${data.importLogs.size})") }
        if (data.importLogs.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Filled.CloudUpload,
              title = if (isId) "Belum Ada Riwayat Impor" else "No Imports Committed Yet",
              description = if (isId) "Unduh templat Anggota atau COA di atas, isi baris data, lalu pilih file CSV untuk validasi." else "Download a Members or COA template above, fill in rows, and select the CSV file to validate before saving.",
            )
          }
        } else {
          items(data.importLogs.take(10), key = { it.id }) { log ->
            CoopCard {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(log.fileName, style = MaterialTheme.typography.titleSmall)
                  Text("${log.format} • ${log.importedCounts}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusChip(log.status, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
              }
            }
          }
        }
      } else {
        item {
          SectionHeader(
            if (isId) "Jejak Audit Permanen" else "Immutable Audit Trail",
            if (isId) "Mencatat semua aksi buat/ubah/jurnal balik/sahkan antar peran" else "Tracks create/update/reverse/approve actions across roles",
          )
        }
        item {
          SearchFilterField(
            query = auditQuery,
            onQueryChange = { auditQuery = it },
            placeholder = if (isId) "Cari ringkasan audit, aksi, atau petugas" else "Search audit summary, action, or officer email",
          )
        }
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(auditModules) { mod ->
              FilterChip(selected = auditModuleFilter == mod, onClick = { auditModuleFilter = mod }, label = { Text(mod) })
            }
          }
        }
        if (filteredAudit.isEmpty()) {
          val hasFilter = auditQuery.isNotBlank() || auditModuleFilter != "ALL"
          item {
            EmptyStateCard(
              icon = Icons.Filled.History,
              title = if (isId) "Tidak Ada Log Audit Cocok" else "No Matching Audit Logs",
              description = if (isId) "Semua mutasi akuntansi dan tindakan pengurus dicatat otomatis di sini." else "All accounting mutations and administrative actions are automatically logged here.",
              actionLabel = if (hasFilter) s.clearFiltersLabel else null,
              onAction = if (hasFilter) { { auditQuery = ""; auditModuleFilter = "ALL" } } else null,
            )
          }
        } else {
          items(filteredAudit.take(50), key = { it.id }) { log ->
            CoopCard {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("${log.module} • ${log.action}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                  StatusChip(log.actorRole, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(log.summary, style = MaterialTheme.typography.bodySmall)
                Text("${log.actorEmail} • ${log.targetType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
      item { Spacer(Modifier.height(20.dp)) }
    }
  }

  pendingImport?.let { res ->
    ConfirmActionDialog(
      title = if (isId) "Konfirmasi Impor Data?" else "Confirm Data Import?",
      message = if (isId) {
        "Menambahkan ${res.parsedMembers.size} anggota dan ${res.parsedAccounts.size} akun COA dari $chosenFileName."
      } else {
        "Append ${res.parsedMembers.size} members and ${res.parsedAccounts.size} COA accounts from $chosenFileName."
      },
      confirmLabel = if (isId) "Impor" else "Commit Import",
      onConfirm = {
        viewModel.runWrite(
          if (isId) "Diimpor ${res.parsedMembers.size} anggota & ${res.parsedAccounts.size} akun COA."
          else "Imported ${res.parsedMembers.size} members and ${res.parsedAccounts.size} accounts.",
        ) {
          viewModel.writes.executeValidatedImport(
            coopId = coop.id,
            staffUids = coop.staffUids,
            actorRole = data.currentRole.name,
            fileName = chosenFileName,
            format = res.format,
            mode = "APPEND",
            members = res.parsedMembers,
            accounts = res.parsedAccounts,
            warningCount = res.warnings.size,
          )
        }
        pendingImport = null
        preview = null
      },
      onDismiss = { pendingImport = null },
    )
  }
}
