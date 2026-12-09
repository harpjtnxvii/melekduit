package com.example.data.model

import androidx.annotation.Keep
import com.example.core.CoopTimestamp

@Keep
data class Member(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val memberNo: String = "",
  val fullName: String = "",
  val phone: String = "",
  val address: String = "",
  val joinDate: String = "",
  val status: String = "ACTIVE", // ACTIVE, INACTIVE, WITHDRAWN
  val principalBalance: Long = 0L,
  val mandatoryBalance: Long = 0L,
  val voluntaryBalance: Long = 0L,
  val outstandingLoan: Long = 0L,
  val exemptMandatory: Boolean = false,
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
) {
  val totalSavings: Long get() = principalBalance + mandatoryBalance + voluntaryBalance
}

@Keep
data class SavingsMutation(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val memberId: String = "",
  val memberName: String = "",
  val savingsType: String = "MANDATORY", // PRINCIPAL, MANDATORY, VOLUNTARY
  val direction: String = "DEPOSIT", // DEPOSIT, WITHDRAWAL
  val amount: Long = 0L,
  val mutationDate: String = "",
  val billingMonth: String = "",
  val referenceNo: String = "",
  val journalId: String = "",
  val notes: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class MemberLoan(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val memberId: String = "",
  val memberName: String = "",
  val loanNo: String = "",
  val unitId: String = "",
  val disbursementDate: String = "",
  val dueDate: String = "",
  val principalAmount: Long = 0L,
  val interestRatePct: Double = 1.5,
  val termMonths: Int = 12,
  val principalPaid: Long = 0L,
  val interestPaid: Long = 0L,
  val status: String = "ACTIVE", // ACTIVE, PAID_OFF, OVERDUE, WRITTEN_OFF
  val journalId: String = "",
  val notes: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
) {
  val remainingPrincipal: Long get() = (principalAmount - principalPaid).coerceAtLeast(0L)
}

@Keep
data class LoanPayment(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val loanId: String = "",
  val memberId: String = "",
  val paymentDate: String = "",
  val principalPaid: Long = 0L,
  val interestPaid: Long = 0L,
  val penaltyPaid: Long = 0L,
  val referenceNo: String = "",
  val journalId: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class BudgetItem(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val kind: String = "RAPB", // TARGET, RAPB, RAB, PROJECTION
  val periodYear: Int = 2026,
  val unitId: String = "",
  val accountId: String = "",
  val title: String = "",
  val category: String = "REVENUE",
  val quantity: Int = 1,
  val unitLabel: String = "unit",
  val unitPrice: Long = 0L,
  val plannedAmount: Long = 0L,
  val growthRatePct: Double = 0.0,
  val fundingSource: String = "Cooperative Equity",
  val notes: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class ShuAllocationItem(
  val code: String = "",
  val label: String = "",
  val percentBps: Int = 0, // basis points: 10000 = 100.00%
  val allocatedAmount: Long = 0L,
  val paidAmount: Long = 0L,
)

@Keep
data class ShuPeriod(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val periodId: String = "",
  val periodYear: Int = 2026,
  val netShu: Long = 0L,
  val ratBasis: String = "",
  val status: String = "DRAFT", // DRAFT, APPROVED, DISTRIBUTED
  val allocationJournalId: String = "",
  val allocations: List<ShuAllocationItem> = emptyList(),
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class MemberShuShare(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val shuId: String = "",
  val memberId: String = "",
  val memberName: String = "",
  val savingsContribution: Long = 0L,
  val businessContribution: Long = 0L,
  val capitalShu: Long = 0L,
  val businessShu: Long = 0L,
  val totalShu: Long = 0L,
  val paidAmount: Long = 0L,
  val status: String = "UNPAID",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class ShuPayment(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val shuId: String = "",
  val targetType: String = "MEMBER",
  val targetId: String = "",
  val targetName: String = "",
  val amount: Long = 0L,
  val paymentDate: String = "",
  val referenceNo: String = "",
  val journalId: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class RatChecklistItem(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val periodYear: Int = 2026,
  val code: String = "",
  val title: String = "",
  val category: String = "GOVERNANCE",
  val autoCheckKey: String = "",
  val completed: Boolean = false,
  val assignedRole: String = "SECRETARY",
  val deadline: String = "",
  val notes: String = "",
  val signedOffBy: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class CalendarTask(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val frequency: String = "MONTHLY",
  val title: String = "",
  val description: String = "",
  val assignedRole: String = "TREASURER",
  val dueDate: String = "",
  val completed: Boolean = false,
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class ImportLog(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val fileName: String = "",
  val format: String = "CSV",
  val mode: String = "APPEND",
  val importedCounts: String = "",
  val errorCount: Int = 0,
  val warningCount: Int = 0,
  val status: String = "SUCCESS",
  val actorUid: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class AuditLog(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val actorUid: String = "",
  val actorEmail: String = "",
  val actorRole: String = "",
  val module: String = "",
  val action: String = "",
  val targetType: String = "",
  val targetId: String = "",
  val summary: String = "",
  val beforeSummary: String = "",
  val afterSummary: String = "",
  val createdAt: CoopTimestamp? = null,
)
