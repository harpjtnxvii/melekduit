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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.core.isValidIsoDate
import com.example.core.todayIso
import com.example.data.model.CalendarTask
import com.example.data.model.CoopRole
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.BarChartPoint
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
import com.example.ui.components.SimpleBarChartCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalCoopStrings

@Composable
fun AnalysisScreen(
  data: CoopWorkspaceData,
  modifier: Modifier = Modifier,
) {
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var tab by remember { mutableIntStateOf(0) }
  val tabs = if (isId) {
    listOf("Ringkasan", "5 Rasio Keuangan", "Kinerja Unit", "Anggaran vs Aktual", "Diagnosa")
  } else {
    listOf("Overview", "5 Financial Ratios", "Unit Performance", "Budget vs Actual", "Diagnosis")
  }

  Column(modifier = modifier.fillMaxSize()) {
    SecondaryScrollableTabRow(selectedTabIndex = tab) {
      tabs.forEachIndexed { idx, label -> Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label) }) }
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      when (tab) {
        0 -> {
          item {
            SimpleBarChartCard(
              title = if (isId) "Ringkasan Kesehatan Koperasi" else "Cooperative Health Overview",
              points = listOf(
                BarChartPoint(if (isId) "Aset" else "Assets", data.statements.totalAssets, MaterialTheme.colorScheme.primary),
                BarChartPoint(if (isId) "Kewajiban" else "Liabilities", data.statements.totalLiabilities, MaterialTheme.colorScheme.tertiary),
                BarChartPoint(if (isId) "Ekuitas" else "Equity", data.statements.totalEquity, MaterialTheme.colorScheme.secondary),
                BarChartPoint(if (isId) "SHU Bersih" else "Net SHU", data.statements.netShu.coerceAtLeast(0L), MaterialTheme.colorScheme.primary),
              ),
            )
          }
          item { SectionHeader(if (isId) "Rasio Kunci Utama" else "Top Key Ratios") }
          items(data.ratios.take(3), key = { it.name }) { r ->
            RatioCard(r, isId)
          }
        }
        1 -> {
          items(data.ratios, key = { it.name }) { r -> RatioCard(r, isId) }
        }
        2 -> {
          items(data.unitPerformances, key = { it.unit.id }) { up ->
            CoopCard {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("${up.unit.code} — ${up.unit.name}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                  Text(
                    String.format(if (isId) "%.1f%% porsi" else "%.1f%% share", up.contributionPct),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("${if (isId) "Pend:" else "Rev:"} ${formatIdr(up.revenue)}", style = MaterialTheme.typography.bodySmall)
                  Text("${if (isId) "Beban:" else "Exp:"} ${formatIdr(up.expenses)}", style = MaterialTheme.typography.bodySmall)
                  MoneyText(up.shu, color = if (up.shu >= 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                }
              }
            }
          }
        }
        3 -> {
          val rapb = data.budgets.filter { it.kind == "RAPB" }
          if (rapb.isEmpty()) {
            item {
              EmptyStateCard(
                Icons.Filled.HealthAndSafety,
                if (isId) "Belum Ada Target Anggaran RAPB" else "No RAPB Budget Targets",
                if (isId) "Tambahkan item RAPB pada menu Anggaran & RAPB untuk membandingkan realisasi." else "Add RAPB items in Budgeting & Targets to compare against actual ledger totals.",
              )
            }
          } else {
            items(rapb, key = { it.id }) { b ->
              val actual = if (b.category == "REVENUE") data.statements.totalRevenue else data.statements.cogs + data.statements.operatingExpenses + data.statements.cooperativeExpenses
              CoopCard {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("${b.title} (${b.category})", style = MaterialTheme.typography.titleSmall)
                  Text(
                    if (isId) "Rencana: ${formatIdr(b.plannedAmount)} • Aktual: ${formatIdr(actual)} • Selisih: ${formatIdr(actual - b.plannedAmount)}"
                    else "Planned: ${formatIdr(b.plannedAmount)} • Actual: ${formatIdr(actual)} • Variance: ${formatIdr(actual - b.plannedAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }
            }
          }
        }
        else -> {
          items(data.diagnoses, key = { it.title }) { d ->
            CoopCard {
              Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(d.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                  StatusChip(
                    text = d.severity,
                    icon = when (d.severity) {
                      "CRITICAL" -> Icons.Filled.ErrorOutline
                      "WARNING" -> Icons.Filled.Warning
                      else -> Icons.Filled.CheckCircle
                    },
                    containerColor = when (d.severity) {
                      "CRITICAL" -> MaterialTheme.colorScheme.errorContainer
                      "WARNING" -> MaterialTheme.colorScheme.tertiaryContainer
                      else -> MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = when (d.severity) {
                      "CRITICAL" -> MaterialTheme.colorScheme.onErrorContainer
                      "WARNING" -> MaterialTheme.colorScheme.onTertiaryContainer
                      else -> MaterialTheme.colorScheme.onSecondaryContainer
                    },
                  )
                }
                Text(d.explanation, style = MaterialTheme.typography.bodySmall)
                Text(d.indicatorDetail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              }
            }
          }
        }
      }
      item { Spacer(Modifier.height(20.dp)) }
    }
  }
}

@Composable
private fun RatioCard(r: com.example.domain.FinancialRatioMetric, isId: Boolean) {
  CoopCard {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(r.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(r.valueDisplay, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
      }
      Text("${if (isId) "Rumus:" else "Formula:"} ${r.formula}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text("${r.interpretation} (${r.periodLabel} • ${r.dataSource})", style = MaterialTheme.typography.bodySmall)
    }
  }
}

@Composable
fun RatChecklistScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val coop = data.activeCoop ?: return
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canEdit = data.currentRole.canManageGovernance()
  var tab by remember { mutableIntStateOf(0) }
  var taskFilter by remember { mutableStateOf("ALL") }
  var showAddTask by remember { mutableStateOf(false) }

  val doneCount = data.ratChecklist.count { it.completed }
  val totalCount = data.ratChecklist.size.coerceAtLeast(1)
  val readiness = (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
  val filteredTasks = remember(data.calendarTasks, taskFilter) {
    when (taskFilter) {
      "PENDING" -> data.calendarTasks.filter { !it.completed }
      "DONE" -> data.calendarTasks.filter { it.completed }
      else -> data.calendarTasks
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    SecondaryScrollableTabRow(selectedTabIndex = tab) {
      Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(if (isId) "Kesiapan RAT (${(readiness * 100).toInt()}%)" else "RAT Readiness (${(readiness * 100).toInt()}%)") })
      Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(if (isId) "Kalender Akuntansi" else "Accounting Calendar") }, modifier = Modifier.testTag("calendar_tasks_tab"))
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      if (!canEdit) {
        item { RoleReadOnlyBanner(data.currentRole.label) }
      }
      if (tab == 0) {
        item {
          CoopAccentContainer {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                if (isId) "Kesiapan RAT: $doneCount / ${data.ratChecklist.size} Selesai" else "RAT Readiness: $doneCount / ${data.ratChecklist.size} Completed",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              LinearProgressIndicator(progress = { readiness }, modifier = Modifier.fillMaxWidth())
            }
          }
        }
        items(data.ratChecklist, key = { it.id }) { item ->
          val isAuto = item.autoCheckKey.startsWith("AUTO_")
          CoopCard {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = item.completed,
                enabled = canEdit && !isAuto,
                onCheckedChange = { checked ->
                  viewModel.runWrite(if (isId) "Checklist RAT diperbarui." else "RAT item updated.") {
                    viewModel.writes.saveRatChecklistItem(item.copy(completed = checked), data.currentRole.name)
                  }
                },
              )
              Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text("${item.code} — ${item.title}", style = MaterialTheme.typography.titleSmall)
                Text(
                  "${item.category} • ${if (isAuto) (if (isId) "Otomatis" else "Auto-Checked") else "Manual"} • ${if (isId) "Batas" else "Due"} ${formatDateId(item.deadline)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              StatusChip(
                text = if (item.completed) (if (isId) "SIAP" else "READY") else (if (isId) "TUNDA" else "PENDING"),
                icon = if (item.completed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                containerColor = if (item.completed) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = if (item.completed) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
          }
        }
      } else {
        item {
          SectionHeader(
            if (isId) "Jadwal Tugas Akuntansi" else "Accounting Schedule",
            if (isId) "Pantau tugas rutin bulanan, triwulanan & tahunan" else "Track monthly, quarterly & annual deadlines",
            action = {
              if (canEdit) {
                OutlinedButton(onClick = { showAddTask = true }, modifier = Modifier.testTag("add_calendar_task_button")) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Text(if (isId) "Tambah Jadwal" else "Add Task")
                }
              }
            },
          )
        }
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL", "PENDING", "DONE").forEach { f ->
              val label = when (f) {
                "PENDING" -> if (isId) "Belum Selesai" else "Pending"
                "DONE" -> if (isId) "Selesai" else "Done"
                else -> if (isId) "Semua" else "All"
              }
              FilterChip(
                selected = taskFilter == f,
                onClick = { taskFilter = f },
                label = { Text(label) },
                modifier = Modifier.testTag("calendar_filter_$f"),
              )
            }
          }
        }
        if (filteredTasks.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Filled.CheckCircle,
              title = if (isId) "Belum Ada Jadwal" else "No Calendar Tasks",
              description = if (isId) "Tambahkan pengingat tutup buku atau laporan pajak koperasi." else "Add reminders for book closing or cooperative reporting.",
              actionLabel = if (taskFilter != "ALL") s.clearFiltersLabel else null,
              onAction = if (taskFilter != "ALL") { { taskFilter = "ALL" } } else null,
            )
          }
        } else {
          items(filteredTasks, key = { it.id }) { task ->
            CoopCard {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                  checked = task.completed,
                  enabled = canEdit,
                  onCheckedChange = { checked ->
                    viewModel.runWrite(if (isId) "Jadwal diperbarui." else "Calendar task updated.") {
                      viewModel.writes.saveCalendarTask(task.copy(completed = checked), data.currentRole.name)
                    }
                  },
                )
                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                  Text("${task.frequency} — ${task.title}", style = MaterialTheme.typography.titleSmall)
                  Text(
                    "${if (isId) "PJ:" else "Assigned:"} ${task.assignedRole} • ${if (isId) "Batas" else "Due"} ${formatDateId(task.dueDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusChip(
                  text = if (task.completed) (if (isId) "SELESAI" else "DONE") else (if (isId) "AKTIF" else "OPEN"),
                  containerColor = if (task.completed) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                  contentColor = if (task.completed) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }
      item { Spacer(Modifier.height(20.dp)) }
    }
  }

  if (showAddTask) {
    var title by remember { mutableStateOf("") }
    var freq by remember { mutableStateOf("MONTHLY") }
    var assigned by remember { mutableStateOf(CoopRole.TREASURER.name) }
    var dueDate by remember { mutableStateOf(todayIso()) }
    var submitted by remember { mutableStateOf(false) }

    val titleValid = title.trim().length >= 3
    val dateValid = isValidIsoDate(dueDate.trim())
    val valid = titleValid && dateValid

    CoopModalSheet(
      title = if (isId) "Tambah Jadwal Akuntansi" else "Add Accounting Task",
      subtitle = coop.name,
      onDismiss = { showAddTask = false },
      footer = {
        InlineErrorText(
          if (submitted && !valid) {
            when {
              !titleValid -> if (isId) "Nama tugas minimal 3 karakter." else "Task title must be at least 3 characters."
              else -> if (isId) "Format tanggal harus yyyy-MM-dd." else "Due date must use yyyy-MM-dd format."
            }
          } else {
            null
          },
        )
        CoopPillButton(
          text = s.saveLabel,
          onClick = {
            submitted = true
            if (valid) {
              val task = CalendarTask(
                coopId = coop.id,
                staffUids = coop.staffUids,
                title = title.trim(),
                frequency = freq,
                dueDate = dueDate.trim(),
                assignedRole = assigned,
              )
              viewModel.runWrite(if (isId) "Jadwal baru disimpan." else "Calendar task saved.") {
                viewModel.writes.saveCalendarTask(task, data.currentRole.name)
              }
              showAddTask = false
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("save_calendar_task_button"),
        )
      },
    ) {
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text(if (isId) "Nama Tugas *" else "Task Title *") },
        isError = submitted && !titleValid,
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("calendar_task_title_input"),
      )
      DropdownSelector(
        label = if (isId) "Frekuensi" else "Frequency",
        selectedLabel = freq,
        options = listOf("MONTHLY", "QUARTERLY", "ANNUAL"),
        optionLabel = { it },
        onSelect = { freq = it },
      )
      DropdownSelector(
        label = if (isId) "Penanggung Jawab" else "Assigned Role",
        selectedLabel = assigned,
        options = listOf(CoopRole.TREASURER.name, CoopRole.CHAIRMAN.name, CoopRole.SECRETARY.name, CoopRole.SUPERVISOR.name, CoopRole.SUPER_ADMIN.name),
        optionLabel = { it },
        onSelect = { assigned = it },
      )
      OutlinedTextField(
        value = dueDate,
        onValueChange = { dueDate = it },
        label = { Text(if (isId) "Batas Waktu (yyyy-MM-dd) *" else "Due Date (yyyy-MM-dd) *") },
        isError = submitted && !dateValid,
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("calendar_task_date_input"),
      )
    }
  }
}
