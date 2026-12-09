package com.example.domain

import com.example.data.model.Account
import com.example.data.model.JournalLine

enum class TxSubType(
  val category: String,
  val label: String,
  val debitRole: String,
  val creditRole: String,
) {
  CASH_SALE("REVENUE", "Cash Sale", "CASH", "SALES"),
  CREDIT_SALE("REVENUE", "Credit Sale", "RECEIVABLE", "SALES"),
  SERVICE_INCOME("REVENUE", "Service / Clinic Income", "CASH", "SERVICE_REV"),
  RECEIVABLE_COLLECTION("REVENUE", "Receivable Collection", "CASH", "RECEIVABLE"),
  OTHER_INCOME("REVENUE", "Other Income", "CASH", "OTHER_REV"),
  SALES_RETURN("REVENUE", "Sales Return", "SALES_RETURN", "CASH"),

  CASH_PURCHASE("PURCHASE", "Cash Inventory Purchase", "INVENTORY", "CASH"),
  CREDIT_PURCHASE("PURCHASE", "Credit Inventory Purchase", "INVENTORY", "PAYABLE"),
  SUPPLIER_PAYMENT("PURCHASE", "Supplier Payment", "PAYABLE", "CASH"),
  COGS_RECORD("PURCHASE", "Record Cost of Goods Sold", "COGS", "INVENTORY"),

  LOAN_DISBURSEMENT("LOAN", "Loan Disbursement", "LOAN_RECEIVABLE", "CASH"),
  LOAN_ADMIN_FEE("LOAN", "Loan Admin / Penalty Fee", "CASH", "INTEREST_REV"),
  LOAN_WRITEOFF("LOAN", "Loan Receivable Write-off", "LOSS_EXPENSE", "LOAN_RECEIVABLE"),

  SAVINGS_PRINCIPAL("SAVINGS", "Principal Savings Deposit", "CASH", "SAVINGS_PRINCIPAL"),
  SAVINGS_PRINCIPAL_WD("SAVINGS", "Principal Savings Withdrawal", "SAVINGS_PRINCIPAL", "CASH"),
  SAVINGS_MANDATORY("SAVINGS", "Mandatory Savings Deposit", "CASH", "SAVINGS_MANDATORY"),
  SAVINGS_MANDATORY_WD("SAVINGS", "Mandatory Savings Withdrawal", "SAVINGS_MANDATORY", "CASH"),
  SAVINGS_VOLUNTARY_DEP("SAVINGS", "Voluntary Savings Deposit", "CASH", "SAVINGS_VOLUNTARY"),
  SAVINGS_VOLUNTARY_WD("SAVINGS", "Voluntary Savings Withdrawal", "SAVINGS_VOLUNTARY", "CASH"),

  OPEX_PAYMENT("EXPENSE", "Operational / Utility Expense", "OPEX", "CASH"),
  HONORARIUM_EXPENSE("EXPENSE", "Honorarium / Salary Expense", "OPEX_SALARY", "CASH"),
  COOP_EXPENSE("EXPENSE", "Cooperative Governance Expense", "COOP_EXPENSE", "CASH"),
  TAX_EXPENSE("EXPENSE", "Tax Expense Payment", "TAX_EXPENSE", "CASH"),

  ASSET_PURCHASE("FIXED_ASSET", "Fixed Asset Purchase (Cash)", "FIXED_ASSET", "CASH"),
  ASSET_DONATION("FIXED_ASSET", "Donated Fixed Asset", "FIXED_ASSET", "EQUITY_CAPITAL"),

  EXTERNAL_LOAN_IN("EXTERNAL_FUNDING", "Bank / LPDB Loan Receipt", "BANK", "EXTERNAL_LOAN"),
  EXTERNAL_LOAN_REPAY("EXTERNAL_FUNDING", "Bank / LPDB Principal Repay", "EXTERNAL_LOAN", "BANK"),
  CAPITAL_INVESTMENT("EXTERNAL_FUNDING", "Investment Capital Injection", "BANK", "EQUITY_CAPITAL"),

  CASH_TO_BANK("CASH_BANK_SHU", "Cash to Bank Transfer", "BANK", "CASH"),
  BANK_TO_CASH("CASH_BANK_SHU", "Bank to Cash Withdrawal", "CASH", "BANK"),
  SHU_PAYOUT("CASH_BANK_SHU", "SHU Liability Payout", "SHU_PAYABLE", "CASH");

  companion object {
    fun byCategory(cat: String): List<TxSubType> = entries.filter { it.category == cat }
  }
}

data class JournalBuildResult(
  val isValid: Boolean,
  val lines: List<JournalLine> = emptyList(),
  val totalDebit: Long = 0L,
  val totalCredit: Long = 0L,
  val errorMessage: String? = null,
)

object AutoJournalEngine {

  fun findAccountByRole(accounts: List<Account>, role: String): Account? =
    accounts.firstOrNull { it.status == "ACTIVE" && it.role == role }
      ?: accounts.firstOrNull { it.status == "ACTIVE" }

