package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.currentMonthIso
import com.example.core.currentYearInt
import com.example.core.formatIdr
import com.example.core.friendlyStorageError
import com.example.core.isValidIsoMonth
import com.example.core.isValidPhoneOrBlank
import com.example.core.todayIso
import com.example.data.model.Account
import com.example.data.model.AccountingPeriod
import com.example.data.model.AuditLog
import com.example.data.model.BankAccount
import com.example.data.model.BudgetItem
import com.example.data.model.BusinessUnit
import com.example.data.model.CalendarTask
import com.example.data.model.CalkNote
import com.example.data.model.CoopRole
import com.example.data.model.CoopTransaction
import com.example.data.model.Cooperative
import com.example.data.model.FixedAsset
import com.example.data.model.ImportLog
import com.example.data.model.JournalEntry
import com.example.data.model.LoanPayment
import com.example.data.model.Member
import com.example.data.model.MemberLoan
import com.example.data.model.MemberShuShare
import com.example.data.model.RatChecklistItem
import com.example.data.model.ReconciliationRecord
import com.example.data.model.SavingsMutation
import com.example.data.model.ShuAllocationItem
import com.example.data.model.ShuPayment
import com.example.data.model.ShuPeriod
import com.example.data.model.StaffMembership
import com.example.data.model.UserProfile
import com.example.data.repo.CoopRepository
import com.example.data.repo.CoopWriteService
import com.example.domain.AccountingReportEngine
import com.example.domain.AutoJournalEngine
import com.example.domain.DepreciationAndShuEngine
import com.example.domain.DiagnosisItem
import com.example.domain.FinancialRatioMetric
import com.example.domain.FinancialStatements
import com.example.domain.TrialBalanceRow
import com.example.domain.UnitPerformanceMetric
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CoopWorkspaceData(
  val userProfile: UserProfile? = null,
  val cooperatives: List<Cooperative> = emptyList(),
  val activeCoop: Cooperative? = null,
  val memberships: List<StaffMembership> = emptyList(),
  val currentRole: CoopRole = CoopRole.SUPER_ADMIN,
  val assignedUnitIds: List<String> = emptyList(),
  val periods: List<AccountingPeriod> = emptyList(),
  val activePeriod: AccountingPeriod? = null,
  val selectedUnitId: String = "",
  val businessUnits: List<BusinessUnit> = emptyList(),
  val bankAccounts: List<BankAccount> = emptyList(),
  val accounts: List<Account> = emptyList(),
  val members: List<Member> = emptyList(),
  val savingsMutations: List<SavingsMutation> = emptyList(),
  val loans: List<MemberLoan> = emptyList(),
  val loanPayments: List<LoanPayment> = emptyList(),
  val budgets: List<BudgetItem> = emptyList(),
  val transactions: List<CoopTransaction> = emptyList(),
  val journals: List<JournalEntry> = emptyList(),
  val reconciliations: List<ReconciliationRecord> = emptyList(),
  val fixedAssets: List<FixedAsset> = emptyList(),
  val calkNotes: List<CalkNote> = emptyList(),
  val shuPeriods: List<ShuPeriod> = emptyList(),
  val memberShuShares: List<MemberShuShare> = emptyList(),
  val shuPayments: List<ShuPayment> = emptyList(),
  val ratChecklist: List<RatChecklistItem> = emptyList(),
  val calendarTasks: List<CalendarTask> = emptyList(),
  val importLogs: List<ImportLog> = emptyList(),
  val auditLogs: List<AuditLog> = emptyList(),
  val trialBalance: List<TrialBalanceRow> = emptyList(),
  val statements: FinancialStatements = AccountingReportEngine.computeStatements(emptyList(), emptyList()),
  val ratios: List<FinancialRatioMetric> = emptyList(),
  val unitPerformances: List<UnitPerformanceMetric> = emptyList(),
  val diagnoses: List<DiagnosisItem> = emptyList(),
)

