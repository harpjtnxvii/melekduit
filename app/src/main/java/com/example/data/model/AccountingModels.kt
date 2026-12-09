package com.example.data.model

import androidx.annotation.Keep
import com.example.core.CoopTimestamp

enum class AccountCategory(val label: String, val defaultNormalBalance: String) {
  ASSET("Asset", "DEBIT"),
  LIABILITY("Liability", "CREDIT"),
  EQUITY("Equity", "CREDIT"),
  REVENUE("Revenue", "CREDIT"),
  EXPENSE("Expense", "DEBIT");

  companion object {
    fun fromString(raw: String?): AccountCategory =
      entries.firstOrNull { it.name == raw } ?: ASSET
  }
}

@Keep
data class Account(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val code: String = "",
  val name: String = "",
  val category: String = AccountCategory.ASSET.name,
  val subcategory: String = "",
  val unitId: String = "",
  val role: String = "OTHER",
  val normalBalance: String = "DEBIT",
  val contraAccount: Boolean = false,
  val status: String = "ACTIVE",
  val description: String = "",
  val usedInJournal: Boolean = false,
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
) {
  val categoryEnum: AccountCategory get() = AccountCategory.fromString(category)
}

@Keep
data class JournalLine(
  val accountId: String = "",
  val accountCode: String = "",
  val accountName: String = "",
  val unitId: String = "",
  val debit: Long = 0L,
  val credit: Long = 0L,
  val memo: String = "",
)

@Keep
data class JournalEntry(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val journalNo: String = "",
  val journalType: String = "JU", // JU, AJ, SA, JK
  val entryDate: String = "",
  val periodId: String = "",
  val unitId: String = "",
  val referenceNo: String = "",
  val description: String = "",
  val totalDebit: Long = 0L,
  val totalCredit: Long = 0L,
  val status: String = "POSTED", // POSTED, REVERSED
  val reversedByJournalId: String = "",
  val reversesJournalId: String = "",
  val lines: List<JournalLine> = emptyList(),
  val createdByUid: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class CoopTransaction(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val txNo: String = "",
  val category: String = "REVENUE",
  val subType: String = "",
  val txDate: String = "",
  val periodId: String = "",
  val unitId: String = "",
  val memberId: String = "",
  val amount: Long = 0L,
  val journalId: String = "",
  val referenceNo: String = "",
  val description: String = "",
  val createdByUid: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class ReconciliationRecord(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val reconType: String = "CASH", // CASH, BANK, STOCK_OPNAME, ADJUSTMENT
  val reconDate: String = "",
  val unitId: String = "",
  val accountId: String = "",
  val bankAccountId: String = "",
  val bookBalance: Long = 0L,
  val physicalOrStatementBalance: Long = 0L,
  val difference: Long = 0L,
  val officerName: String = "",
  val notes: String = "",
  val adjustmentJournalId: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class FixedAsset(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val assetCode: String = "",
  val name: String = "",
  val category: String = "EQUIPMENT",
  val unitId: String = "",
  val assetAccountId: String = "",
  val depExpenseAccountId: String = "",
  val accumDepAccountId: String = "",
  val acquisitionDate: String = "",
  val depreciationStartDate: String = "",
  val acquisitionCost: Long = 0L,
  val residualValue: Long = 0L,
  val usefulLifeMonths: Int = 60,
  val openingAccumDep: Long = 0L,
  val accumulatedDep: Long = 0L,
  val lastDepMonth: String = "",
  val status: String = "ACTIVE",
  val disposalDate: String = "",
  val disposalProceeds: Long = 0L,
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
) {
  val bookValue: Long get() = (acquisitionCost - accumulatedDep).coerceAtLeast(0L)
  val isLand: Boolean get() = category == "LAND"
}

@Keep
data class CalkNote(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val sectionKey: String = "",
  val title: String = "",
  val content: String = "",
  val sortOrder: Int = 1,
  val updatedByUid: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)
