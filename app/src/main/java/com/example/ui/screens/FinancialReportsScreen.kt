@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.todayIso
import com.example.data.model.CalkNote
import com.example.domain.MigrationAndExportEngine
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.BalanceRatioBar
import com.example.ui.components.CoopCard
import com.example.ui.components.CoopModalSheet
import com.example.ui.components.CoopPillButton
import com.example.ui.components.InlineErrorText
import com.example.ui.components.MoneyText
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalCoopStrings

@Composable
fun FinancialReportsScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  val canEditCalk = data.currentRole.canManageGovernance()
  var tab by remember { mutableIntStateOf(0) }
  val tabs = if (isId) {
    listOf("Hasil Usaha (PHU)", "Neraca", "Perubahan Ekuitas", "Arus Kas", "Catatan (CALK)")
  } else {
    listOf("Operating Results", "Balance Sheet", "Equity Changes", "Cash Flow", "CALK Notes")
  }
  var editingNote by remember { mutableStateOf<CalkNote?>(null) }

  val pdfExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          MigrationAndExportEngine.writeFinancialReportPdf(
            outputStream = out,
            coop = data.activeCoop,
            periodName = data.activePeriod?.name ?: s.allPeriodsLabel,
            statements = data.statements,
            overdueLoans = data.loans.filter { it.status == "OVERDUE" },
          )
        } ?: error("Cannot open output stream")
      }.onSuccess {
        viewModel.showMessage(if (isId) "Laporan Keuangan PDF berhasil diekspor." else "Financial Report PDF exported.")
      }.onFailure { err ->
        viewModel.showMessage(if (isId) "Gagal ekspor PDF: ${err.message}" else "PDF export failed: ${err.message}")
      }
    }
  }

  val st = data.statements
  Column(modifier = modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text(s.reportsScreenTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
          if (data.selectedUnitId.isBlank()) (if (isId) "Koperasi Konsolidasi (Eliminasi Antar-Unit)" else "Consolidated Cooperative (Inter-Unit Eliminated)")
          else "${if (isId) "Unit Terpilih" else "Filtered Unit"}: ${data.businessUnits.firstOrNull { it.id == data.selectedUnitId }?.name ?: data.selectedUnitId}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      OutlinedButton(
        onClick = { pdfExporter.launch("coop_financial_report_${todayIso()}.pdf") },
        modifier = Modifier.testTag("export_pdf_report_button"),
      ) {
        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("PDF")
      }
    }

    if (data.businessUnits.isNotEmpty()) {
      LazyRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item {
          FilterChip(
            selected = data.selectedUnitId.isBlank(),
            onClick = { viewModel.selectUnitFilter("") },
            label = { Text(s.consolidatedLabel) },
          )
        }
        items(data.businessUnits, key = { it.id }) { u ->
          FilterChip(
            selected = data.selectedUnitId == u.id,
            onClick = { viewModel.selectUnitFilter(u.id) },
            label = { Text(u.code) },
          )
        }
      }
    }

    SecondaryScrollableTabRow(selectedTabIndex = tab) {
      tabs.forEachIndexed { idx, label -> Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label) }) }
    }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      when (tab) {
        0 -> {
          val revLabel = if (isId) "Total Pendapatan Bersih" else "Total Net Revenue"
          val grossLabel = if (isId) "Laba Kotor (Bruto)" else "Gross Profit"
          val netShuLabel = if (isId) "SHU Bersih (Sisa Hasil Usaha)" else "Net SHU (Sisa Hasil Usaha)"
          item {
            StatementCard(
              title = if (isId) "Perhitungan Hasil Usaha (PHU)" else "Perhitungan Hasil Usaha (Operating Results)",
              rows = if (isId) listOf(
                "Pendapatan Penjualan" to st.salesRevenue,
                "Pendapatan Jasa & Klinik" to st.serviceRevenue,
                "Pendapatan Bunga Pinjaman & Admin" to st.interestRevenue,
                "Pendapatan Lain-lain" to st.otherRevenue,
                "Dikurangi: Retur Penjualan" to -st.salesReturns,
                revLabel to st.totalRevenue,
                "Dikurangi: Harga Pokok Penjualan (HPP)" to -st.cogs,
                grossLabel to st.grossProfit,
                "Dikurangi: Biaya Operasional & Penyusutan" to -st.operatingExpenses,
                "Dikurangi: Beban Tata Kelola Koperasi" to -st.cooperativeExpenses,
                "SHU Sebelum Pajak" to st.shuBeforeTax,
                "Dikurangi: Beban Pajak Penghasilan" to -st.taxExpenses,
                netShuLabel to st.netShu,
              ) else listOf(
                "Sales Revenue" to st.salesRevenue,
                "Service & Clinic Revenue" to st.serviceRevenue,
                "Loan Interest & Admin Revenue" to st.interestRevenue,
                "Other Revenue" to st.otherRevenue,
                "Less: Sales Returns" to -st.salesReturns,
                revLabel to st.totalRevenue,
                "Less: Cost of Goods Sold (COGS)" to -st.cogs,
                grossLabel to st.grossProfit,
                "Less: Operating & Depreciation Expenses" to -st.operatingExpenses,
                "Less: Cooperative Governance Expenses" to -st.cooperativeExpenses,
                "SHU Before Tax" to st.shuBeforeTax,
                "Less: Income Tax Expense" to -st.taxExpenses,
                netShuLabel to st.netShu,
              ),
              highlightRows = setOf(revLabel, grossLabel, netShuLabel),
            )
          }
        }
        1 -> {
          val totalCurrAssets = if (isId) "Total Aset Lancar" else "Total Current Assets"
          val totalAssetsLabel = if (isId) "TOTAL ASET" else "TOTAL ASSETS"
          val totalLiabLabel = if (isId) "Total Kewajiban" else "Total Liabilities"
          val totalEqLabel = if (isId) "Total Ekuitas" else "Total Equity"
          val totalLiabEqLabel = if (isId) "TOTAL KEWAJIBAN + EKUITAS" else "TOTAL LIABILITIES + EQUITY"
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                if (isId) "Persamaan Akuntansi (Aset = Kewajiban + Ekuitas)" else "Accounting Equation (A = L + E)",
                style = MaterialTheme.typography.labelLarge,
              )
              StatusChip(
                text = if (st.isBalanced) (if (isId) "Seimbang" else "Balanced") else (if (isId) "Tidak Seimbang" else "Out of Balance"),
                icon = if (st.isBalanced) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                containerColor = if (st.isBalanced) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                contentColor = if (st.isBalanced) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
          item {
            BalanceRatioBar(
              leftLabel = totalLiabLabel,
              leftAmount = st.totalLiabilities,
              rightLabel = totalEqLabel,
              rightAmount = st.totalEquity,
              leftColor = MaterialTheme.colorScheme.tertiary,
              rightColor = MaterialTheme.colorScheme.secondary,
            )
          }
          item {
            StatementCard(
              title = if (isId) "Neraca — Aset (Harta)" else "Balance Sheet (Neraca) — Assets",
              rows = if (isId) listOf(
                "Kas Tunai" to st.cashBalance,
                "Saldo Bank" to st.bankBalance,
                "Piutang & Pinjaman Anggota (Bersih)" to st.receivablesNet,
                "Persediaan Barang Dagang" to st.inventoryBalance,
                "Biaya Dibayar di Muka & Lainnya" to st.otherCurrentAssets,
                totalCurrAssets to st.totalCurrentAssets,
                "Aset Tetap (Harga Perolehan)" to st.fixedAssetsGross,
                "Dikurangi: Akumulasi Penyusutan" to -st.accumulatedDep,
                "Nilai Buku Aset Tetap" to st.fixedAssetsNet,
                totalAssetsLabel to st.totalAssets,
              ) else listOf(
                "Cash on Hand" to st.cashBalance,
                "Bank Balances" to st.bankBalance,
                "Receivables & Member Loans (Net)" to st.receivablesNet,
                "Merchandise Inventory" to st.inventoryBalance,
                "Prepaid & Accrued Assets" to st.otherCurrentAssets,
                totalCurrAssets to st.totalCurrentAssets,
                "Fixed Assets (Gross Cost)" to st.fixedAssetsGross,
                "Less: Accumulated Depreciation" to -st.accumulatedDep,
                "Net Fixed Assets" to st.fixedAssetsNet,
                totalAssetsLabel to st.totalAssets,
              ),
              highlightRows = setOf(totalCurrAssets, totalAssetsLabel),
            )
          }
          item {
            StatementCard(
              title = if (isId) "Kewajiban & Ekuitas Koperasi" else "Liabilities & Cooperative Equity",
              rows = if (isId) listOf(
                "Simpanan Sukarela Anggota" to st.voluntarySavingsLiab,
                "Hutang SHU Anggota & Dana-Dana" to st.shuPayableLiab,
                "Hutang Jangka Pendek Lainnya" to (st.shortTermLiabilities - st.voluntarySavingsLiab - st.shuPayableLiab),
                "Pinjaman Jangka Panjang (Bank/LPDB)" to st.longTermLiabilities,
                totalLiabLabel to st.totalLiabilities,
                "Simpanan Pokok Anggota" to st.principalSavingsEq,
                "Simpanan Wajib Anggota" to st.mandatorySavingsEq,
                "Dana Cadangan Koperasi" to st.reservesEq,
                "Hibah & Modal Penyertaan" to st.otherCapitalEq,
                "SHU Belum Dibagi (Lalu & Berjalan)" to (st.retainedShuEq + st.netShu),
                totalEqLabel to st.totalEquity,
                totalLiabEqLabel to (st.totalLiabilities + st.totalEquity),
              ) else listOf(
                "Voluntary Member Savings" to st.voluntarySavingsLiab,
                "SHU Payable to Members & Funds" to st.shuPayableLiab,
                "Other Short-Term Payables" to (st.shortTermLiabilities - st.voluntarySavingsLiab - st.shuPayableLiab),
                "Long-Term External Loans (Bank/LPDB)" to st.longTermLiabilities,
                totalLiabLabel to st.totalLiabilities,
                "Principal Savings (Simpanan Pokok)" to st.principalSavingsEq,
                "Mandatory Savings (Simpanan Wajib)" to st.mandatorySavingsEq,
                "Cooperative Reserves (Dana Cadangan)" to st.reservesEq,
                "Grants & Other Capital" to st.otherCapitalEq,
                "Undistributed Prior & Current SHU" to (st.retainedShuEq + st.netShu),
                totalEqLabel to st.totalEquity,
                totalLiabEqLabel to (st.totalLiabilities + st.totalEquity),
              ),
              highlightRows = setOf(totalLiabLabel, totalEqLabel, totalLiabEqLabel),
            )
          }
        }
        2 -> {
          val endEqLabel = if (isId) "Saldo Akhir Total Ekuitas" else "Ending Total Equity"
          item {
            StatementCard(
              title = if (isId) "Laporan Perubahan Ekuitas" else "Statement of Changes in Equity",
              rows = if (isId) listOf(
                "Saldo Simpanan Pokok" to st.principalSavingsEq,
                "Saldo Simpanan Wajib" to st.mandatorySavingsEq,
                "Dana Cadangan Koperasi" to st.reservesEq,
                "Hibah & Modal Investasi" to st.otherCapitalEq,
                "SHU Lalu Belum Dibagi" to st.retainedShuEq,
                "SHU Bersih Periode Berjalan" to st.netShu,
                endEqLabel to st.totalEquity,
              ) else listOf(
                "Principal Savings Balance" to st.principalSavingsEq,
                "Mandatory Savings Balance" to st.mandatorySavingsEq,
                "Cooperative Reserves" to st.reservesEq,
                "Grants & Investment Capital" to st.otherCapitalEq,
                "Prior Undistributed SHU" to st.retainedShuEq,
                "Current Period Net SHU" to st.netShu,
                endEqLabel to st.totalEquity,
              ),
              highlightRows = setOf(endEqLabel),
            )
          }
        }
        3 -> {
          val netCfLabel = if (isId) "Kenaikan/Penurunan Kas & Bank" else "Net Change in Cash & Bank"
          val endCashLabel = if (isId) "Saldo Akhir Kas & Bank" else "Ending Cash & Bank Balance"
          item {
            StatementCard(
              title = if (isId) "Laporan Arus Kas (Derivasi Buku Besar)" else "Statement of Cash Flows (Direct Ledger Derivation)",
              rows = if (isId) listOf(
                "Arus Kas Bersih Aktivitas Operasi" to st.operatingCashFlow,
                "Arus Kas Bersih Aktivitas Investasi" to st.investingCashFlow,
                "Arus Kas Bersih Aktivitas Pendanaan" to st.financingCashFlow,
                netCfLabel to st.netCashFlow,
                endCashLabel to (st.cashBalance + st.bankBalance),
              ) else listOf(
                "Net Cash from Operating Activities" to st.operatingCashFlow,
                "Net Cash from Investing Activities" to st.investingCashFlow,
                "Net Cash from Financing Activities" to st.financingCashFlow,
                netCfLabel to st.netCashFlow,
                endCashLabel to (st.cashBalance + st.bankBalance),
              ),
              highlightRows = setOf(netCfLabel, endCashLabel),
            )
          }
        }
        else -> {
          if (!canEditCalk) {
            item { RoleReadOnlyBanner(data.currentRole.label) }
          }
          items(data.calkNotes, key = { it.id }) { note ->
            CoopCard {
              Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(note.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                  if (canEditCalk) {
                    IconButton(onClick = { editingNote = note }) { Icon(Icons.Filled.Edit, contentDescription = s.editLabel) }
                  }
                }
                Text(note.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
      item { Spacer(Modifier.height(20.dp)) }
    }
  }

  editingNote?.let { note ->
    var title by remember(note.id) { mutableStateOf(note.title) }
    var content by remember(note.id) { mutableStateOf(note.content) }
    var submitted by remember(note.id) { mutableStateOf(false) }
    val valid = title.trim().length >= 2

    CoopModalSheet(
      title = if (isId) "Ubah Catatan CALK" else "Edit CALK Note",
      onDismiss = { editingNote = null },
      footer = {
        CoopPillButton(
          text = s.saveLabel,
          onClick = {
            submitted = true
            if (valid) {
              viewModel.runWrite(if (isId) "Catatan CALK diperbarui." else "CALK note updated.") {
                viewModel.writes.saveCalkNote(note.copy(title = title.trim(), content = content.trim()), data.currentRole.name)
              }
              editingNote = null
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )
      },
    ) {
      OutlinedTextField(title, { title = it }, label = { Text(if (isId) "Judul Bagian *" else "Section Title *") }, isError = submitted && !valid, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(content, { content = it }, label = { Text(if (isId) "Isi Pengungkapan" else "Disclosure Content") }, minLines = 4, modifier = Modifier.fillMaxWidth())
      if (submitted && !valid) InlineErrorText(if (isId) "Judul bagian minimal 2 karakter." else "Section title requires at least 2 characters.")
    }
  }
}

@Composable
private fun StatementCard(
  title: String,
  rows: List<Pair<String, Long>>,
  highlightRows: Set<String>,
) {
  CoopCard {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
      HorizontalDivider()
      rows.forEach { (label, value) ->
        val isHi = label in highlightRows
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(
            label,
            style = if (isHi) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
            fontWeight = if (isHi) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
          )
          MoneyText(
            value,
            fontWeight = if (isHi) FontWeight.Bold else FontWeight.Medium,
            color = if (isHi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}