private data class CoreBundle(
  val memberships: List<StaffMembership>,
  val periods: List<AccountingPeriod>,
  val units: List<BusinessUnit>,
  val banks: List<BankAccount>,
  val accounts: List<Account>,
)

private data class MemberLoanBundle(
  val members: List<Member>,
  val mutations: List<SavingsMutation>,
  val loans: List<MemberLoan>,
  val loanPayments: List<LoanPayment>,
  val budgets: List<BudgetItem>,
)

private data class AccountingBundle(
  val transactions: List<CoopTransaction>,
  val journals: List<JournalEntry>,
  val reconciliations: List<ReconciliationRecord>,
  val fixedAssets: List<FixedAsset>,
  val calkNotes: List<CalkNote>,
)

private data class GovernanceBundle(
  val shuPeriods: List<ShuPeriod>,
  val memberShu: List<MemberShuShare>,
  val shuPayments: List<ShuPayment>,
  val ratChecklist: List<RatChecklistItem>,
  val calendarTasks: List<CalendarTask>,
  val importLogs: List<ImportLog>,
  val auditLogs: List<AuditLog>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CoopViewModel(
  private val repo: CoopRepository,
  val currentUserId: String = CoopRepository.LOCAL_UID,
) : ViewModel() {

  val writes = CoopWriteService(repo)

  val darkTheme: StateFlow<Boolean> = repo.observeDarkTheme()
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val highContrast: StateFlow<Boolean> = repo.observeHighContrast()
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val appLanguage: StateFlow<com.example.ui.theme.AppLanguage> = repo.observeAppLanguage()
    .map { com.example.ui.theme.AppLanguage.fromCode(it) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.ui.theme.AppLanguage.EN)

  private val _selectedPeriodId = MutableStateFlow("")
  private val _selectedUnitId = MutableStateFlow("")
  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val messages = _messages.asSharedFlow()

  val currentUserEmail: String
    get() = repo.currentUserEmail()

  val currentUserDisplayName: String
    get() = repo.currentUserDisplayName()

  init {
    viewModelScope.launch {
      repo.ensureInitialWorkspace()
    }
  }

  fun toggleDarkTheme() {
    val next = !darkTheme.value
    viewModelScope.launch { repo.setDarkTheme(next) }
  }

  fun setDarkTheme(enabled: Boolean) {
    viewModelScope.launch { repo.setDarkTheme(enabled) }
  }

  fun toggleHighContrast() {
    val next = !highContrast.value
    viewModelScope.launch { repo.setHighContrast(next) }
  }

  fun setHighContrast(enabled: Boolean) {
    viewModelScope.launch { repo.setHighContrast(enabled) }
  }

  fun setAppLanguage(language: com.example.ui.theme.AppLanguage) {
    viewModelScope.launch { repo.setAppLanguage(language.code) }
  }

  fun toggleAppLanguage() {
    val next = if (appLanguage.value == com.example.ui.theme.AppLanguage.ID) {
      com.example.ui.theme.AppLanguage.EN
    } else {
      com.example.ui.theme.AppLanguage.ID
    }
    setAppLanguage(next)
  }

  fun selectPeriod(periodId: String) {
    _selectedPeriodId.value = periodId
  }

  fun selectUnitFilter(unitId: String) {
    _selectedUnitId.value = unitId
  }

  private fun isId(): Boolean = appLanguage.value == com.example.ui.theme.AppLanguage.ID

  fun switchActiveRole(role: CoopRole) {
    runWrite(
      if (isId()) "Peran aktif beralih ke ${role.label}."
      else "Active role switched to ${role.label}."
    ) {
      repo.setActiveRoleOverride(role)
    }
  }

  private fun notify(msg: String) {
    _messages.tryEmit(msg)
  }

  private fun observeCoopData(
    coop: Cooperative,
    profile: UserProfile?,
    allCoops: List<Cooperative>,
    roleOverride: CoopRole?,
  ): Flow<CoopWorkspaceData> {
    val cid = coop.id
    val coreFlow = combine(
      repo.observeMemberships(cid, currentUserId),
      repo.observePeriods(cid, currentUserId),
      repo.observeBusinessUnits(cid, currentUserId),
      repo.observeBankAccounts(cid, currentUserId),
      repo.observeAccounts(cid, currentUserId),
    ) { m, p, u, b, a -> CoreBundle(m, p, u, b, a) }

    val memberFlow = combine(
      repo.observeMembers(cid, currentUserId),
      repo.observeSavingsMutations(cid, currentUserId),
      repo.observeLoans(cid, currentUserId),
      repo.observeLoanPayments(cid, currentUserId),
      repo.observeBudgets(cid, currentUserId),
    ) { m, mut, l, lp, bg -> MemberLoanBundle(m, mut, l, lp, bg) }

    val accFlow = combine(
      repo.observeTransactions(cid, currentUserId),
      repo.observeJournals(cid, currentUserId),
      repo.observeReconciliations(cid, currentUserId),
      repo.observeFixedAssets(cid, currentUserId),
      repo.observeCalkNotes(cid, currentUserId),
    ) { tx, j, r, fa, calk -> AccountingBundle(tx, j, r, fa, calk) }

    val govFlow = combine(
      repo.observeShuPeriods(cid, currentUserId),
      repo.observeMemberShu(cid, currentUserId),
      repo.observeShuPayments(cid, currentUserId),
      repo.observeRatChecklist(cid, currentUserId),
      repo.observeCalendarTasks(cid, currentUserId),
      repo.observeImportLogs(cid, currentUserId),
      repo.observeAuditLogs(cid, currentUserId),
    ) { args ->
      @Suppress("UNCHECKED_CAST")
      GovernanceBundle(
        shuPeriods = args[0] as List<ShuPeriod>,
        memberShu = args[1] as List<MemberShuShare>,
        shuPayments = args[2] as List<ShuPayment>,
        ratChecklist = args[3] as List<RatChecklistItem>,
        calendarTasks = args[4] as List<CalendarTask>,
        importLogs = args[5] as List<ImportLog>,
        auditLogs = args[6] as List<AuditLog>,
      )
    }

    return combine(coreFlow, memberFlow, accFlow, govFlow, _selectedPeriodId, _selectedUnitId) { args ->
      val core = args[0] as CoreBundle
      val ml = args[1] as MemberLoanBundle
      val acc = args[2] as AccountingBundle
      val gov = args[3] as GovernanceBundle
      val selPeriodId = args[4] as String
      val selUnitId = args[5] as String

      val period = core.periods.firstOrNull { it.id == selPeriodId }
        ?: core.periods.firstOrNull { it.status == "OPEN" }
        ?: core.periods.firstOrNull()

      val myMembership = core.memberships.firstOrNull { it.uid == currentUserId }
      val myRole = roleOverride ?: when {
        myMembership != null && myMembership.status == "ACTIVE" -> myMembership.roleEnum
        else -> CoopRole.SUPER_ADMIN
      }
      val assignedUnits = myMembership?.assignedUnitIds.orEmpty()
      val unitFilter = selUnitId.ifBlank { null }
      val periodFilter = period?.id

      val tb = AccountingReportEngine.buildTrialBalance(core.accounts, acc.journals, periodFilter, unitFilter)
      val stmts = AccountingReportEngine.computeStatements(core.accounts, acc.journals, periodFilter, unitFilter)
      val ratios = DepreciationAndShuEngine.computeFinancialRatios(stmts, coop, period?.name ?: "All Periods")
      val unitPerfs = DepreciationAndShuEngine.computeUnitPerformances(core.units, core.accounts, acc.journals, periodFilter)
      val diagnoses = DepreciationAndShuEngine.diagnoseCooperativeHealth(stmts, ml.loans, unitPerfs, ml.budgets)

      val evaluatedRat = gov.ratChecklist.map { item ->
        if (item.autoCheckKey.startsWith("AUTO_")) {
          val ok = DepreciationAndShuEngine.evaluateAutomatedRatCheck(
            item.autoCheckKey, coop, core.units, ml.members, acc.journals, acc.reconciliations, acc.fixedAssets, stmts, gov.shuPeriods
          )
          item.copy(completed = ok)
        } else item
      }.sortedBy { it.code }

      CoopWorkspaceData(
        userProfile = profile,
        cooperatives = allCoops,
        activeCoop = coop,
        memberships = core.memberships,
        currentRole = myRole,
        assignedUnitIds = assignedUnits,
        periods = core.periods.sortedByDescending { it.year },
        activePeriod = period,
        selectedUnitId = selUnitId,
        businessUnits = core.units.sortedBy { it.code },
        bankAccounts = core.banks,
        accounts = core.accounts.sortedBy { it.code },
        members = ml.members.sortedBy { it.memberNo },
        savingsMutations = ml.mutations.sortedByDescending { it.mutationDate },
        loans = ml.loans.sortedByDescending { it.disbursementDate },
        loanPayments = ml.loanPayments.sortedByDescending { it.paymentDate },
        budgets = ml.budgets,
        transactions = acc.transactions.sortedByDescending { it.txDate },
        journals = acc.journals.sortedByDescending { it.entryDate },
        reconciliations = acc.reconciliations.sortedByDescending { it.reconDate },
        fixedAssets = acc.fixedAssets.sortedBy { it.assetCode },
        calkNotes = acc.calkNotes.sortedBy { it.sortOrder },
        shuPeriods = gov.shuPeriods.sortedByDescending { it.periodYear },
        memberShuShares = gov.memberShu,
        shuPayments = gov.shuPayments.sortedByDescending { it.paymentDate },
        ratChecklist = evaluatedRat,
        calendarTasks = gov.calendarTasks,
        importLogs = gov.importLogs.sortedByDescending { it.createdAt?.seconds ?: 0L },
        auditLogs = gov.auditLogs.sortedByDescending { it.createdAt?.seconds ?: 0L },
        trialBalance = tb,
        statements = stmts,
        ratios = ratios,
        unitPerformances = unitPerfs,
        diagnoses = diagnoses,
      )
    }
  }

  val workspaceState: StateFlow<UiState<CoopWorkspaceData>> = combine(
    repo.observeUserProfile(currentUserId),
    repo.observeCooperatives(currentUserId),
    repo.observeActiveRoleOverride(),
  ) { profile, coops, roleOverride -> Triple(profile, coops, roleOverride) }
    .flatMapLatest { (profile, coops, roleOverride) ->
      val activeCoop = coops.firstOrNull { it.id == profile?.activeCoopId } ?: coops.firstOrNull()
      if (activeCoop == null) {
        flowOf(CoopWorkspaceData(userProfile = profile, cooperatives = coops))
      } else {
        observeCoopData(activeCoop, profile, coops, roleOverride)
      }
    }
    .map<CoopWorkspaceData, UiState<CoopWorkspaceData>> { UiState.Success(it) }
    .catch { error ->
      if (error is CancellationException) throw error
      emit(UiState.Error(friendlyStorageError(error)))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = UiState.Loading,
    )

  fun runWrite(successMsg: String, block: suspend () -> Result<Any>) {
    if (_isBusy.value) {
      notify(if (isId()) "Proses sedang berlangsung, tunggu sebentar." else "Another operation is in progress. Please wait.")
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      try {
        val res = block()
        res.onSuccess { notify(successMsg) }
          .onFailure { notify(friendlyStorageError(it)) }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun nextJournalNo(prefix: String, journals: List<JournalEntry>): String {
    val count = journals.count { it.journalType == prefix } + 1
    return "$prefix-${currentYearInt()}-${count.toString().padStart(4, '0')}"
  }

  fun createCooperative(
    name: String,
    legalNo: String,
    address: String,
    phone: String,
    defaultPrincipal: Long,
    defaultMandatory: Long,
  ) {
    val trimmedName = name.trim()
    if (trimmedName.length < 2) {
      notify(if (isId()) "Nama koperasi minimal 2 karakter." else "Cooperative name must be at least 2 characters.")
      return
    }
    if (!isValidPhoneOrBlank(phone)) {
      notify(if (isId()) "Format nomor telepon tidak valid." else "Invalid phone number format.")
      return
    }
    if (defaultPrincipal < 0L || defaultMandatory < 0L) {
      notify(if (isId()) "Nominal default simpanan tidak boleh negatif." else "Default savings amounts cannot be negative.")
      return
    }
    if (_isBusy.value) return
    viewModelScope.launch {
      _isBusy.value = true
      try {
        repo.createCooperativeWithDefaults(trimmedName, legalNo.trim(), address.trim(), phone.trim(), defaultPrincipal, defaultMandatory)
          .onSuccess { notify(if (isId()) "Koperasi baru berhasil dibuat & siap digunakan." else "Cooperative workspace created & ready.") }
          .onFailure { notify(friendlyStorageError(it)) }
      } finally {
        _isBusy.value = false
      }
    }
  }

  fun switchCooperative(coopId: String) {
    runWrite(if (isId()) "Koperasi aktif berhasil diganti." else "Switched active cooperative.") {
      repo.setActiveCooperative(coopId)
    }
  }

  fun checkPeriodOpen(data: CoopWorkspaceData): Boolean {
    val p = data.activePeriod
    if (p == null) {
      notify(if (isId()) "Belum ada periode akuntansi yang aktif." else "No accounting period configured.")
      return false
    }
    if (p.status == "CLOSED") {
      notify(
        if (isId()) "Periode ${p.name} sudah DITUTUP. Buka kembali di Pengaturan oleh Admin untuk mencatat."
        else "Accounting period ${p.name} is CLOSED. Reopen in Setup with Admin privileges to post."
      )
      return false
    }
    return true
  }

  fun postBulkMandatorySavings(data: CoopWorkspaceData, billingMonth: String, membersToBill: List<Member>, amount: Long) {
    val coop = data.activeCoop ?: return
    if (!isValidIsoMonth(billingMonth)) {
      notify(if (isId()) "Format bulan tagihan harus yyyy-MM (misal 2026-12)." else "Billing month must be formatted yyyy-MM (e.g. 2026-12).")
      return
    }
    if (membersToBill.isEmpty() || amount <= 0L) {
      notify(if (isId()) "Tidak ada anggota aktif tertagih atau nominal tidak valid." else "No eligible unpaid active members or invalid amount.")
      return
    }
    if (!checkPeriodOpen(data)) return
    val cashAcc = AutoJournalEngine.findAccountByRole(data.accounts, "CASH")
    val mandAcc = AutoJournalEngine.findAccountByRole(data.accounts, "SAVINGS_MANDATORY")
    if (cashAcc == null || mandAcc == null) {
      notify(if (isId()) "Akun Kas atau Simpanan Wajib di COA belum tersedia." else "Missing Cash or Mandatory Savings account in COA.")
      return
    }
    runWrite(
      if (isId()) "Simpanan wajib massal tercatat untuk ${membersToBill.size} anggota."
      else "Recorded bulk mandatory savings for ${membersToBill.size} member(s)."
    ) {
      writes.recordBulkMandatorySavings(
        coopId = coop.id,
        staffUids = coop.staffUids,
        actorRole = data.currentRole.name,
        membersToBill = membersToBill,
        amountPerMember = amount,
        date = todayIso(),
        billingMonth = billingMonth.trim(),
        periodId = data.activePeriod!!.id,
        journalNo = nextJournalNo("JU", data.journals),
        cashAccount = cashAcc,
        mandatoryAccount = mandAcc,
      )
    }
  }

  fun runMonthlyDepreciation(data: CoopWorkspaceData, monthIso: String = currentMonthIso()) {
    val coop = data.activeCoop ?: return
    if (!isValidIsoMonth(monthIso)) {
      notify(if (isId()) "Format bulan penyusutan harus yyyy-MM." else "Depreciation month must be yyyy-MM.")
      return
    }
    if (!checkPeriodOpen(data)) return
    val depExp = AutoJournalEngine.findAccountByRole(data.accounts, "DEP_EXPENSE")
    val accumDep = AutoJournalEngine.findAccountByRole(data.accounts, "ACCUM_DEP")
    if (depExp == null || accumDep == null) {
      notify(if (isId()) "Akun Beban Penyusutan atau Akumulasi Penyusutan di COA belum tersedia." else "Missing Depreciation Expense or Accumulated Depreciation COA.")
      return
    }
    val eligible = data.fixedAssets.mapNotNull { asset ->
      if (asset.isLand || asset.status != "ACTIVE" || asset.lastDepMonth == monthIso) null
      else {
        val amt = DepreciationAndShuEngine.computeMonthlyDepreciation(asset)
        if (amt > 0L) asset to amt else null
      }
    }
    if (eligible.isEmpty()) {
      notify(
        if (isId()) "Tidak ada aset aktif yang perlu disusutkan untuk $monthIso."
        else "No eligible assets to depreciate for $monthIso (Land excluded & duplicates prevented)."
      )
      return
    }
    runWrite(
      if (isId()) "Penyusutan $monthIso dicatat untuk ${eligible.size} aset."
      else "Posted $monthIso depreciation for ${eligible.size} asset(s)."
    ) {
      writes.postMonthlyDepreciation(
        coopId = coop.id,
        staffUids = coop.staffUids,
        actorRole = data.currentRole.name,
        monthIso = monthIso,
        entryDate = todayIso(),
        periodId = data.activePeriod!!.id,
        journalNo = nextJournalNo("AJ", data.journals),
        assetAmounts = eligible,
        depExpenseAcc = depExp,
        accumDepAcc = accumDep,
      )
    }
  }

  fun approveShu(data: CoopWorkspaceData, allocations: List<ShuAllocationItem>, ratBasis: String) {
    val coop = data.activeCoop ?: return
    val period = data.activePeriod ?: return
    if (ratBasis.trim().length < 3) {
      notify(if (isId()) "Dasar keputusan RAT minimal 3 karakter." else "RAT decision reference must be at least 3 characters.")
      return
    }
    val (valid, bps) = DepreciationAndShuEngine.validateShuAllocations(allocations)
    if (!valid) {
      notify(
        if (isId()) "Total alokasi SHU harus tepat 100.00% (saat ini ${bps / 100.0}%)."
        else "SHU allocations must total exactly 100.00% (currently ${bps / 100.0}%)."
      )
      return
    }
    if (data.shuPeriods.any { it.periodId == period.id && it.status != "DRAFT" }) {
      notify(if (isId()) "SHU untuk ${period.name} sudah disahkan." else "SHU for ${period.name} is already approved.")
      return
    }
    val netShu = data.statements.netShu
    if (netShu <= 0L) {
      notify(
        if (isId()) "SHU Bersih harus positif (${formatIdr(netShu)}) sebelum pembagian."
        else "Net SHU must be positive (${formatIdr(netShu)}) before distribution."
      )
      return
    }
    val retAcc = AutoJournalEngine.findAccountByRole(data.accounts, "SHU_RETAINED")
    val resAcc = AutoJournalEngine.findAccountByRole(data.accounts, "EQUITY_RESERVE")
    val payAcc = AutoJournalEngine.findAccountByRole(data.accounts, "SHU_PAYABLE")
    if (retAcc == null || resAcc == null || payAcc == null) {
      notify(if (isId()) "Akun SHU Ditahan, Cadangan, atau Hutang SHU di COA belum lengkap." else "Missing SHU Retained, Reserve, or SHU Payable COA.")
      return
    }

    val computedAllocs = DepreciationAndShuEngine.computeAllocatedAmounts(netShu, allocations)
    val memberBizVol = data.transactions.filter { it.memberId.isNotBlank() && it.category == "REVENUE" }
      .groupBy { it.memberId }
      .mapValues { (_, list) -> list.sumOf { it.amount } }
    val shuPeriodId = "shu_${period.year}"
    val memberShares = DepreciationAndShuEngine.computeMemberShuShares(
      coop.id, coop.staffUids, shuPeriodId, computedAllocs, data.members, memberBizVol
    )
    val shuPeriod = ShuPeriod(
      id = shuPeriodId,
      coopId = coop.id,
      staffUids = coop.staffUids,
      periodId = period.id,
      periodYear = period.year,
      netShu = netShu,
      ratBasis = ratBasis.trim(),
      allocations = computedAllocs,
    )
    runWrite(if (isId()) "Pembagian SHU untuk ${period.name} disahkan." else "Approved SHU distribution for ${period.name}.") {
      writes.approveShuDistribution(
        shuPeriod = shuPeriod,
        memberShares = memberShares,
        entryDate = todayIso(),
        journalNo = nextJournalNo("JU", data.journals),
        retainedShuAcc = retAcc,
        reservesAcc = resAcc,
        shuPayableAcc = payAcc,
        actorRole = data.currentRole.name,
      )
    }
  }

  fun showMessage(msg: String) {
    notify(msg)
  }

  fun disposeFixedAsset(data: CoopWorkspaceData, asset: FixedAsset, proceeds: Long, postJournal: Boolean) {
    if (proceeds < 0L) {
      notify(if (isId()) "Hasil penjualan aset tidak boleh negatif." else "Disposal proceeds cannot be negative.")
      return
    }
    if (postJournal && !checkPeriodOpen(data)) return
    val periodId = data.activePeriod?.id.orEmpty()
    val cashAcc = if (postJournal) AutoJournalEngine.findAccountByRole(data.accounts, "CASH") else null
    val faAcc = if (postJournal) {
      data.accounts.firstOrNull { it.id == asset.assetAccountId }
        ?: AutoJournalEngine.findAccountByRole(data.accounts, if (asset.isLand) "FIXED_ASSET_LAND" else "FIXED_ASSET")
    } else null
    val accDepAcc = if (postJournal) AutoJournalEngine.findAccountByRole(data.accounts, "ACCUM_DEP") else null
    val gainAcc = if (postJournal) AutoJournalEngine.findAccountByRole(data.accounts, "OTHER_REV") else null
    val lossAcc = if (postJournal) AutoJournalEngine.findAccountByRole(data.accounts, "LOSS_EXPENSE") else null

    runWrite(
      if (postJournal) (if (isId()) "Aset ${asset.assetCode} dilepas & jurnal AJ diposting." else "Asset ${asset.assetCode} disposed & AJ journal posted.")
      else (if (isId()) "Aset ${asset.assetCode} ditandai dilepas." else "Asset ${asset.assetCode} marked disposed.")
    ) {
      writes.disposeFixedAssetWithJournal(
        asset = asset,
        disposalDate = todayIso(),
        proceeds = proceeds,
        periodId = periodId,
        journalNo = nextJournalNo("AJ", data.journals),
        cashAcc = cashAcc,
        fixedAssetAcc = faAcc,
        accumDepAcc = accDepAcc,
        gainAcc = gainAcc,
        lossAcc = lossAcc,
        actorRole = data.currentRole.name,
      )
    }
  }
}
