package com.example.data.model

import androidx.annotation.Keep
import com.example.core.CoopTimestamp

enum class CoopRole(val label: String) {
  SUPER_ADMIN("Super Admin"),
  CHAIRMAN("Cooperative Chairman"),
  TREASURER("Treasurer"),
  SECRETARY("Secretary"),
  SUPERVISOR("Supervisor"),
  UNIT_MANAGER("Business Unit Manager");

  fun canManageProfileAndUsers(): Boolean = this == SUPER_ADMIN || this == CHAIRMAN
  fun canManageAccounting(): Boolean = this == SUPER_ADMIN || this == CHAIRMAN || this == TREASURER
  fun canManageMembers(): Boolean = this == SUPER_ADMIN || this == CHAIRMAN || this == TREASURER || this == SECRETARY
  fun canRecordTransactions(): Boolean = this != SUPERVISOR
  fun canManageGovernance(): Boolean = this != UNIT_MANAGER

  companion object {
    fun fromString(raw: String?): CoopRole =
      entries.firstOrNull { it.name == raw } ?: SUPERVISOR
  }
}

@Keep
data class UserProfile(
  val id: String = "",
  val uid: String = "",
  val email: String = "",
  val displayName: String = "",
  val activeCoopId: String? = null,
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class Cooperative(
  val id: String = "",
  val ownerUid: String = "",
  val staffUids: List<String> = emptyList(),
  val name: String = "",
  val legalNo: String = "",
  val address: String = "",
  val phone: String = "",
  val email: String = "",
  val chairmanName: String = "",
  val treasurerName: String = "",
  val secretaryName: String = "",
  val supervisorName: String = "",
  val logoUri: String = "",
  val startDate: String = "2026-01-01",
  val defaultPrincipalSavings: Long = 100_000L,
  val defaultMandatorySavings: Long = 50_000L,
  val monthlyDueDay: Int = 10,
  val minLiquidityPct: Int = 150,
  val minRoaPct: Int = 5,
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class StaffMembership(
  val id: String = "",
  val uid: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val email: String = "",
  val displayName: String = "",
  val role: String = CoopRole.SUPER_ADMIN.name,
  val assignedUnitIds: List<String> = emptyList(),
  val status: String = "ACTIVE",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
) {
  val roleEnum: CoopRole get() = CoopRole.fromString(role)
}

@Keep
data class AccountingPeriod(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val name: String = "",
  val year: Int = 2026,
  val startDate: String = "2026-01-01",
  val endDate: String = "2026-12-31",
  val status: String = "OPEN",
  val closedByUid: String = "",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class BusinessUnit(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val code: String = "",
  val name: String = "",
  val description: String = "",
  val managerName: String = "",
  val operatingDate: String = "2026-01-01",
  val status: String = "ACTIVE",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)

@Keep
data class BankAccount(
  val id: String = "",
  val coopId: String = "",
  val staffUids: List<String> = emptyList(),
  val bankName: String = "",
  val accountNumber: String = "",
  val holderName: String = "",
  val linkedAccountId: String = "",
  val openingBalance: Long = 0L,
  val cashAccount: Boolean = false,
  val status: String = "ACTIVE",
  val createdAt: CoopTimestamp? = null,
  val updatedAt: CoopTimestamp? = null,
)
