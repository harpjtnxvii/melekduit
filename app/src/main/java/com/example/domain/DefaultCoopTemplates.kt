package com.example.domain

import com.example.data.model.Account
import com.example.data.model.AccountCategory
import com.example.data.model.AccountingPeriod
import com.example.data.model.BankAccount
import com.example.data.model.BusinessUnit
import com.example.data.model.CalendarTask
import com.example.data.model.CalkNote
import com.example.data.model.RatChecklistItem
import com.example.data.model.ShuAllocationItem

object DefaultCoopTemplates {

  fun defaultBusinessUnits(coopId: String, staffUids: List<String>, startDate: String): List<Pair<String, BusinessUnit>> {
    val specs = listOf(
      "bu_01" to Triple("BU-01", "Grocery Supply Store", "Retail staple goods and member daily necessities."),
      "bu_02" to Triple("BU-02", "Savings and Loans", "Member savings administration and productive/consumptive loans."),
      "bu_03" to Triple("BU-03", "Clinic", "Primary cooperative healthcare and member medical services."),
      "bu_04" to Triple("BU-04", "Pharmacy", "Pharmaceutical retail and clinical prescription dispensing."),
      "bu_05" to Triple("BU-05", "Warehouse and Cold Storage", "Commodity storage, cold-chain preservation, and inventory hub."),
      "bu_06" to Triple("BU-06", "Logistics and Distribution", "Cooperative fleet transport and regional goods distribution."),
      "bu_07" to Triple("BU-07", "Cooperative Office", "Central administration, governance, and member services."),
      "bu_08" to Triple("BU-08", "Other Local Potential-Based Businesses", "Local craft, agro-processing, and community enterprises."),
    )
    return specs.map { (id, triple) ->
      id to BusinessUnit(
        id = id,
        coopId = coopId,
        staffUids = staffUids,
        code = triple.first,
        name = triple.second,
        description = triple.third,
        operatingDate = startDate,
        status = "ACTIVE",
      )
    }
  }

