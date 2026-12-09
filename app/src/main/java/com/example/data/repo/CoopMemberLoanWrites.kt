package com.example.data.repo

import com.example.core.CoopTimestamp
import com.example.core.OperationType
import com.example.core.formatIdr
import com.example.core.handleStorageError
import com.example.data.model.Account
import com.example.data.model.CoopTransaction
import com.example.data.model.JournalEntry
import com.example.data.model.JournalLine
import com.example.data.model.LoanPayment
import com.example.data.model.Member
import com.example.data.model.MemberLoan
import com.example.data.model.SavingsMutation
import kotlinx.coroutines.CancellationException

internal class CoopMemberLoanWrites(private val repo: CoopRepository) {

  private suspend fun markAccountsUsed(coopId: String, accountIds: List<String>, now: CoopTimestamp) {
    accountIds.distinct().forEach { accId ->
      val acc = repo.getDoc<Account>(coopId, "accounts", accId)
      if (acc != null && !acc.usedInJournal) {
        repo.putDoc(coopId, "accounts", accId, acc.copy(usedInJournal = true, updatedAt = now))
      }
    }
  }

  suspend fun saveMember(member: Member, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(member.memberNo.trim().length >= 2 && member.fullName.trim().length >= 2) {
      "Member No. and Full Name must be at least 2 characters."
    }
    require(com.example.core.isValidPhoneOrBlank(member.phone)) {
      "Invalid member phone format."
    }
    val now = CoopTimestamp.now()
    val id = member.id.ifBlank { repo.newId("mem") }
    val saved = member.copy(
      id = id,
      memberNo = member.memberNo.trim(),
      fullName = member.fullName.trim(),
      phone = member.phone.trim(),
      createdAt = member.createdAt ?: now,
      updatedAt = now,
    )
    repo.runTx {
      repo.putDoc(member.coopId, "members", id, saved)
      repo.saveAuditLog(member.coopId, member.staffUids, actorRole, "MEMBERS", "SAVE_MEMBER", "Member", id, "Saved member ${member.memberNo} ${member.fullName}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${member.coopId}/members")
    Result.failure(e)
  }

  suspend fun recordSavingsMutation(
    coopId: String,
    staffUids: List<String>,
    actorRole: String,
    member: Member,
    savingsType: String,
    direction: String,
    amount: Long,
    date: String,
    billingMonth: String,
    periodId: String,
    journalNo: String,
    lines: List<JournalLine>,
    notes: String,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    require(amount > 0L) { "Amount must be positive." }
    require(com.example.core.isValidIsoDate(date)) { "Invalid date '$date'." }
    require(periodId.isNotBlank()) { "An open accounting period is required." }
    require(lines.sumOf { it.debit } == amount && lines.sumOf { it.credit } == amount) {
      "Journal lines must balance to transaction amount."
    }
    if (direction == "WITHDRAWAL") {
      val currentBal = when (savingsType) {
        "PRINCIPAL" -> member.principalBalance
        "MANDATORY" -> member.mandatoryBalance
        else -> member.voluntaryBalance
      }
      require(amount <= currentBal) { "Insufficient $savingsType savings balance." }
    }

    val now = CoopTimestamp.now()
    val journalId = repo.newId("jrn")
    val txId = repo.newId("tx")
    val mutId = repo.newId("mut")
    val refNo = "SAV-${System.currentTimeMillis().toString().takeLast(6)}"

    repo.runTx {
      repo.putDoc(
        coopId,
        "journals",
        journalId,
        JournalEntry(
          id = journalId,
          coopId = coopId,
          staffUids = staffUids,
          journalNo = journalNo,
          journalType = "JU",
          entryDate = date,
          periodId = periodId,
          unitId = "bu_02",
          referenceNo = refNo,
          description = "$direction $savingsType savings - ${member.fullName}",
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
        coopId,
        "transactions",
        txId,
        CoopTransaction(
          id = txId,
          coopId = coopId,
          staffUids = staffUids,
          txNo = refNo,
          category = "SAVINGS",
          subType = "${savingsType}_$direction",
          txDate = date,
          periodId = periodId,
          unitId = "bu_02",
          memberId = member.id,
          amount = amount,
          journalId = journalId,
          referenceNo = refNo,
          description = "$direction $savingsType - ${member.fullName}",
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.putDoc(
        coopId,
        "savings_mutations",
        mutId,
        SavingsMutation(
          id = mutId,
          coopId = coopId,
          staffUids = staffUids,
          memberId = member.id,
          memberName = member.fullName,
          savingsType = savingsType,
          direction = direction,
          amount = amount,
          mutationDate = date,
          billingMonth = billingMonth,
          referenceNo = refNo,
          journalId = journalId,
          notes = notes,
          createdAt = now,
          updatedAt = now,
        ),
      )
      val latestMember = repo.getDoc<Member>(coopId, "members", member.id) ?: member
      val delta = if (direction == "DEPOSIT") amount else -amount
      val updatedMember = when (savingsType) {
        "PRINCIPAL" -> latestMember.copy(principalBalance = (latestMember.principalBalance + delta).coerceAtLeast(0L), updatedAt = now)
        "MANDATORY" -> latestMember.copy(mandatoryBalance = (latestMember.mandatoryBalance + delta).coerceAtLeast(0L), updatedAt = now)
        else -> latestMember.copy(voluntaryBalance = (latestMember.voluntaryBalance + delta).coerceAtLeast(0L), updatedAt = now)
      }
      repo.putDoc(coopId, "members", member.id, updatedMember)
      markAccountsUsed(coopId, lines.map { it.accountId }, now)
      repo.saveAuditLog(coopId, staffUids, actorRole, "SAVINGS", "${direction}_$savingsType", "Member", member.id, "${member.fullName} $direction ${formatIdr(amount)}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/$coopId/savings_mutations")
    Result.failure(e)
  }

  suspend fun recordBulkMandatorySavings(
    coopId: String,
    staffUids: List<String>,
    actorRole: String,
    membersToBill: List<Member>,
    amountPerMember: Long,
    date: String,
    billingMonth: String,
    periodId: String,
    journalNo: String,
    cashAccount: Account,
    mandatoryAccount: Account,
  ): Result<Int> = try {
    val uid = repo.requireUserId()
    require(com.example.core.isValidIsoMonth(billingMonth)) { "Invalid billing month '$billingMonth' (expected yyyy-MM)." }
    require(membersToBill.isNotEmpty() && membersToBill.all { it.status == "ACTIVE" } && amountPerMember > 0L) {
      "Select at least one unpaid active member and positive amount."
    }
    require(periodId.isNotBlank()) { "An open accounting period is required." }
    val total = amountPerMember * membersToBill.size
    val now = CoopTimestamp.now()
    val journalId = repo.newId("jrn")
    val txId = repo.newId("tx")
    val refNo = "BULK-$billingMonth"
    val lines = listOf(
      JournalLine(cashAccount.id, cashAccount.code, cashAccount.name, "bu_02", debit = total, credit = 0L, memo = "Bulk mandatory savings $billingMonth (${membersToBill.size} members)"),
      JournalLine(mandatoryAccount.id, mandatoryAccount.code, mandatoryAccount.name, "bu_02", debit = 0L, credit = total, memo = "Simpanan Wajib $billingMonth"),
    )

    repo.runTx {
      repo.putDoc(
        coopId,
        "journals",
        journalId,
        JournalEntry(
          id = journalId,
          coopId = coopId,
          staffUids = staffUids,
          journalNo = journalNo,
          journalType = "JU",
          entryDate = date,
          periodId = periodId,
          unitId = "bu_02",
          referenceNo = refNo,
          description = "Bulk Monthly Mandatory Savings ($billingMonth) - ${membersToBill.size} members",
          totalDebit = total,
          totalCredit = total,
          status = "POSTED",
          lines = lines,
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.putDoc(
        coopId,
        "transactions",
        txId,
        CoopTransaction(
          id = txId,
          coopId = coopId,
          staffUids = staffUids,
          txNo = refNo,
          category = "SAVINGS",
          subType = "BULK_MANDATORY",
          txDate = date,
          periodId = periodId,
          unitId = "bu_02",
          amount = total,
          journalId = journalId,
          referenceNo = refNo,
          description = "Bulk Mandatory Savings $billingMonth (${membersToBill.size} members)",
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      for (m in membersToBill) {
        val mutId = repo.newId("mut")
        repo.putDoc(
          coopId,
          "savings_mutations",
          mutId,
          SavingsMutation(
            id = mutId,
            coopId = coopId,
            staffUids = staffUids,
            memberId = m.id,
            memberName = m.fullName,
            savingsType = "MANDATORY",
            direction = "DEPOSIT",
            amount = amountPerMember,
            mutationDate = date,
            billingMonth = billingMonth,
            referenceNo = refNo,
            journalId = journalId,
            notes = "Bulk collection $billingMonth",
            createdAt = now,
            updatedAt = now,
          ),
        )
        val latest = repo.getDoc<Member>(coopId, "members", m.id) ?: m
        repo.putDoc(coopId, "members", m.id, latest.copy(mandatoryBalance = latest.mandatoryBalance + amountPerMember, updatedAt = now))
      }
      markAccountsUsed(coopId, listOf(cashAccount.id, mandatoryAccount.id), now)
      repo.saveAuditLog(coopId, staffUids, actorRole, "SAVINGS", "BULK_MANDATORY", "JournalEntry", journalId, "Bulk mandatory $billingMonth for ${membersToBill.size} members = ${formatIdr(total)}")
    }
    Result.success(membersToBill.size)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/$coopId/savings_mutations")
    Result.failure(e)
  }

  suspend fun disburseLoan(
    coopId: String,
    staffUids: List<String>,
    actorRole: String,
    member: Member,
    loanNo: String,
    principal: Long,
    interestRatePct: Double,
    termMonths: Int,
    disburseDate: String,
    dueDate: String,
    periodId: String,
    journalNo: String,
    lines: List<JournalLine>,
    notes: String,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    require(member.status == "ACTIVE") { "Member must be ACTIVE to receive a loan." }
    require(loanNo.trim().isNotBlank() && principal > 0L) { "Loan No. and positive principal are required." }
    require(termMonths in 1..360 && interestRatePct in 0.0..100.0) { "Term must be 1..360 months and rate 0..100%." }
    require(com.example.core.isValidIsoDate(disburseDate) && com.example.core.isValidIsoDate(dueDate)) {
      "Disburse and due dates must be valid yyyy-MM-dd dates."
    }
    require(com.example.core.compareIsoDates(disburseDate, dueDate) <= 0) {
      "Due date must be on or after disbursement date."
    }
    require(periodId.isNotBlank()) { "An open accounting period is required." }
    val now = CoopTimestamp.now()
    val journalId = repo.newId("jrn")
    val txId = repo.newId("tx")
    val loanId = repo.newId("loan")

    repo.runTx {
      repo.putDoc(
        coopId,
        "journals",
        journalId,
        JournalEntry(
          id = journalId,
          coopId = coopId,
          staffUids = staffUids,
          journalNo = journalNo,
          journalType = "JU",
          entryDate = disburseDate,
          periodId = periodId,
          unitId = "bu_02",
          referenceNo = loanNo,
          description = "Loan Disbursement $loanNo - ${member.fullName}",
          totalDebit = principal,
          totalCredit = principal,
          status = "POSTED",
          lines = lines,
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.putDoc(
        coopId,
        "transactions",
        txId,
        CoopTransaction(
          id = txId,
          coopId = coopId,
          staffUids = staffUids,
          txNo = loanNo,
          category = "LOAN",
          subType = "LOAN_DISBURSEMENT",
          txDate = disburseDate,
          periodId = periodId,
          unitId = "bu_02",
          memberId = member.id,
          amount = principal,
          journalId = journalId,
          referenceNo = loanNo,
          description = "Loan Disbursement - ${member.fullName}",
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.putDoc(
        coopId,
        "loans",
        loanId,
        MemberLoan(
          id = loanId,
          coopId = coopId,
          staffUids = staffUids,
          memberId = member.id,
          memberName = member.fullName,
          loanNo = loanNo,
          unitId = "bu_02",
          disbursementDate = disburseDate,
          dueDate = dueDate,
          principalAmount = principal,
          interestRatePct = interestRatePct,
          termMonths = termMonths,
          principalPaid = 0L,
          interestPaid = 0L,
          status = "ACTIVE",
          journalId = journalId,
          notes = notes,
          createdAt = now,
          updatedAt = now,
        ),
      )
      val latestMember = repo.getDoc<Member>(coopId, "members", member.id) ?: member
      repo.putDoc(coopId, "members", member.id, latestMember.copy(outstandingLoan = latestMember.outstandingLoan + principal, updatedAt = now))
      markAccountsUsed(coopId, lines.map { it.accountId }, now)
      repo.saveAuditLog(coopId, staffUids, actorRole, "LOANS", "DISBURSE_LOAN", "MemberLoan", loanId, "Disbursed $loanNo to ${member.fullName}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/$coopId/loans")
    Result.failure(e)
  }

  suspend fun recordLoanPayment(
    loan: MemberLoan,
    principalPaid: Long,
    interestPaid: Long,
    penaltyPaid: Long,
    paymentDate: String,
    periodId: String,
    journalNo: String,
    lines: List<JournalLine>,
    actorRole: String,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    require(loan.status != "PAID_OFF") { "Loan is already paid off." }
    require(com.example.core.isValidIsoDate(paymentDate)) { "Payment date must use valid yyyy-MM-dd format." }
    require(com.example.core.compareIsoDates(loan.disbursementDate, paymentDate) <= 0) {
      "Payment date cannot be earlier than disbursement date (${loan.disbursementDate})."
    }
    require(principalPaid >= 0L && interestPaid >= 0L && penaltyPaid >= 0L) { "Payment components cannot be negative." }
    val totalCash = principalPaid + interestPaid + penaltyPaid
    require(totalCash > 0L) { "Payment must exceed Rp 0." }
    require(principalPaid <= loan.remainingPrincipal) { "Principal paid exceeds remaining loan balance." }

    val now = CoopTimestamp.now()
    val journalId = repo.newId("jrn")
    val txId = repo.newId("tx")
    val payId = repo.newId("lpay")
    val refNo = "INST-${System.currentTimeMillis().toString().takeLast(6)}"

    repo.runTx {
      repo.putDoc(
        loan.coopId,
        "journals",
        journalId,
        JournalEntry(
          id = journalId,
          coopId = loan.coopId,
          staffUids = loan.staffUids,
          journalNo = journalNo,
          journalType = "JU",
          entryDate = paymentDate,
          periodId = periodId,
          unitId = "bu_02",
          referenceNo = refNo,
          description = "Loan Installment ${loan.loanNo} - ${loan.memberName}",
          totalDebit = totalCash,
          totalCredit = totalCash,
          status = "POSTED",
          lines = lines,
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.putDoc(
        loan.coopId,
        "transactions",
        txId,
        CoopTransaction(
          id = txId,
          coopId = loan.coopId,
          staffUids = loan.staffUids,
          txNo = refNo,
          category = "LOAN",
          subType = "LOAN_INSTALLMENT",
          txDate = paymentDate,
          periodId = periodId,
          unitId = "bu_02",
          memberId = loan.memberId,
          amount = totalCash,
          journalId = journalId,
          referenceNo = refNo,
          description = "Installment ${loan.loanNo}",
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      repo.putDoc(
        loan.coopId,
        "loan_payments",
        payId,
        LoanPayment(
          id = payId,
          coopId = loan.coopId,
          staffUids = loan.staffUids,
          loanId = loan.id,
          memberId = loan.memberId,
          paymentDate = paymentDate,
          principalPaid = principalPaid,
          interestPaid = interestPaid,
          penaltyPaid = penaltyPaid,
          referenceNo = refNo,
          journalId = journalId,
          createdAt = now,
          updatedAt = now,
        ),
      )
      val newPrincipalPaid = loan.principalPaid + principalPaid
      val newStatus = if (newPrincipalPaid >= loan.principalAmount) "PAID_OFF" else loan.status
      repo.putDoc(
        loan.coopId,
        "loans",
        loan.id,
        loan.copy(
          principalPaid = newPrincipalPaid,
          interestPaid = loan.interestPaid + interestPaid,
          status = newStatus,
          updatedAt = now,
        ),
      )
      if (principalPaid > 0L) {
        val member = repo.getDoc<Member>(loan.coopId, "members", loan.memberId)
        if (member != null) {
          repo.putDoc(
            loan.coopId,
            "members",
            member.id,
            member.copy(outstandingLoan = (member.outstandingLoan - principalPaid).coerceAtLeast(0L), updatedAt = now),
          )
        }
      }
      markAccountsUsed(loan.coopId, lines.map { it.accountId }, now)
      repo.saveAuditLog(loan.coopId, loan.staffUids, actorRole, "LOANS", "LOAN_INSTALLMENT", "MemberLoan", loan.id, "Installment ${loan.loanNo}: P=${formatIdr(principalPaid)}, I=${formatIdr(interestPaid)}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${loan.coopId}/loan_payments")
    Result.failure(e)
  }

  suspend fun updateLoanStatus(loan: MemberLoan, newStatus: String, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(loan.status != "PAID_OFF") { "Paid off loans cannot be reopened or marked overdue." }
    require(newStatus in listOf("ACTIVE", "OVERDUE")) { "Invalid status transition." }
    val now = CoopTimestamp.now()
    repo.runTx {
      repo.putDoc(loan.coopId, "loans", loan.id, loan.copy(status = newStatus, updatedAt = now))
      repo.saveAuditLog(loan.coopId, loan.staffUids, actorRole, "LOANS", "SET_LOAN_$newStatus", "MemberLoan", loan.id, "Loan ${loan.loanNo} marked $newStatus")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "cooperatives/${loan.coopId}/loans/${loan.id}")
    Result.failure(e)
  }
}