  fun buildForSubType(
    subType: TxSubType,
    amount: Long,
    unitId: String,
    memo: String,
    accounts: List<Account>,
    currentCashBalance: Long,
    currentInventoryBalance: Long,
    overrideDebitAccountId: String? = null,
    overrideCreditAccountId: String? = null,
  ): JournalBuildResult {
    if (amount <= 0L) {
      return JournalBuildResult(false, errorMessage = "Amount must be greater than Rp 0.")
    }

    val debitAcc = overrideDebitAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
      ?: findAccountByRole(accounts, subType.debitRole)
    val creditAcc = overrideCreditAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
      ?: findAccountByRole(accounts, subType.creditRole)

    if (debitAcc == null || creditAcc == null) {
      return JournalBuildResult(false, errorMessage = "Required Chart of Accounts mapping is missing.")
    }
    if (debitAcc.id == creditAcc.id) {
      return JournalBuildResult(false, errorMessage = "Debit and Credit accounts cannot be identical.")
    }

    // Cash outflow & inventory guards
    if (creditAcc.role == "CASH" && amount > currentCashBalance) {
      return JournalBuildResult(
        false,
        errorMessage = "Insufficient Cash on Hand (${com.example.core.formatIdr(currentCashBalance)}) for outflow of ${com.example.core.formatIdr(amount)}."
      )
    }
    if (creditAcc.role == "INVENTORY" && amount > currentInventoryBalance) {
      return JournalBuildResult(
        false,
        errorMessage = "Insufficient Inventory balance (${com.example.core.formatIdr(currentInventoryBalance)}) for COGS of ${com.example.core.formatIdr(amount)}."
      )
    }

    val lines = listOf(
      JournalLine(
        accountId = debitAcc.id,
        accountCode = debitAcc.code,
        accountName = debitAcc.name,
        unitId = unitId,
        debit = amount,
        credit = 0L,
        memo = memo,
      ),
      JournalLine(
        accountId = creditAcc.id,
        accountCode = creditAcc.code,
        accountName = creditAcc.name,
        unitId = unitId,
        debit = 0L,
        credit = amount,
        memo = memo,
      ),
    )
    return JournalBuildResult(true, lines = lines, totalDebit = amount, totalCredit = amount)
  }

  fun buildLoanInstallmentLines(
    principalPaid: Long,
    interestPaid: Long,
    penaltyPaid: Long,
    unitId: String,
    memo: String,
    accounts: List<Account>,
  ): JournalBuildResult {
    val totalCash = principalPaid + interestPaid + penaltyPaid
    if (totalCash <= 0L) {
      return JournalBuildResult(false, errorMessage = "Installment payment must exceed Rp 0.")
    }
    val cashAcc = findAccountByRole(accounts, "CASH")
    val loanRecAcc = findAccountByRole(accounts, "LOAN_RECEIVABLE")
    val interestRevAcc = findAccountByRole(accounts, "INTEREST_REV")
    if (cashAcc == null || loanRecAcc == null || interestRevAcc == null) {
      return JournalBuildResult(false, errorMessage = "Missing Cash, Loan Receivable, or Interest Revenue COA.")
    }
    val lines = mutableListOf(
      JournalLine(cashAcc.id, cashAcc.code, cashAcc.name, unitId, debit = totalCash, credit = 0L, memo = memo)
    )
    if (principalPaid > 0L) {
      lines += JournalLine(loanRecAcc.id, loanRecAcc.code, loanRecAcc.name, unitId, debit = 0L, credit = principalPaid, memo = "Loan Principal")
    }
    val revTotal = interestPaid + penaltyPaid
    if (revTotal > 0L) {
      lines += JournalLine(interestRevAcc.id, interestRevAcc.code, interestRevAcc.name, unitId, debit = 0L, credit = revTotal, memo = "Loan Interest & Penalty")
    }
    return JournalBuildResult(true, lines = lines, totalDebit = totalCash, totalCredit = totalCash)
  }

  fun validateManualLines(lines: List<JournalLine>): JournalBuildResult {
    if (lines.size < 2) {
      return JournalBuildResult(false, errorMessage = "Manual journal requires at least 2 lines.")
    }
    if (lines.size > 30) {
      return JournalBuildResult(false, errorMessage = "Journal supports up to 30 lines per entry.")
    }
    val validLines = lines.filter { it.accountId.isNotBlank() && (it.debit > 0L || it.credit > 0L) }
    if (validLines.size < 2) {
      return JournalBuildResult(false, errorMessage = "Provide at least 2 valid positive debit/credit lines.")
    }
    if (validLines.any { it.debit < 0L || it.credit < 0L || (it.debit > 0L && it.credit > 0L) }) {
      return JournalBuildResult(false, errorMessage = "Each line must have either a positive Debit or positive Credit, not both.")
    }
    val totalD = validLines.sumOf { it.debit }
    val totalC = validLines.sumOf { it.credit }
    if (totalD <= 0L || totalD != totalC) {
      return JournalBuildResult(
        false,
        totalDebit = totalD,
        totalCredit = totalC,
        errorMessage = "Unbalanced journal: Debit (${com.example.core.formatIdr(totalD)}) != Credit (${com.example.core.formatIdr(totalC)})."
      )
    }
    return JournalBuildResult(true, lines = validLines, totalDebit = totalD, totalCredit = totalC)
  }
}
