package com.example.data.repo

import com.example.core.CoopTimestamp
import com.example.core.OperationType
import com.example.core.formatIdr
import com.example.core.handleStorageError
import com.example.data.model.Account
import com.example.data.model.AccountingPeriod
import com.example.data.model.BankAccount
import com.example.data.model.BudgetItem
import com.example.data.model.BusinessUnit
import com.example.data.model.CalendarTask
import com.example.data.model.CalkNote
import com.example.data.model.Cooperative
import com.example.data.model.ImportLog
import com.example.data.model.JournalEntry
import com.example.data.model.JournalLine
import com.example.data.model.Member
import com.example.data.model.MemberShuShare
import com.example.data.model.RatChecklistItem
import com.example.data.model.ShuPayment
import com.example.data.model.ShuPeriod
import com.example.data.model.StaffMembership
import kotlinx.coroutines.CancellationException

internal class CoopGovernanceWrites(private val repo: CoopRepository) {

  private suspend fun markAccountsUsed(coopId: String, accountIds: List<String>, now: CoopTimestamp) {
    accountIds.distinct().forEach { accId ->
      val acc = repo.getDoc<Account>(coopId, "accounts", accId)
      if (acc != null && !acc.usedInJournal) {
        repo.putDoc(coopId, "accounts", accId, acc.copy(usedInJournal = true, updatedAt = now))
      }
    }
  }