  fun defaultAccounts(coopId: String, staffUids: List<String>): List<Pair<String, Account>> {
    data class Spec(
      val id: String,
      val code: String,
      val name: String,
      val cat: AccountCategory,
      val sub: String,
      val role: String,
      val contra: Boolean = false,
      val unitId: String = "",
    )

    val specs = listOf(
      Spec("acc_1101", "1101", "Cash on Hand", AccountCategory.ASSET, "Current Assets", "CASH"),
      Spec("acc_1102", "1102", "Bank BRI Cooperative", AccountCategory.ASSET, "Current Assets", "BANK"),
      Spec("acc_1103", "1103", "Accounts Receivable", AccountCategory.ASSET, "Current Assets", "RECEIVABLE"),
      Spec("acc_1104", "1104", "Member Loan Receivable", AccountCategory.ASSET, "Current Assets", "LOAN_RECEIVABLE", unitId = "bu_02"),
      Spec("acc_1105", "1105", "Allowance for Doubtful Accounts", AccountCategory.ASSET, "Current Assets", "ALLOWANCE_DOUBTFUL", contra = true),
      Spec("acc_1106", "1106", "Merchandise Inventory", AccountCategory.ASSET, "Current Assets", "INVENTORY", unitId = "bu_01"),
      Spec("acc_1107", "1107", "Prepaid Expenses", AccountCategory.ASSET, "Current Assets", "PREPAID"),
      Spec("acc_1108", "1108", "Accrued Revenue", AccountCategory.ASSET, "Current Assets", "ACCRUED_REV"),
      Spec("acc_1201", "1201", "Land", AccountCategory.ASSET, "Fixed Assets", "FIXED_ASSET_LAND"),
      Spec("acc_1202", "1202", "Buildings & Warehouses", AccountCategory.ASSET, "Fixed Assets", "FIXED_ASSET"),
      Spec("acc_1203", "1203", "Equipment, Vehicles & Cold Chain", AccountCategory.ASSET, "Fixed Assets", "FIXED_ASSET"),
      Spec("acc_1209", "1209", "Accumulated Depreciation", AccountCategory.ASSET, "Fixed Assets", "ACCUM_DEP", contra = true),
      Spec("acc_2101", "2101", "Accounts Payable", AccountCategory.LIABILITY, "Short-Term Liabilities", "PAYABLE"),
      Spec("acc_2102", "2102", "Voluntary Member Savings", AccountCategory.LIABILITY, "Short-Term Liabilities", "SAVINGS_VOLUNTARY", unitId = "bu_02"),
      Spec("acc_2103", "2103", "Accrued Expenses & Taxes Payable", AccountCategory.LIABILITY, "Short-Term Liabilities", "ACCRUED_EXP"),
      Spec("acc_2104", "2104", "Unearned Revenue", AccountCategory.LIABILITY, "Short-Term Liabilities", "UNEARNED_REV"),
      Spec("acc_2105", "2105", "SHU Payable to Members & Funds", AccountCategory.LIABILITY, "Short-Term Liabilities", "SHU_PAYABLE"),
      Spec("acc_2201", "2201", "Bank / LPDB Long-Term Loan", AccountCategory.LIABILITY, "Long-Term Liabilities", "EXTERNAL_LOAN"),
      Spec("acc_3101", "3101", "Principal Savings (Simpanan Pokok)", AccountCategory.EQUITY, "Member Equity", "SAVINGS_PRINCIPAL"),
      Spec("acc_3102", "3102", "Mandatory Savings (Simpanan Wajib)", AccountCategory.EQUITY, "Member Equity", "SAVINGS_MANDATORY"),
      Spec("acc_3103", "3103", "Cooperative Reserves (Dana Cadangan)", AccountCategory.EQUITY, "Reserves", "EQUITY_RESERVE"),
      Spec("acc_3104", "3104", "Grants & Investment Capital", AccountCategory.EQUITY, "Capital", "EQUITY_CAPITAL"),
      Spec("acc_3105", "3105", "Undistributed Prior SHU", AccountCategory.EQUITY, "Retained SHU", "SHU_RETAINED"),
      Spec("acc_4101", "4101", "Sales Revenue", AccountCategory.REVENUE, "Operating Revenue", "SALES"),
      Spec("acc_4102", "4102", "Service & Clinic Revenue", AccountCategory.REVENUE, "Operating Revenue", "SERVICE_REV"),
      Spec("acc_4103", "4103", "Loan Interest & Admin Revenue", AccountCategory.REVENUE, "Financial Revenue", "INTEREST_REV", unitId = "bu_02"),
      Spec("acc_4104", "4104", "Sales Returns", AccountCategory.REVENUE, "Operating Revenue", "SALES_RETURN", contra = true),
      Spec("acc_4201", "4201", "Other Income & Bank Interest", AccountCategory.REVENUE, "Other Revenue", "OTHER_REV"),
      Spec("acc_5101", "5101", "Cost of Goods Sold (COGS)", AccountCategory.EXPENSE, "Direct Cost", "COGS"),
      Spec("acc_5201", "5201", "Operational & Utilities Expense", AccountCategory.EXPENSE, "Operating Expense", "OPEX"),
      Spec("acc_5202", "5202", "Honorarium & Employee Expense", AccountCategory.EXPENSE, "Operating Expense", "OPEX_SALARY"),
      Spec("acc_5203", "5203", "Depreciation Expense", AccountCategory.EXPENSE, "Operating Expense", "DEP_EXPENSE"),
      Spec("acc_5204", "5204", "Bad Debt & Inventory Shrinkage", AccountCategory.EXPENSE, "Operating Expense", "LOSS_EXPENSE"),
      Spec("acc_5301", "5301", "Cooperative Governance & RAT Expense", AccountCategory.EXPENSE, "Cooperative Expense", "COOP_EXPENSE", unitId = "bu_07"),
      Spec("acc_5401", "5401", "Income Tax Expense", AccountCategory.EXPENSE, "Tax Expense", "TAX_EXPENSE"),
      Spec("acc_3901", "3901", "Inter-Unit Clearing Account", AccountCategory.EQUITY, "Inter-Unit", "INTERUNIT"),
    )

    return specs.map { s ->
      val normal = if (s.contra) {
        if (s.cat.defaultNormalBalance == "DEBIT") "CREDIT" else "DEBIT"
      } else {
        s.cat.defaultNormalBalance
      }
      s.id to Account(
        id = s.id,
        coopId = coopId,
        staffUids = staffUids,
        code = s.code,
        name = s.name,
        category = s.cat.name,
        subcategory = s.sub,
        unitId = s.unitId,
        role = s.role,
        normalBalance = normal,
        contraAccount = s.contra,
        status = "ACTIVE",
        description = "${s.sub} — ${s.name}",
        usedInJournal = false,
      )
    }
  }

  fun defaultBankAccounts(coopId: String, staffUids: List<String>): List<Pair<String, BankAccount>> = listOf(
    "bank_cash" to BankAccount(
      id = "bank_cash",
      coopId = coopId,
      staffUids = staffUids,
      bankName = "Main Cooperative Cash",
      accountNumber = "CASH-001",
      holderName = "Cooperative Treasurer",
      linkedAccountId = "acc_1101",
      openingBalance = 0L,
      cashAccount = true,
      status = "ACTIVE",
    ),
    "bank_bri" to BankAccount(
      id = "bank_bri",
      coopId = coopId,
      staffUids = staffUids,
      bankName = "Bank BRI Cooperative Account",
      accountNumber = "0001-01-000123-50-1",
      holderName = "Koperasi",
      linkedAccountId = "acc_1102",
      openingBalance = 0L,
      cashAccount = false,
      status = "ACTIVE",
    ),
  )

  fun defaultPeriod(coopId: String, staffUids: List<String>, year: Int): Pair<String, AccountingPeriod> =
    "fy_$year" to AccountingPeriod(
      id = "fy_$year",
      coopId = coopId,
      staffUids = staffUids,
      name = "FY $year",
      year = year,
      startDate = "$year-01-01",
      endDate = "$year-12-31",
      status = "OPEN",
    )

