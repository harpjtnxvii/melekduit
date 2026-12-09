package com.example.domain

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.data.model.Account
import com.example.data.model.BudgetItem
import com.example.data.model.Cooperative
import com.example.data.model.FixedAsset
import com.example.data.model.JournalEntry
import com.example.data.model.Member
import com.example.data.model.MemberLoan
import com.example.data.model.SavingsMutation
import com.example.data.model.ShuPeriod
import java.io.OutputStream

data class MigrationPreviewResult(
  val valid: Boolean,
  val format: String,
  val sheetCounts: Map<String, Int>,
  val errors: List<String>,
  val warnings: List<String>,
  val parsedAccounts: List<Account> = emptyList(),
  val parsedMembers: List<Member> = emptyList(),
)

object MigrationAndExportEngine {

  val SHEET_NAMES = listOf(
    "Profile",
    "Accounts",
    "Journals",
    "Members",
    "Member Mutations",
    "Fixed Assets",
    "Targets",
    "RAPB",
    "Business RAB",
    "Projections",
    "SHU Allocations",
  )

  fun validateImportFilename(fileName: String): String? {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when (ext) {
      "xlsx", "xls", "csv" -> null
      "xlsm", "ods" -> "Unsupported format '.$ext'. Please convert to CSV, XLS (SpreadsheetML), or XLSX before importing."
      else -> "Unsupported file extension '.$ext'. Only CSV, XLS, and XLSX are accepted."
    }
  }