  suspend fun updateCooperativeProfile(coop: Cooperative, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(coop.name.trim().length >= 2) { "Cooperative name must be at least 2 characters." }
    require(com.example.core.isValidEmailOrBlank(coop.email)) { "Invalid cooperative email format." }
    require(com.example.core.isValidPhoneOrBlank(coop.phone)) { "Invalid cooperative phone format." }
    require(coop.defaultPrincipalSavings >= 0L && coop.defaultMandatorySavings >= 0L) {
      "Default savings amounts cannot be negative."
    }
    val now = CoopTimestamp.now()
    repo.runTx {
      repo.putDoc(CoopRepository.ROOT_COOP_SCOPE, "cooperatives", coop.id, coop.copy(updatedAt = now))
      repo.saveAuditLog(coop.id, coop.staffUids, actorRole, "PROFILE", "UPDATE_PROFILE", "Cooperative", coop.id, "Updated profile ${coop.name}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "cooperatives/${coop.id}")
    Result.failure(e)
  }

  suspend fun upsertStaffMembership(
    coop: Cooperative,
    targetUid: String,
    email: String,
    displayName: String,
    role: String,
    status: String,
    actorRole: String,
    assignedUnitIds: List<String> = emptyList(),
    isExisting: Boolean = coop.staffUids.contains(targetUid),
  ): Result<Unit> = try {
    repo.requireUserId()
    require(displayName.trim().length >= 2 && email.trim().isNotBlank()) { "Officer name (>= 2 chars) and contact are required." }
    require(!(targetUid == coop.ownerUid && status != "ACTIVE")) { "Primary cooperative owner cannot be suspended." }
    val now = CoopTimestamp.now()
    val newStaffUids = (coop.staffUids + targetUid).distinct()
    val existing = if (isExisting) repo.getDoc<StaffMembership>(coop.id, "memberships", targetUid) else null
    val membership = StaffMembership(
      id = targetUid,
      uid = targetUid,
      coopId = coop.id,
      staffUids = newStaffUids,
      email = email.trim(),
      displayName = displayName.trim(),
      role = role,
      assignedUnitIds = assignedUnitIds,
      status = status,
      createdAt = existing?.createdAt ?: now,
      updatedAt = now,
    )
    repo.runTx {
      repo.putDoc(coop.id, "memberships", targetUid, membership)
      repo.putDoc(CoopRepository.ROOT_COOP_SCOPE, "cooperatives", coop.id, coop.copy(staffUids = newStaffUids, updatedAt = now))
      repo.saveAuditLog(coop.id, newStaffUids, actorRole, "RBAC", "ASSIGN_ROLE", "StaffMembership", targetUid, "Assigned $role to $displayName")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${coop.id}/memberships/$targetUid")
    Result.failure(e)
  }

  suspend fun saveBusinessUnit(unit: BusinessUnit, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(unit.code.trim().length >= 2 && unit.name.trim().length >= 2) {
      "Unit code and name must be at least 2 characters."
    }
    val now = CoopTimestamp.now()
    val id = unit.id.ifBlank { repo.newId("bu") }
    val saved = unit.copy(id = id, code = unit.code.trim(), name = unit.name.trim(), createdAt = unit.createdAt ?: now, updatedAt = now)
    repo.runTx {
      repo.putDoc(unit.coopId, "business_units", id, saved)
      repo.saveAuditLog(unit.coopId, unit.staffUids, actorRole, "BUSINESS_UNITS", "SAVE_UNIT", "BusinessUnit", id, "Saved unit ${unit.code} ${unit.name}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${unit.coopId}/business_units")
    Result.failure(e)
  }

  suspend fun saveBankAccount(bank: BankAccount, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(bank.bankName.trim().length >= 2 && bank.linkedAccountId.isNotBlank()) {
      "Bank/vault name (>= 2 chars) and linked COA account are required."
    }
    val now = CoopTimestamp.now()
    val id = bank.id.ifBlank { repo.newId("bnk") }
    val saved = bank.copy(id = id, bankName = bank.bankName.trim(), accountNumber = bank.accountNumber.trim(), createdAt = bank.createdAt ?: now, updatedAt = now)
    repo.runTx {
      repo.putDoc(bank.coopId, "bank_accounts", id, saved)
      repo.saveAuditLog(bank.coopId, bank.staffUids, actorRole, "BANK_ACCOUNTS", "SAVE_BANK", "BankAccount", id, "Saved bank ${bank.bankName}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${bank.coopId}/bank_accounts")
    Result.failure(e)
  }

  suspend fun createAccountingPeriod(period: AccountingPeriod, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(period.year in 2000..2100 && period.name.trim().length >= 2) {
      "Period year (2000..2100) and label (>= 2 chars) are required."
    }
    require(com.example.core.isValidIsoDate(period.startDate) && com.example.core.isValidIsoDate(period.endDate)) {
      "Start and end dates must use valid yyyy-MM-dd format."
    }
    require(com.example.core.compareIsoDates(period.startDate, period.endDate) <= 0) {
      "End date must be on or after start date."
    }
    val now = CoopTimestamp.now()
    val id = period.id.ifBlank { "fy_${period.year}" }
    val saved = period.copy(id = id, createdAt = period.createdAt ?: now, updatedAt = now)
    repo.runTx {
      repo.putDoc(period.coopId, "periods", id, saved)
      repo.saveAuditLog(period.coopId, period.staffUids, actorRole, "PERIODS", "CREATE_PERIOD", "AccountingPeriod", id, "Created period ${period.name}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${period.coopId}/periods")
    Result.failure(e)
  }

  suspend fun togglePeriodStatus(period: AccountingPeriod, actorRole: String): Result<Unit> = try {
    val uid = repo.requireUserId()
    val now = CoopTimestamp.now()
    val nextStatus = if (period.status == "OPEN") "CLOSED" else "OPEN"
    repo.runTx {
      repo.putDoc(
        period.coopId,
        "periods",
        period.id,
        period.copy(status = nextStatus, closedByUid = if (nextStatus == "CLOSED") uid else "", updatedAt = now),
      )
      repo.saveAuditLog(period.coopId, period.staffUids, actorRole, "PERIODS", "SET_PERIOD_$nextStatus", "AccountingPeriod", period.id, "${period.name} marked $nextStatus")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "cooperatives/${period.coopId}/periods/${period.id}")
    Result.failure(e)
  }

  suspend fun saveBudgetItem(item: BudgetItem, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(item.title.trim().length >= 2 && item.plannedAmount > 0L) {
      "Budget title (>= 2 chars) and positive planned amount are required."
    }
    require(item.growthRatePct in -100.0..1000.0) {
      "Growth projection must be between -100% and 1000%."
    }
    val now = CoopTimestamp.now()
    val id = item.id.ifBlank { repo.newId("bdg") }
    val saved = item.copy(id = id, title = item.title.trim(), createdAt = item.createdAt ?: now, updatedAt = now)
    repo.runTx {
      repo.putDoc(item.coopId, "budgets", id, saved)
      repo.saveAuditLog(item.coopId, item.staffUids, actorRole, "BUDGETING", "SAVE_${item.kind}", "BudgetItem", id, "Saved ${item.kind}: ${item.title}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${item.coopId}/budgets")
    Result.failure(e)
  }

  suspend fun deleteBudgetItem(item: BudgetItem, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    repo.runTx {
      repo.deleteDoc(item.coopId, "budgets", item.id)
      repo.saveAuditLog(item.coopId, item.staffUids, actorRole, "BUDGETING", "DELETE_${item.kind}", "BudgetItem", item.id, "Deleted ${item.kind}: ${item.title}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.DELETE, "cooperatives/${item.coopId}/budgets/${item.id}")
    Result.failure(e)
  }

  suspend fun saveCalkNote(note: CalkNote, actorRole: String): Result<Unit> = try {
    val uid = repo.requireUserId()
    require(note.title.trim().length >= 2) { "CALK section title must be at least 2 characters." }
    val now = CoopTimestamp.now()
    val id = note.id.ifBlank { repo.newId("calk") }
    val saved = note.copy(id = id, title = note.title.trim(), content = note.content.trim(), updatedByUid = uid, createdAt = note.createdAt ?: now, updatedAt = now)
    repo.runTx {
      repo.putDoc(note.coopId, "calk_notes", id, saved)
      repo.saveAuditLog(note.coopId, note.staffUids, actorRole, "FINANCIAL_REPORTS", "UPDATE_CALK", "CalkNote", id, "Updated CALK ${note.title}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${note.coopId}/calk_notes")
    Result.failure(e)
  }

  suspend fun approveShuDistribution(
    shuPeriod: ShuPeriod,
    memberShares: List<MemberShuShare>,
    entryDate: String,
    journalNo: String,
    retainedShuAcc: Account,
    reservesAcc: Account,
    shuPayableAcc: Account,
    actorRole: String,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    require(shuPeriod.netShu > 0L) { "Net SHU must be positive to distribute." }
    require(shuPeriod.ratBasis.trim().length >= 3) { "RAT decision reference must be at least 3 characters." }
    val now = CoopTimestamp.now()
    val shuId = shuPeriod.id.ifBlank { repo.newId("shu") }
    val journalId = repo.newId("jrn")

    val reserveAmt = shuPeriod.allocations.firstOrNull { it.code == "RESERVE" }?.allocatedAmount ?: 0L
    val payableAmt = (shuPeriod.netShu - reserveAmt).coerceAtLeast(0L)
    val lines = mutableListOf(
      JournalLine(retainedShuAcc.id, retainedShuAcc.code, retainedShuAcc.name, "", debit = shuPeriod.netShu, credit = 0L, memo = "SHU Distribution FY ${shuPeriod.periodYear}")
    )
    if (reserveAmt > 0L) {
      lines += JournalLine(reservesAcc.id, reservesAcc.code, reservesAcc.name, "", debit = 0L, credit = reserveAmt, memo = "Reserve Fund Allocation")
    }
    if (payableAmt > 0L) {
      lines += JournalLine(shuPayableAcc.id, shuPayableAcc.code, shuPayableAcc.name, "", debit = 0L, credit = payableAmt, memo = "SHU Payable to Members & Funds")
    }

    repo.runTx {
      repo.putDoc(
        shuPeriod.coopId,
        "journals",
        journalId,
        JournalEntry(
          id = journalId,
          coopId = shuPeriod.coopId,
          staffUids = shuPeriod.staffUids,
          journalNo = journalNo,
          journalType = "JU",
          entryDate = entryDate,
          periodId = shuPeriod.periodId,
          referenceNo = "SHU-${shuPeriod.periodYear}",
          description = "Approved SHU Allocation FY ${shuPeriod.periodYear}",
          totalDebit = shuPeriod.netShu,
          totalCredit = shuPeriod.netShu,
          status = "POSTED",
          lines = lines,
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.putDoc(
        shuPeriod.coopId,
        "shu_periods",
        shuId,
        shuPeriod.copy(id = shuId, status = "APPROVED", allocationJournalId = journalId, createdAt = shuPeriod.createdAt ?: now, updatedAt = now),
      )
      for (ms in memberShares) {
        val msId = ms.id.ifBlank { "${shuId}_${ms.memberId}" }
        repo.putDoc(shuPeriod.coopId, "member_shu", msId, ms.copy(id = msId, shuId = shuId, createdAt = now, updatedAt = now))
      }
      markAccountsUsed(shuPeriod.coopId, lines.map { it.accountId }, now)
      repo.saveAuditLog(shuPeriod.coopId, shuPeriod.staffUids, actorRole, "SHU", "APPROVE_SHU", "ShuPeriod", shuId, "Approved SHU FY ${shuPeriod.periodYear} = ${formatIdr(shuPeriod.netShu)}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${shuPeriod.coopId}/shu_periods")
    Result.failure(e)
  }

  suspend fun payMemberShu(
    share: MemberShuShare,
    amount: Long,
    paymentDate: String,
    periodId: String,
    journalNo: String,
    shuPayableAcc: Account,
    cashAcc: Account,
    actorRole: String,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    val remaining = (share.totalShu - share.paidAmount).coerceAtLeast(0L)
    require(amount in 1L..remaining) { "Payout must be between Rp 1 and ${formatIdr(remaining)}." }
    require(com.example.core.isValidIsoDate(paymentDate)) { "Invalid payment date '$paymentDate'." }
    require(periodId.isNotBlank()) { "An open accounting period is required." }

    val now = CoopTimestamp.now()
    val journalId = repo.newId("jrn")
    val payId = repo.newId("spay")
    val refNo = "SHUPAY-${System.currentTimeMillis().toString().takeLast(6)}"
    val lines = listOf(
      JournalLine(shuPayableAcc.id, shuPayableAcc.code, shuPayableAcc.name, "", debit = amount, credit = 0L, memo = "SHU Payout ${share.memberName}"),
      JournalLine(cashAcc.id, cashAcc.code, cashAcc.name, "", debit = 0L, credit = amount, memo = "Cash paid for SHU"),
    )

    repo.runTx {
      repo.putDoc(
        share.coopId,
        "journals",
        journalId,
        JournalEntry(
          id = journalId,
          coopId = share.coopId,
          staffUids = share.staffUids,
          journalNo = journalNo,
          journalType = "JU",
          entryDate = paymentDate,
          periodId = periodId,
          referenceNo = refNo,
          description = "Member SHU Payout - ${share.memberName}",
          totalDebit = amount,
          totalCredit = amount,
          status = "POSTED",
          lines = lines,
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.putDoc(
        share.coopId,
        "shu_payments",
        payId,
        ShuPayment(
          id = payId,
          coopId = share.coopId,
          staffUids = share.staffUids,
          shuId = share.shuId,
          targetType = "MEMBER",
          targetId = share.memberId,
          targetName = share.memberName,
          amount = amount,
          paymentDate = paymentDate,
          referenceNo = refNo,
          journalId = journalId,
          createdAt = now,
          updatedAt = now,
        ),
      )
      val newPaid = share.paidAmount + amount
      val newStatus = if (newPaid >= share.totalShu) "PAID" else "PARTIAL"
      repo.putDoc(share.coopId, "member_shu", share.id, share.copy(paidAmount = newPaid, status = newStatus, updatedAt = now))
      markAccountsUsed(share.coopId, lines.map { it.accountId }, now)
      repo.saveAuditLog(share.coopId, share.staffUids, actorRole, "SHU", "PAY_MEMBER_SHU", "MemberShuShare", share.id, "Paid ${formatIdr(amount)} to ${share.memberName}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${share.coopId}/shu_payments")
    Result.failure(e)
  }

  suspend fun saveRatChecklistItem(item: RatChecklistItem, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(item.code.trim().length >= 2 && item.title.trim().length >= 3) {
      "RAT checklist code and title (>= 3 chars) are required."
    }
    val now = CoopTimestamp.now()
    val id = item.id.ifBlank { repo.newId("rat") }
    val saved = item.copy(
      id = id,
      code = item.code.trim(),
      title = item.title.trim(),
      createdAt = item.createdAt ?: now,
      updatedAt = now,
    )
    repo.runTx {
      repo.putDoc(item.coopId, "rat_checklists", id, saved)
      repo.saveAuditLog(item.coopId, item.staffUids, actorRole, "RAT", "UPDATE_RAT_ITEM", "RatChecklistItem", id, "${saved.code}: ${saved.title} (${if (saved.completed) "Done" else "Pending"})")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${item.coopId}/rat_checklists")
    Result.failure(e)
  }

  suspend fun saveCalendarTask(task: CalendarTask, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(task.title.trim().length >= 3) {
      "Task title must be at least 3 characters."
    }
    require(task.frequency in listOf("MONTHLY", "QUARTERLY", "ANNUAL")) {
      "Task frequency must be MONTHLY, QUARTERLY, or ANNUAL."
    }
    require(com.example.core.isValidIsoDate(task.dueDate)) {
      "Task due date must use valid yyyy-MM-dd format."
    }
    val now = CoopTimestamp.now()
    val id = task.id.ifBlank { repo.newId("cal") }
    val saved = task.copy(
      id = id,
      title = task.title.trim(),
      assignedRole = task.assignedRole.trim().ifBlank { "TREASURER" },
      createdAt = task.createdAt ?: now,
      updatedAt = now,
    )
    repo.runTx {
      repo.putDoc(task.coopId, "calendar_tasks", id, saved)
      repo.saveAuditLog(task.coopId, task.staffUids, actorRole, "RAT_CALENDAR", "SAVE_CALENDAR_TASK", "CalendarTask", id, "${saved.frequency}: ${saved.title}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${task.coopId}/calendar_tasks")
    Result.failure(e)
  }

  suspend fun executeValidatedImport(
    coopId: String,
    staffUids: List<String>,
    actorRole: String,
    fileName: String,
    format: String,
    mode: String,
    members: List<Member>,
    accounts: List<Account>,
    warningCount: Int,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    val now = CoopTimestamp.now()
    val logId = repo.newId("imp")
    repo.runTx {
      members.take(150).forEach { m ->
        val mId = m.id.ifBlank { repo.newId("mem") }
        repo.putDoc(coopId, "members", mId, m.copy(id = mId, createdAt = now, updatedAt = now))
      }
      accounts.take(150).forEach { a ->
        val aId = a.id.ifBlank { repo.newId("acc") }
        repo.putDoc(coopId, "accounts", aId, a.copy(id = aId, createdAt = now, updatedAt = now))
      }
      repo.putDoc(
        coopId,
        "import_logs",
        logId,
        ImportLog(
          id = logId,
          coopId = coopId,
          staffUids = staffUids,
          fileName = fileName,
          format = format,
          mode = mode,
          importedCounts = "Members=${members.size}, Accounts=${accounts.size}",
          errorCount = 0,
          warningCount = warningCount,
          status = "SUCCESS",
          actorUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.saveAuditLog(coopId, staffUids, actorRole, "IMPORT_EXPORT", "IMPORT_DATA", "ImportLog", logId, "Imported $fileName ($mode): ${members.size} members, ${accounts.size} accounts")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/$coopId/import_logs")
    Result.failure(e)
  }
}