  fun defaultShuAllocations(): List<ShuAllocationItem> = listOf(
    ShuAllocationItem("RESERVE", "Cooperative Reserve Fund", 2500),
    ShuAllocationItem("MEMBER_CAPITAL", "Member Capital Services", 2000),
    ShuAllocationItem("MEMBER_BUSINESS", "Member Business Services", 2500),
    ShuAllocationItem("MANAGEMENT", "Management Fund", 1000),
    ShuAllocationItem("EMPLOYEE", "Employee Welfare Fund", 500),
    ShuAllocationItem("EDUCATION", "Cooperative Education Fund", 500),
    ShuAllocationItem("SOCIAL", "Social Fund", 500),
    ShuAllocationItem("REGIONAL_DEV", "Regional Development Fund", 500),
  )

  fun defaultCalkNotes(coopId: String, staffUids: List<String>, uid: String, coopName: String): List<Pair<String, CalkNote>> {
    val sections = listOf(
      "GENERAL" to ("1. General Cooperative Information" to "$coopName operates under Indonesian Cooperative Law across 8 configured business units with transparent member governance."),
      "BASIS" to ("2. Accounting Basis & Policies" to "Financial statements are prepared on an accrual basis in Indonesian Rupiah (IDR). Straight-line depreciation is applied monthly to non-land fixed assets."),
      "CASH_REC" to ("3. Cash, Receivables & Inventory" to "Cash and bank balances reconcile with physical cash counts and bank statements. Member loans separate principal receivable from interest revenue."),
      "EQUITY_SHU" to ("4. Member Savings, Equity & SHU" to "Principal and mandatory savings form member equity; voluntary savings are classified as short-term liabilities. SHU allocation requires 100% RAT approval."),
    )
    return sections.mapIndexed { idx, (key, pair) ->
      "calk_${key.lowercase()}" to CalkNote(
        id = "calk_${key.lowercase()}",
        coopId = coopId,
        staffUids = staffUids,
        sectionKey = key,
        title = pair.first,
        content = pair.second,
        sortOrder = idx + 1,
        updatedByUid = uid,
      )
    }
  }

  fun defaultRatChecklist(coopId: String, staffUids: List<String>, year: Int): List<Pair<String, RatChecklistItem>> {
    val items = listOf(
      Triple("RAT-01", "Cooperative profile & 8 business units configured", "AUTO_PROFILE"),
      Triple("RAT-02", "Active member register & savings balances verified", "AUTO_MEMBERS"),
      Triple("RAT-03", "All posted journals balanced (Debit = Credit)", "AUTO_JOURNALS"),
      Triple("RAT-04", "Cash, bank reconciliation & stock opname completed", "AUTO_RECON"),
      Triple("RAT-05", "Monthly fixed asset depreciation posted", "AUTO_DEPRECIATION"),
      Triple("RAT-06", "5 Financial Statements & CALK reviewed (A = L + E)", "AUTO_REPORTS"),
      Triple("RAT-07", "SHU allocation reaches 100% and approved", "AUTO_SHU"),
      Triple("RAT-08", "Management & Supervisory Board signatures obtained", "MANUAL_SIGNATURES"),
      Triple("RAT-09", "Next-year RAPB & corrective action plan finalized", "MANUAL_RAPB"),
    )
    return items.map { (code, title, key) ->
      code.lowercase().replace("-", "_") to RatChecklistItem(
        id = code.lowercase().replace("-", "_"),
        coopId = coopId,
        staffUids = staffUids,
        periodYear = year,
        code = code,
        title = title,
        category = if (key.startsWith("AUTO")) "AUTOMATED" else "GOVERNANCE",
        autoCheckKey = key,
        completed = false,
        assignedRole = if (code in listOf("RAT-08", "RAT-09")) "CHAIRMAN" else "TREASURER",
        deadline = "$year-12-31",
      )
    }
  }

  fun defaultCalendarTasks(coopId: String, staffUids: List<String>, year: Int): List<Pair<String, CalendarTask>> {
    val tasks = listOf(
      Triple("DAILY", "Record daily operational transactions & cash check", "TREASURER"),
      Triple("WEEKLY", "Reconcile unit inventory & update member mutations", "UNIT_MANAGER"),
      Triple("MONTHLY", "Collect mandatory savings, bank recon, stock opname & monthly depreciation", "TREASURER"),
      Triple("QUARTERLY", "Review financial ratios, unit performance & RAPB variance", "SUPERVISOR"),
      Triple("ANNUAL", "Finalize 5 statements, CALK, SHU allocation, RAT & next-year budget", "CHAIRMAN"),
    )
    return tasks.mapIndexed { idx, (freq, title, role) ->
      "cal_${freq.lowercase()}_$idx" to CalendarTask(
        id = "cal_${freq.lowercase()}_$idx",
        coopId = coopId,
        staffUids = staffUids,
        frequency = freq,
        title = title,
        description = "$freq accounting governance routine",
        assignedRole = role,
        dueDate = "$year-12-31",
        completed = false,
      )
    }
  }
}