  fun build11SheetSpreadsheetXml(
    coop: Cooperative?,
    accounts: List<Account>,
    journals: List<JournalEntry>,
    members: List<Member>,
    mutations: List<SavingsMutation>,
    assets: List<FixedAsset>,
    budgets: List<BudgetItem>,
    shuPeriods: List<ShuPeriod>,
  ): String {
    fun esc(v: String) = v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    fun row(cells: List<String>): String = buildString {
      append("<Row>")
      for (c in cells) {
        append("<Cell><Data ss:Type=\"String\">${esc(c)}</Data></Cell>")
      }
      append("</Row>")
    }

    val sheets = listOf(
      "Profile" to listOf(
        listOf("CoopName", "LegalNo", "Address", "Phone", "Email", "StartDate", "DefaultPrincipal", "DefaultMandatory"),
        listOf(
          coop?.name ?: "Koperasi Contoh",
          coop?.legalNo ?: "AHU-001",
          coop?.address ?: "Jl. Koperasi No. 1",
          coop?.phone ?: "08123456789",
          coop?.email ?: "info@koperasi.id",
          coop?.startDate ?: "2026-01-01",
          (coop?.defaultPrincipalSavings ?: 100000L).toString(),
          (coop?.defaultMandatorySavings ?: 50000L).toString(),
        ),
      ),
      "Accounts" to (listOf(listOf("Code", "Name", "Category", "Subcategory", "Role", "NormalBalance", "Contra")) +
        accounts.map { listOf(it.code, it.name, it.category, it.subcategory, it.role, it.normalBalance, it.contraAccount.toString()) }),
      "Journals" to (listOf(listOf("JournalNo", "Type", "Date", "Description", "TotalDebit", "TotalCredit", "Status")) +
        journals.map { listOf(it.journalNo, it.journalType, it.entryDate, it.description, it.totalDebit.toString(), it.totalCredit.toString(), it.status) }),
      "Members" to (listOf(listOf("MemberNo", "FullName", "JoinDate", "Status", "Principal", "Mandatory", "Voluntary", "OutstandingLoan")) +
        members.map { listOf(it.memberNo, it.fullName, it.joinDate, it.status, it.principalBalance.toString(), it.mandatoryBalance.toString(), it.voluntaryBalance.toString(), it.outstandingLoan.toString()) }),
      "Member Mutations" to (listOf(listOf("Date", "MemberName", "Type", "Direction", "Amount", "ReferenceNo")) +
        mutations.map { listOf(it.mutationDate, it.memberName, it.savingsType, it.direction, it.amount.toString(), it.referenceNo) }),
      "Fixed Assets" to (listOf(listOf("AssetCode", "Name", "Category", "AcquisitionDate", "Cost", "Residual", "LifeMonths", "AccumDep", "Status")) +
        assets.map { listOf(it.assetCode, it.name, it.category, it.acquisitionDate, it.acquisitionCost.toString(), it.residualValue.toString(), it.usefulLifeMonths.toString(), it.accumulatedDep.toString(), it.status) }),
      "Targets" to (listOf(listOf("Year", "Title", "PlannedAmount", "Notes")) +
        budgets.filter { it.kind == "TARGET" }.map { listOf(it.periodYear.toString(), it.title, it.plannedAmount.toString(), it.notes) }),
      "RAPB" to (listOf(listOf("Year", "Category", "Title", "PlannedAmount")) +
        budgets.filter { it.kind == "RAPB" }.map { listOf(it.periodYear.toString(), it.category, it.title, it.plannedAmount.toString()) }),
      "Business RAB" to (listOf(listOf("Year", "UnitId", "Title", "Qty", "UnitPrice", "PlannedAmount", "FundingSource")) +
        budgets.filter { it.kind == "RAB" }.map { listOf(it.periodYear.toString(), it.unitId, it.title, it.quantity.toString(), it.unitPrice.toString(), it.plannedAmount.toString(), it.fundingSource) }),
      "Projections" to (listOf(listOf("Year", "UnitId", "Title", "PlannedAmount", "GrowthPct")) +
        budgets.filter { it.kind == "PROJECTION" }.map { listOf(it.periodYear.toString(), it.unitId, it.title, it.plannedAmount.toString(), it.growthRatePct.toString()) }),
      "SHU Allocations" to (listOf(listOf("Year", "Code", "Label", "PercentBps", "AllocatedAmount")) +
        shuPeriods.flatMap { sp -> sp.allocations.map { a -> listOf(sp.periodYear.toString(), a.code, a.label, a.percentBps.toString(), a.allocatedAmount.toString()) } }),
    )

    return buildString {
      append("<?xml version=\"1.0\"?>\n")
      append("<?mso-application progid=\"Excel.Sheet\"?>\n")
      append("<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">\n")
      for ((sheetName, rows) in sheets) {
        append("<Worksheet ss:Name=\"${esc(sheetName)}\"><Table>\n")
        for (r in rows) append(row(r)).append('\n')
        append("</Table></Worksheet>\n")
      }
      append("</Workbook>")
    }
  }

  private fun splitCsvLine(line: String): List<String> {
    val result = mutableListOf<String>()
    val sb = StringBuilder()
    var inQuotes = false
    for (ch in line) {
      when {
        ch == '"' -> inQuotes = !inQuotes
        ch == ',' && !inQuotes -> {
          result += sb.toString().trim()
          sb.clear()
        }
        else -> sb.append(ch)
      }
    }
    result += sb.toString().trim()
    return result
  }

  fun parseCsvImportPreview(
    fileName: String,
    csvText: String,
    coopId: String,
    staffUids: List<String>,
    existingMembers: List<Member>,
    existingAccounts: List<Account> = emptyList(),
  ): MigrationPreviewResult {
    val extError = validateImportFilename(fileName)
    if (extError != null) {
      return MigrationPreviewResult(false, "UNSUPPORTED", emptyMap(), listOf(extError), emptyList())
    }
    val lines = csvText.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (lines.size < 2) {
      return MigrationPreviewResult(false, "CSV", emptyMap(), listOf("File is empty or missing header row."), emptyList())
    }

    val header = splitCsvLine(lines.first()).map { it.lowercase() }
    val errors = mutableListOf<String>()
    val warnings = mutableListOf<String>()
    val membersOut = mutableListOf<Member>()
    val accountsOut = mutableListOf<Account>()
    val seenMemberNos = existingMembers.map { it.memberNo.lowercase() }.toMutableSet()
    val seenAccountCodes = existingAccounts.map { it.code.lowercase() }.toMutableSet()

    if ("memberno" in header && "fullname" in header) {
      val idxNo = header.indexOf("memberno")
      val idxName = header.indexOf("fullname")
      val idxPhone = header.indexOf("phone")
      val idxAddr = header.indexOf("address")
      val idxDate = header.indexOf("joindate")
      val idxPrin = listOf("principalbalance", "principal").firstNotNullOfOrNull { k -> header.indexOf(k).takeIf { it >= 0 } } ?: -1
      val idxMand = listOf("mandatorybalance", "mandatory").firstNotNullOfOrNull { k -> header.indexOf(k).takeIf { it >= 0 } } ?: -1
      val idxVol = listOf("voluntarybalance", "voluntary").firstNotNullOfOrNull { k -> header.indexOf(k).takeIf { it >= 0 } } ?: -1
      lines.drop(1).forEachIndexed { idx, line ->
        val cols = splitCsvLine(line)
        val no = cols.getOrNull(idxNo).orEmpty()
        val name = cols.getOrNull(idxName).orEmpty()
        val rawPhone = cols.getOrNull(idxPhone).orEmpty()
        val rawDate = cols.getOrNull(idxDate).orEmpty()
        if (no.isBlank() || name.isBlank()) {
          errors += "Row ${idx + 2}: MemberNo and FullName are required."
        } else if (!seenMemberNos.add(no.lowercase())) {
          warnings += "Row ${idx + 2}: Duplicate MemberNo '$no' skipped."
        } else if (rawDate.isNotBlank() && !com.example.core.isValidIsoDate(rawDate)) {
          errors += "Row ${idx + 2}: Invalid JoinDate '$rawDate' (expected yyyy-MM-dd)."
        } else if (rawPhone.isNotBlank() && !com.example.core.isValidPhoneOrBlank(rawPhone)) {
          errors += "Row ${idx + 2}: Invalid Phone '$rawPhone'."
        } else {
          val (prinOk, prin) = com.example.core.parseCsvOptionalNonNegativeLong(cols.getOrNull(idxPrin))
          val (mandOk, mand) = com.example.core.parseCsvOptionalNonNegativeLong(cols.getOrNull(idxMand))
          val (volOk, vol) = com.example.core.parseCsvOptionalNonNegativeLong(cols.getOrNull(idxVol))
          if (!prinOk || !mandOk || !volOk) {
            errors += "Row ${idx + 2}: Savings amounts must be non-negative integers."
          } else {
            membersOut += Member(
              coopId = coopId,
              staffUids = staffUids,
              memberNo = no,
              fullName = name,
              phone = rawPhone,
              address = cols.getOrNull(idxAddr).orEmpty(),
              joinDate = rawDate.ifBlank { com.example.core.todayIso() },
              status = "ACTIVE",
              principalBalance = prin,
              mandatoryBalance = mand,
              voluntaryBalance = vol,
            )
          }
        }
      }
    } else if ("code" in header && "name" in header && "category" in header) {
      val idxCode = header.indexOf("code")
      val idxName = header.indexOf("name")
      val idxCat = header.indexOf("category")
      val idxSub = header.indexOf("subcategory")
      lines.drop(1).forEachIndexed { idx, line ->
        val cols = splitCsvLine(line)
        val code = cols.getOrNull(idxCode).orEmpty()
        val name = cols.getOrNull(idxName).orEmpty()
        val cat = cols.getOrNull(idxCat).orEmpty().uppercase()
        if (code.length < 2 || name.length < 2 || cat !in listOf("ASSET", "LIABILITY", "EQUITY", "REVENUE", "EXPENSE")) {
          errors += "Row ${idx + 2}: Invalid COA code, name, or category '$cat'."
        } else if (!seenAccountCodes.add(code.lowercase())) {
          warnings += "Row ${idx + 2}: Duplicate Account code '$code' skipped."
        } else {
          val normal = if (cat in listOf("ASSET", "EXPENSE")) "DEBIT" else "CREDIT"
          accountsOut += Account(
            coopId = coopId,
            staffUids = staffUids,
            code = code,
            name = name,
            category = cat,
            subcategory = cols.getOrNull(idxSub).orEmpty(),
            normalBalance = normal,
            status = "ACTIVE",
          )
        }
      }
    } else {
      errors += "Unrecognized CSV columns. Expected MemberNo,FullName or Code,Name,Category."
    }

    val counts = mapOf("Members" to membersOut.size, "Accounts" to accountsOut.size)
    return MigrationPreviewResult(
      valid = errors.isEmpty() && (membersOut.isNotEmpty() || accountsOut.isNotEmpty()),
      format = fileName.substringAfterLast('.', "csv").uppercase(),
      sheetCounts = counts,
      errors = errors,
      warnings = warnings,
      parsedAccounts = accountsOut,
      parsedMembers = membersOut,
    )
  }

  fun writeFinancialReportPdf(
    outputStream: OutputStream,
    coop: Cooperative?,
    periodName: String,
    statements: FinancialStatements,
    overdueLoans: List<MemberLoan>,
  ) {
    val pdf = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = pdf.startPage(pageInfo)
    val canvas = page.canvas
    val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true }
    val subPaint = Paint().apply { textSize = 11f }
    val sectionPaint = Paint().apply { textSize = 12f; isFakeBoldText = true }
    val bodyPaint = Paint().apply { textSize = 10f }

    var y = 44f
    canvas.drawText(coop?.name ?: "MELEK DUIT KOPERASI", 40f, y, titlePaint)
    y += 18f
    canvas.drawText("Financial Report — $periodName | Generated ${formatDateId(com.example.core.todayIso())}", 40f, y, subPaint)
    y += 28f

    fun drawLine(label: String, amount: Long, bold: Boolean = false) {
      val p = if (bold) sectionPaint else bodyPaint
      canvas.drawText(label, 40f, y, p)
      canvas.drawText(formatIdr(amount), 380f, y, p)
      y += 16f
    }

    canvas.drawText("A. OPERATING RESULTS (PERHITUNGAN HASIL USAHA)", 40f, y, sectionPaint); y += 18f
    drawLine("Total Revenue (Net)", statements.totalRevenue)
    drawLine("Cost of Goods Sold", statements.cogs)
    drawLine("Gross Profit", statements.grossProfit, true)
    drawLine("Operating & Cooperative Expenses", statements.operatingExpenses + statements.cooperativeExpenses)
    drawLine("Net SHU (After Tax)", statements.netShu, true)
    y += 12f

    canvas.drawText("B. BALANCE SHEET (NERACA)", 40f, y, sectionPaint); y += 18f
    drawLine("Current Assets", statements.totalCurrentAssets)
    drawLine("Fixed Assets (Net of Accum. Dep.)", statements.fixedAssetsNet)
    drawLine("Total Assets", statements.totalAssets, true)
    drawLine("Total Liabilities", statements.totalLiabilities)
    drawLine("Total Equity (incl. Current SHU)", statements.totalEquity)
    drawLine("Liabilities + Equity", statements.totalLiabilities + statements.totalEquity, true)
    y += 12f

    canvas.drawText("C. CASH FLOW STATEMENT", 40f, y, sectionPaint); y += 18f
    drawLine("Operating Cash Flow", statements.operatingCashFlow)
    drawLine("Investing Cash Flow", statements.investingCashFlow)
    drawLine("Financing Cash Flow", statements.financingCashFlow)
    drawLine("Net Cash Flow", statements.netCashFlow, true)
    y += 16f

    canvas.drawText("D. OVERDUE LOANS SUMMARY (${overdueLoans.size} loans)", 40f, y, sectionPaint); y += 18f
    overdueLoans.take(8).forEach { loan ->
      drawLine("${loan.loanNo} - ${loan.memberName}", loan.remainingPrincipal)
    }

    pdf.finishPage(page)
    pdf.writeTo(outputStream)
    pdf.close()
  }
}
