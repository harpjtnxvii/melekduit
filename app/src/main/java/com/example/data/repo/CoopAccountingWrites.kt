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
import com.example.data.model.CoopTransaction
import com.example.data.model.Cooperative
import com.example.data.model.FixedAsset
import com.example.data.model.JournalEntry
import com.example.data.model.JournalLine
import com.example.data.model.Member
import com.example.data.model.MemberLoan
import com.example.data.model.MemberShuShare
import com.example.data.model.RatChecklistItem
import com.example.data.model.ReconciliationRecord
import com.example.data.model.ShuPeriod
import kotlinx.coroutines.CancellationException

class CoopWriteService(private val repo: CoopRepository) {

  private val memberLoanWrites = CoopMemberLoanWrites(repo)
  private val governanceWrites = CoopGovernanceWrites(repo)

  suspend fun markAccountsUsed(coopId: String, accountIds: List<String>, now: CoopTimestamp) {
    accountIds.distinct().forEach { accId ->
      val acc = repo.getDoc<Account>(coopId, "accounts", accId)
      if (acc != null && !acc.usedInJournal) {
        repo.putDoc(coopId, "accounts", accId, acc.copy(usedInJournal = true, updatedAt = now))
      }
    }
  }

  suspend fun updateCooperativeProfile(coop: Cooperative, actorRole: String): Result<Unit> =
    governanceWrites.updateCooperativeProfile(coop, actorRole)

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
  ): Result<Unit> =
    governanceWrites.upsertStaffMembership(coop, targetUid, email, displayName, role, status, actorRole, assignedUnitIds, isExisting)

  suspend fun saveBusinessUnit(unit: BusinessUnit, actorRole: String): Result<Unit> =
    governanceWrites.saveBusinessUnit(unit, actorRole)

  suspend fun saveBankAccount(bank: BankAccount, actorRole: String): Result<Unit> =
    governanceWrites.saveBankAccount(bank, actorRole)

  suspend fun createAccountingPeriod(period: AccountingPeriod, actorRole: String): Result<Unit> =
    governanceWrites.createAccountingPeriod(period, actorRole)

  suspend fun togglePeriodStatus(period: AccountingPeriod, actorRole: String): Result<Unit> =
    governanceWrites.togglePeriodStatus(period, actorRole)

  suspend fun saveAccount(account: Account, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(account.code.trim().length >= 2 && account.name.trim().length >= 2) {
      "Account code and name must be at least 2 characters."
    }
    require(account.category in listOf("ASSET", "LIABILITY", "EQUITY", "REVENUE", "EXPENSE")) {
      "Invalid account category."
    }
    val now = CoopTimestamp.now()
    val id = account.id.ifBlank { repo.newId("acc") }
    val saved = account.copy(
      id = id,
      code = account.code.trim(),
      name = account.name.trim(),
      createdAt = account.createdAt ?: now,
      updatedAt = now,
    )
    repo.runTx {
      repo.putDoc(account.coopId, "accounts", id, saved)
      repo.saveAuditLog(account.coopId, account.staffUids, actorRole, "COA", "SAVE_ACCOUNT", "Account", id, "Saved COA ${account.code} ${account.name}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${account.coopId}/accounts")
    Result.failure(e)
  }

  suspend fun deleteOrDeactivateAccount(account: Account, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    val now = CoopTimestamp.now()
    repo.runTx {
      if (account.usedInJournal) {
        repo.putDoc(account.coopId, "accounts", account.id, account.copy(status = "INACTIVE", updatedAt = now))
        repo.saveAuditLog(account.coopId, account.staffUids, actorRole, "COA", "DEACTIVATE_ACCOUNT", "Account", account.id, "Deactivated used COA ${account.code}")
      } else {
        repo.deleteDoc(account.coopId, "accounts", account.id)
        repo.saveAuditLog(account.coopId, account.staffUids, actorRole, "COA", "DELETE_ACCOUNT", "Account", account.id, "Deleted unused COA ${account.code}")
      }
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.DELETE, "cooperatives/${account.coopId}/accounts/${account.id}")
    Result.failure(e)
  }

  suspend fun postAtomicTransactionAndJournal(
    coopId: String,
    staffUids: List<String>,
    actorRole: String,
    txCategory: String,
    txSubType: String,
    txDate: String,
    periodId: String,
    unitId: String,
    memberId: String,
    amount: Long,
    referenceNo: String,
    description: String,
    journalType: String,
    journalNo: String,
    lines: List<JournalLine>,
  ): Result<String> = try {
    val uid = repo.requireUserId()
    require(amount > 0L) { "Transaction amount must be positive." }
    require(com.example.core.isValidIsoDate(txDate)) { "Invalid transaction date '$txDate' (yyyy-MM-dd)." }
    require(periodId.isNotBlank()) { "An open accounting period is required." }
    require(description.trim().length >= 2) { "Transaction description must be at least 2 characters." }
    require(lines.size >= 2) { "Journal must contain at least 2 lines." }
    val totalD = lines.sumOf { it.debit }
    val totalC = lines.sumOf { it.credit }
    require(totalD > 0L && totalD == totalC) { "Journal must be positive and balanced (Debit == Credit)." }

    val now = CoopTimestamp.now()
    val journalId = repo.newId("jrn")
    val txId = repo.newId("tx")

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
          journalType = journalType,
          entryDate = txDate,
          periodId = periodId,
          unitId = unitId,
          referenceNo = referenceNo,
          description = description,
          totalDebit = totalD,
          totalCredit = totalC,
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
          txNo = "TX-${System.currentTimeMillis().toString().takeLast(6)}",
          category = txCategory,
          subType = txSubType,
          txDate = txDate,
          periodId = periodId,
          unitId = unitId,
          memberId = memberId,
          amount = amount,
          journalId = journalId,
          referenceNo = referenceNo,
          description = description,
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      markAccountsUsed(coopId, lines.map { it.accountId }, now)
      repo.saveAuditLog(coopId, staffUids, actorRole, "TRANSACTIONS", "POST_$txCategory", "JournalEntry", journalId, "$journalNo: $description (${formatIdr(amount)})")
    }
    Result.success(journalId)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/$coopId/journals")
    Result.failure(e)
  }

  suspend fun reversePostedJournal(
    journal: JournalEntry,
    reversalNo: String,
    reversalDate: String,
    actorRole: String,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    require(journal.status == "POSTED" && journal.reversesJournalId.isBlank()) { "Only original POSTED journals can be reversed." }
    require(com.example.core.isValidIsoDate(reversalDate)) { "Invalid reversal date '$reversalDate'." }
    val now = CoopTimestamp.now()
    val revId = repo.newId("jrn")
    val reversedLines = journal.lines.map {
      it.copy(debit = it.credit, credit = it.debit, memo = "Reversal: ${it.memo}")
    }
    val revEntry = JournalEntry(
      id = revId,
      coopId = journal.coopId,
      staffUids = journal.staffUids,
      journalNo = reversalNo,
      journalType = journal.journalType,
      entryDate = reversalDate,
      periodId = journal.periodId,
      unitId = journal.unitId,
      referenceNo = journal.journalNo,
      description = "Reversal of ${journal.journalNo}: ${journal.description}",
      totalDebit = journal.totalCredit,
      totalCredit = journal.totalDebit,
      status = "POSTED",
      reversesJournalId = journal.id,
      lines = reversedLines,
      createdByUid = uid,
      createdAt = now,
      updatedAt = now,
    )
    repo.runTx {
      repo.putDoc(journal.coopId, "journals", revId, revEntry)
      repo.putDoc(journal.coopId, "journals", journal.id, journal.copy(status = "REVERSED", reversedByJournalId = revId, updatedAt = now))
      repo.saveAuditLog(journal.coopId, journal.staffUids, actorRole, "JOURNAL", "REVERSE_JOURNAL", "JournalEntry", journal.id, "Reversed ${journal.journalNo} with $reversalNo")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "cooperatives/${journal.coopId}/journals/${journal.id}")
    Result.failure(e)
  }

  suspend fun saveMember(member: Member, actorRole: String): Result<Unit> =
    memberLoanWrites.saveMember(member, actorRole)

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
  ): Result<Unit> =
    memberLoanWrites.recordSavingsMutation(coopId, staffUids, actorRole, member, savingsType, direction, amount, date, billingMonth, periodId, journalNo, lines, notes)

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
  ): Result<Int> =
    memberLoanWrites.recordBulkMandatorySavings(coopId, staffUids, actorRole, membersToBill, amountPerMember, date, billingMonth, periodId, journalNo, cashAccount, mandatoryAccount)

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
  ): Result<Unit> =
    memberLoanWrites.disburseLoan(coopId, staffUids, actorRole, member, loanNo, principal, interestRatePct, termMonths, disburseDate, dueDate, periodId, journalNo, lines, notes)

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
  ): Result<Unit> =
    memberLoanWrites.recordLoanPayment(loan, principalPaid, interestPaid, penaltyPaid, paymentDate, periodId, journalNo, lines, actorRole)

  suspend fun updateLoanStatus(loan: MemberLoan, newStatus: String, actorRole: String): Result<Unit> =
    memberLoanWrites.updateLoanStatus(loan, newStatus, actorRole)

  suspend fun saveReconciliationWithAdjustment(
    recon: ReconciliationRecord,
    periodId: String,
    journalNo: String,
    lines: List<JournalLine>,
    actorRole: String,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    require(recon.officerName.trim().length >= 2) { "Verifying officer name must be at least 2 characters." }
    require(recon.physicalOrStatementBalance >= 0L) { "Physical/statement balance cannot be negative." }
    if (lines.isNotEmpty()) {
      val d = lines.sumOf { it.debit }
      val c = lines.sumOf { it.credit }
      require(d > 0L && d == c) { "Adjustment journal must be positive and balanced." }
    }
    val now = CoopTimestamp.now()
    val reconId = repo.newId("rec")
    var journalId = ""

    repo.runTx {
      if (lines.isNotEmpty()) {
        val total = lines.sumOf { it.debit }
        journalId = repo.newId("jrn")
        repo.putDoc(
          recon.coopId,
          "journals",
          journalId,
          JournalEntry(
            id = journalId,
            coopId = recon.coopId,
            staffUids = recon.staffUids,
            journalNo = journalNo,
            journalType = "AJ",
            entryDate = recon.reconDate,
            periodId = periodId,
            unitId = recon.unitId,
            referenceNo = recon.reconType,
            description = "${recon.reconType} Reconciliation/Adjustment: ${recon.notes}",
            totalDebit = total,
            totalCredit = total,
            status = "POSTED",
            lines = lines,
            createdByUid = uid,
            createdAt = now,
            updatedAt = now,
          ),
        )
        markAccountsUsed(recon.coopId, lines.map { it.accountId }, now)
      }
      repo.putDoc(
        recon.coopId,
        "reconciliations",
        reconId,
        recon.copy(id = reconId, adjustmentJournalId = journalId, createdAt = now, updatedAt = now),
      )
      repo.saveAuditLog(recon.coopId, recon.staffUids, actorRole, "RECONCILIATION", "POST_${recon.reconType}", "ReconciliationRecord", reconId, "Saved ${recon.reconType} recon diff=${formatIdr(recon.difference)}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${recon.coopId}/reconciliations")
    Result.failure(e)
  }

  suspend fun saveFixedAsset(asset: FixedAsset, actorRole: String): Result<Unit> = try {
    repo.requireUserId()
    require(asset.assetCode.trim().length >= 2 && asset.name.trim().length >= 2) {
      "Asset code and name must be at least 2 characters."
    }
    require(asset.acquisitionDate.isBlank() || com.example.core.isValidIsoDate(asset.acquisitionDate)) {
      "Acquisition date must use valid yyyy-MM-dd format."
    }
    require(asset.acquisitionCost > 0L) { "Acquisition cost must be greater than Rp 0." }
    require(asset.residualValue in 0L..asset.acquisitionCost) { "Residual value must be between Rp 0 and acquisition cost." }
    require(asset.isLand || asset.usefulLifeMonths in 1..1200) { "Useful life must be 1..1200 months." }
    val now = CoopTimestamp.now()
    val id = asset.id.ifBlank { repo.newId("ast") }
    val saved = asset.copy(id = id, createdAt = asset.createdAt ?: now, updatedAt = now)
    repo.runTx {
      repo.putDoc(asset.coopId, "fixed_assets", id, saved)
      repo.saveAuditLog(asset.coopId, asset.staffUids, actorRole, "FIXED_ASSETS", "SAVE_ASSET", "FixedAsset", id, "Saved asset ${asset.assetCode} ${asset.name}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${asset.coopId}/fixed_assets")
    Result.failure(e)
  }

  suspend fun disposeFixedAssetWithJournal(
    asset: FixedAsset,
    disposalDate: String,
    proceeds: Long,
    periodId: String,
    journalNo: String,
    cashAcc: Account?,
    fixedAssetAcc: Account?,
    accumDepAcc: Account?,
    gainAcc: Account?,
    lossAcc: Account?,
    actorRole: String,
  ): Result<Unit> = try {
    val uid = repo.requireUserId()
    require(asset.status == "ACTIVE") { "Only ACTIVE assets can be disposed." }
    require(proceeds >= 0L) { "Disposal proceeds cannot be negative." }
    val now = CoopTimestamp.now()
    repo.runTx {
      repo.putDoc(
        asset.coopId,
        "fixed_assets",
        asset.id,
        asset.copy(status = "DISPOSED", disposalDate = disposalDate, disposalProceeds = proceeds, updatedAt = now),
      )
      if (fixedAssetAcc != null && cashAcc != null && accumDepAcc != null && gainAcc != null && lossAcc != null && asset.acquisitionCost > 0L) {
        val bookVal = (asset.acquisitionCost - asset.accumulatedDep).coerceAtLeast(0L)
        val gainLoss = proceeds - bookVal
        val lines = mutableListOf<JournalLine>()
        if (proceeds > 0L) {
          lines += JournalLine(cashAcc.id, cashAcc.code, cashAcc.name, asset.unitId, debit = proceeds, credit = 0L, memo = "Proceeds ${asset.assetCode}")
        }
        if (asset.accumulatedDep > 0L) {
          lines += JournalLine(accumDepAcc.id, accumDepAcc.code, accumDepAcc.name, asset.unitId, debit = asset.accumulatedDep, credit = 0L, memo = "Clear Accum Dep ${asset.assetCode}")
        }
        if (gainLoss < 0L) {
          lines += JournalLine(lossAcc.id, lossAcc.code, lossAcc.name, asset.unitId, debit = -gainLoss, credit = 0L, memo = "Loss on Disposal ${asset.assetCode}")
        }
        lines += JournalLine(fixedAssetAcc.id, fixedAssetAcc.code, fixedAssetAcc.name, asset.unitId, debit = 0L, credit = asset.acquisitionCost, memo = "Derecognize ${asset.assetCode}")
        if (gainLoss > 0L) {
          lines += JournalLine(gainAcc.id, gainAcc.code, gainAcc.name, asset.unitId, debit = 0L, credit = gainLoss, memo = "Gain on Disposal ${asset.assetCode}")
        }
        val totalD = lines.sumOf { it.debit }
        val totalC = lines.sumOf { it.credit }
        if (lines.size >= 2 && totalD > 0L && totalD == totalC) {
          val jId = repo.newId("jrn")
          repo.putDoc(
            asset.coopId,
            "journals",
            jId,
            JournalEntry(
              id = jId,
              coopId = asset.coopId,
              staffUids = asset.staffUids,
              journalNo = journalNo,
              journalType = "AJ",
              entryDate = disposalDate,
              periodId = periodId,
              unitId = asset.unitId,
              referenceNo = asset.assetCode,
              description = "Fixed Asset Disposal: ${asset.assetCode} ${asset.name}",
              totalDebit = totalD,
              totalCredit = totalC,
              status = "POSTED",
              lines = lines,
              createdByUid = uid,
              createdAt = now,
              updatedAt = now,
            ),
          )
          markAccountsUsed(asset.coopId, lines.map { it.accountId }, now)
        }
      }
      repo.saveAuditLog(asset.coopId, asset.staffUids, actorRole, "FIXED_ASSETS", "DISPOSE_ASSET", "FixedAsset", asset.id, "Disposed ${asset.assetCode} for ${formatIdr(proceeds)}")
    }
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/${asset.coopId}/fixed_assets")
    Result.failure(e)
  }

  suspend fun postMonthlyDepreciation(
    coopId: String,
    staffUids: List<String>,
    actorRole: String,
    monthIso: String,
    entryDate: String,
    periodId: String,
    journalNo: String,
    assetAmounts: List<Pair<FixedAsset, Long>>,
    depExpenseAcc: Account,
    accumDepAcc: Account,
  ): Result<Int> = try {
    val uid = repo.requireUserId()
    require(com.example.core.isValidIsoMonth(monthIso)) { "Invalid depreciation month '$monthIso'." }
    val total = assetAmounts.sumOf { it.second }
    require(assetAmounts.isNotEmpty() && total > 0L) { "No eligible depreciable assets for $monthIso." }
    val now = CoopTimestamp.now()
    val journalId = repo.newId("jrn")
    val lines = listOf(
      JournalLine(depExpenseAcc.id, depExpenseAcc.code, depExpenseAcc.name, "", debit = total, credit = 0L, memo = "Monthly Depreciation $monthIso"),
      JournalLine(accumDepAcc.id, accumDepAcc.code, accumDepAcc.name, "", debit = 0L, credit = total, memo = "Accumulated Depreciation $monthIso"),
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
          journalType = "AJ",
          entryDate = entryDate,
          periodId = periodId,
          referenceNo = "DEP-$monthIso",
          description = "Monthly Depreciation ($monthIso) for ${assetAmounts.size} asset(s)",
          totalDebit = total,
          totalCredit = total,
          status = "POSTED",
          lines = lines,
          createdByUid = uid,
          createdAt = now,
          updatedAt = now,
        ),
      )
      for ((asset, amt) in assetAmounts) {
        repo.putDoc(
          coopId,
          "fixed_assets",
          asset.id,
          asset.copy(accumulatedDep = asset.accumulatedDep + amt, lastDepMonth = monthIso, updatedAt = now),
        )
      }
      markAccountsUsed(coopId, listOf(depExpenseAcc.id, accumDepAcc.id), now)
      repo.saveAuditLog(coopId, staffUids, actorRole, "FIXED_ASSETS", "POST_DEPRECIATION", "JournalEntry", journalId, "Posted $monthIso depreciation = ${formatIdr(total)}")
    }
    Result.success(assetAmounts.size)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.WRITE, "cooperatives/$coopId/fixed_assets")
    Result.failure(e)
  }

  suspend fun saveBudgetItem(item: BudgetItem, actorRole: String): Result<Unit> =
    governanceWrites.saveBudgetItem(item, actorRole)

  suspend fun deleteBudgetItem(item: BudgetItem, actorRole: String): Result<Unit> =
    governanceWrites.deleteBudgetItem(item, actorRole)

  suspend fun saveCalkNote(note: CalkNote, actorRole: String): Result<Unit> =
    governanceWrites.saveCalkNote(note, actorRole)

  suspend fun approveShuDistribution(
    shuPeriod: ShuPeriod,
    memberShares: List<MemberShuShare>,
    entryDate: String,
    journalNo: String,
    retainedShuAcc: Account,
    reservesAcc: Account,
    shuPayableAcc: Account,
    actorRole: String,
  ): Result<Unit> =
    governanceWrites.approveShuDistribution(shuPeriod, memberShares, entryDate, journalNo, retainedShuAcc, reservesAcc, shuPayableAcc, actorRole)

  suspend fun payMemberShu(
    share: MemberShuShare,
    amount: Long,
    paymentDate: String,
    periodId: String,
    journalNo: String,
    shuPayableAcc: Account,
    cashAcc: Account,
    actorRole: String,
  ): Result<Unit> =
    governanceWrites.payMemberShu(share, amount, paymentDate, periodId, journalNo, shuPayableAcc, cashAcc, actorRole)

  suspend fun saveRatChecklistItem(item: RatChecklistItem, actorRole: String): Result<Unit> =
    governanceWrites.saveRatChecklistItem(item, actorRole)

  suspend fun saveCalendarTask(task: CalendarTask, actorRole: String): Result<Unit> =
    governanceWrites.saveCalendarTask(task, actorRole)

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
  ): Result<Unit> =
    governanceWrites.executeValidatedImport(coopId, staffUids, actorRole, fileName, format, mode, members, accounts, warningCount)
}
