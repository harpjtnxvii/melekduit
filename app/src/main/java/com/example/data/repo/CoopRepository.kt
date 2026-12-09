package com.example.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.example.core.CoopTimestamp
import com.example.core.OperationType
import com.example.core.currentYearInt
import com.example.core.handleStorageError
import com.example.core.todayIso
import com.example.data.local.AppPrefEntity
import com.example.data.local.CoopDao
import com.example.data.local.CoopDatabase
import com.example.data.local.CoopRecordEntity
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
import com.example.data.model.ShuPayment
import com.example.data.model.ShuPeriod
import com.example.data.model.StaffMembership
import com.example.data.model.UserProfile
import com.example.domain.DefaultCoopTemplates
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class CoopRepository(
  val db: CoopDatabase,
) {
  constructor(context: Context) : this(CoopDatabase.getInstance(context))

  val dao: CoopDao = db.coopDao()
  val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val seedMutex = Mutex()

  companion object {
    const val ROOT_COOP_SCOPE = "ROOT"
    const val KEY_ACTIVE_COOP = "active_coop_id"
    const val KEY_ACTIVE_ROLE = "active_role"
    const val KEY_APP_LANG = "app_language"
    const val KEY_DARK_THEME = "dark_theme"
    const val KEY_HIGH_CONTRAST = "high_contrast"
    const val LOCAL_UID = "local_admin"
    const val LOCAL_EMAIL = "pengurus@koperasi.lokal"
    const val LOCAL_DISPLAY_NAME = "Pengurus Utama"
  }

  fun requireUserId(): String = LOCAL_UID

  fun currentUserEmail(): String = LOCAL_EMAIL

  fun currentUserDisplayName(): String = LOCAL_DISPLAY_NAME

  fun newId(prefix: String = "rec"): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(14)}"

  suspend fun <R> runTx(block: suspend () -> R): R = db.withTransaction { block() }

  inline fun <reified T> encodeJson(value: T): String =
    moshi.adapter(T::class.java).toJson(value)

  inline fun <reified T> decodeJson(json: String): T? =
    try {
      moshi.adapter(T::class.java).fromJson(json)
    } catch (_: Exception) {
      null
    }

  suspend inline fun <reified T> getDoc(coopId: String, collection: String, id: String): T? {
    val row = dao.getRecord(coopId, collection, id) ?: return null
    return decodeJson<T>(row.payloadJson)
  }

  suspend inline fun <reified T> putDoc(coopId: String, collection: String, id: String, value: T) {
    dao.upsertRecord(
      CoopRecordEntity(
        coopId = coopId,
        collection = collection,
        id = id,
        updatedAtMs = System.currentTimeMillis(),
        payloadJson = encodeJson(value),
      )
    )
  }

  suspend fun deleteDoc(coopId: String, collection: String, id: String) {
    dao.deleteRecord(coopId, collection, id)
  }

  private inline fun <reified T> observeCollection(
    coopId: String,
    collection: String,
  ): Flow<List<T>> =
    dao.observeRecords(coopId, collection).map { rows ->
      rows.mapNotNull { decodeJson<T>(it.payloadJson) }
    }

  fun observeUserProfile(uid: String = LOCAL_UID): Flow<UserProfile?> =
    dao.observePref(KEY_ACTIVE_COOP).map { activeCoop ->
      UserProfile(
        id = uid,
        uid = uid,
        email = LOCAL_EMAIL,
        displayName = LOCAL_DISPLAY_NAME,
        activeCoopId = activeCoop,
        createdAt = CoopTimestamp.now(),
        updatedAt = CoopTimestamp.now(),
      )
    }

  fun observeActiveRoleOverride(): Flow<CoopRole?> =
    dao.observePref(KEY_ACTIVE_ROLE).map { raw ->
      raw?.takeIf { it.isNotBlank() }?.let { CoopRole.fromString(it) }
    }

  fun observeAppLanguage(): Flow<String> =
    dao.observePref(KEY_APP_LANG).map { raw ->
      if (raw == "id") "id" else "en"
    }

  fun observeDarkTheme(): Flow<Boolean> =
    dao.observePref(KEY_DARK_THEME).map { it == "true" }

  fun observeHighContrast(): Flow<Boolean> =
    dao.observePref(KEY_HIGH_CONTRAST).map { it == "true" }

  suspend fun setAppLanguage(langCode: String): Result<Unit> = try {
    val normalized = if (langCode.equals("id", ignoreCase = true)) "id" else "en"
    dao.setPref(AppPrefEntity(KEY_APP_LANG, normalized))
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "app_prefs/$KEY_APP_LANG")
    Result.failure(e)
  }

  suspend fun setDarkTheme(enabled: Boolean): Result<Unit> = try {
    dao.setPref(AppPrefEntity(KEY_DARK_THEME, enabled.toString()))
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "app_prefs/$KEY_DARK_THEME")
    Result.failure(e)
  }

  suspend fun setHighContrast(enabled: Boolean): Result<Unit> = try {
    dao.setPref(AppPrefEntity(KEY_HIGH_CONTRAST, enabled.toString()))
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "app_prefs/$KEY_HIGH_CONTRAST")
    Result.failure(e)
  }

  suspend fun setActiveRoleOverride(role: CoopRole): Result<Unit> = try {
    dao.setPref(AppPrefEntity(KEY_ACTIVE_ROLE, role.name))
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "app_prefs/$KEY_ACTIVE_ROLE")
    Result.failure(e)
  }

  fun observeCooperatives(uid: String = LOCAL_UID): Flow<List<Cooperative>> =
    observeCollection(ROOT_COOP_SCOPE, "cooperatives")

  fun observeMemberships(coopId: String, uid: String = LOCAL_UID): Flow<List<StaffMembership>> =
    observeCollection(coopId, "memberships")

  fun observePeriods(coopId: String, uid: String = LOCAL_UID): Flow<List<AccountingPeriod>> =
    observeCollection(coopId, "periods")

  fun observeBusinessUnits(coopId: String, uid: String = LOCAL_UID): Flow<List<BusinessUnit>> =
    observeCollection(coopId, "business_units")

  fun observeBankAccounts(coopId: String, uid: String = LOCAL_UID): Flow<List<BankAccount>> =
    observeCollection(coopId, "bank_accounts")

  fun observeAccounts(coopId: String, uid: String = LOCAL_UID): Flow<List<Account>> =
    observeCollection(coopId, "accounts")

  fun observeMembers(coopId: String, uid: String = LOCAL_UID): Flow<List<Member>> =
    observeCollection(coopId, "members")

  fun observeSavingsMutations(coopId: String, uid: String = LOCAL_UID): Flow<List<SavingsMutation>> =
    observeCollection(coopId, "savings_mutations")

  fun observeLoans(coopId: String, uid: String = LOCAL_UID): Flow<List<MemberLoan>> =
    observeCollection(coopId, "loans")

  fun observeLoanPayments(coopId: String, uid: String = LOCAL_UID): Flow<List<LoanPayment>> =
    observeCollection(coopId, "loan_payments")

  fun observeBudgets(coopId: String, uid: String = LOCAL_UID): Flow<List<BudgetItem>> =
    observeCollection(coopId, "budgets")

  fun observeTransactions(coopId: String, uid: String = LOCAL_UID): Flow<List<CoopTransaction>> =
    observeCollection(coopId, "transactions")

  fun observeJournals(coopId: String, uid: String = LOCAL_UID): Flow<List<JournalEntry>> =
    observeCollection(coopId, "journals")

  fun observeReconciliations(coopId: String, uid: String = LOCAL_UID): Flow<List<ReconciliationRecord>> =
    observeCollection(coopId, "reconciliations")

  fun observeFixedAssets(coopId: String, uid: String = LOCAL_UID): Flow<List<FixedAsset>> =
    observeCollection(coopId, "fixed_assets")

  fun observeCalkNotes(coopId: String, uid: String = LOCAL_UID): Flow<List<CalkNote>> =
    observeCollection(coopId, "calk_notes")

  fun observeShuPeriods(coopId: String, uid: String = LOCAL_UID): Flow<List<ShuPeriod>> =
    observeCollection(coopId, "shu_periods")

  fun observeMemberShu(coopId: String, uid: String = LOCAL_UID): Flow<List<MemberShuShare>> =
    observeCollection(coopId, "member_shu")

  fun observeShuPayments(coopId: String, uid: String = LOCAL_UID): Flow<List<ShuPayment>> =
    observeCollection(coopId, "shu_payments")

  fun observeRatChecklist(coopId: String, uid: String = LOCAL_UID): Flow<List<RatChecklistItem>> =
    observeCollection(coopId, "rat_checklists")

  fun observeCalendarTasks(coopId: String, uid: String = LOCAL_UID): Flow<List<CalendarTask>> =
    observeCollection(coopId, "calendar_tasks")

  fun observeImportLogs(coopId: String, uid: String = LOCAL_UID): Flow<List<ImportLog>> =
    observeCollection(coopId, "import_logs")

  fun observeAuditLogs(coopId: String, uid: String = LOCAL_UID): Flow<List<AuditLog>> =
    observeCollection(coopId, "audit_logs")

  suspend fun ensureInitialWorkspace(): Result<Unit> = seedMutex.withLock {
    try {
      val existing = dao.listRecords(ROOT_COOP_SCOPE, "cooperatives")
      if (existing.isEmpty()) {
        createCooperativeWithDefaults(
          name = "Koperasi Sejahtera Bersama",
          legalNo = "AHU-0001.KOP.2026",
          address = "Jl. Koperasi Raya No. 1, Indonesia",
          phone = "0812-0000-2026",
          defaultPrincipal = 100_000L,
          defaultMandatory = 50_000L,
          preferredId = "coop_default",
        ).getOrThrow()
      } else {
        val activePref = dao.getPref(KEY_ACTIVE_COOP)
        if (activePref.isNullOrBlank()) {
          dao.setPref(AppPrefEntity(KEY_ACTIVE_COOP, existing.first().id))
        }
      }
      if (dao.getPref(KEY_ACTIVE_ROLE).isNullOrBlank()) {
        dao.setPref(AppPrefEntity(KEY_ACTIVE_ROLE, CoopRole.SUPER_ADMIN.name))
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleStorageError(e, OperationType.WRITE, "cooperatives/init")
      Result.failure(e)
    }
  }

  suspend fun setActiveCooperative(coopId: String): Result<Unit> = try {
    dao.setPref(AppPrefEntity(KEY_ACTIVE_COOP, coopId))
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.UPDATE, "app_prefs/$KEY_ACTIVE_COOP")
    Result.failure(e)
  }

  suspend fun createCooperativeWithDefaults(
    name: String,
    legalNo: String,
    address: String,
    phone: String,
    defaultPrincipal: Long,
    defaultMandatory: Long,
    preferredId: String = "",
  ): Result<String> = try {
    val uid = LOCAL_UID
    val email = LOCAL_EMAIL
    val displayName = LOCAL_DISPLAY_NAME
    val safeCoopName = name.trim().take(160)
    val coopId = preferredId.ifBlank { newId("coop") }
    val staffUids = listOf(uid)
    val startDate = todayIso()
    val year = currentYearInt()
    val now = CoopTimestamp.now()

    val coop = Cooperative(
      id = coopId,
      ownerUid = uid,
      staffUids = staffUids,
      name = safeCoopName,
      legalNo = legalNo.trim().take(100),
      address = address.trim().take(300),
      phone = phone.trim().take(40),
      email = email.take(160),
      chairmanName = displayName,
      treasurerName = displayName,
      startDate = startDate,
      defaultPrincipalSavings = defaultPrincipal.coerceAtLeast(0L),
      defaultMandatorySavings = defaultMandatory.coerceAtLeast(0L),
      monthlyDueDay = 10,
      createdAt = now,
      updatedAt = now,
    )

    val ownerMembership = StaffMembership(
      id = uid,
      uid = uid,
      coopId = coopId,
      staffUids = staffUids,
      email = email,
      displayName = displayName,
      role = CoopRole.SUPER_ADMIN.name,
      status = "ACTIVE",
      createdAt = now,
      updatedAt = now,
    )

    db.withTransaction {
      putDoc(ROOT_COOP_SCOPE, "cooperatives", coopId, coop)
      putDoc(coopId, "memberships", uid, ownerMembership)
      DefaultCoopTemplates.defaultBusinessUnits(coopId, staffUids, startDate).forEach { (id, unit) ->
        putDoc(coopId, "business_units", id, unit.copy(id = id, createdAt = now, updatedAt = now))
      }
      DefaultCoopTemplates.defaultAccounts(coopId, staffUids).forEach { (id, acc) ->
        putDoc(coopId, "accounts", id, acc.copy(id = id, createdAt = now, updatedAt = now))
      }
      DefaultCoopTemplates.defaultBankAccounts(coopId, staffUids).forEach { (id, bank) ->
        putDoc(coopId, "bank_accounts", id, bank.copy(id = id, createdAt = now, updatedAt = now))
      }
      val (pId, period) = DefaultCoopTemplates.defaultPeriod(coopId, staffUids, year)
      putDoc(coopId, "periods", pId, period.copy(id = pId, createdAt = now, updatedAt = now))
      DefaultCoopTemplates.defaultCalkNotes(coopId, staffUids, uid, safeCoopName).forEach { (id, note) ->
        putDoc(coopId, "calk_notes", id, note.copy(id = id, createdAt = now, updatedAt = now))
      }
      DefaultCoopTemplates.defaultRatChecklist(coopId, staffUids, year).forEach { (id, item) ->
        putDoc(coopId, "rat_checklists", id, item.copy(id = id, createdAt = now, updatedAt = now))
      }
      DefaultCoopTemplates.defaultCalendarTasks(coopId, staffUids, year).forEach { (id, task) ->
        putDoc(coopId, "calendar_tasks", id, task.copy(id = id, createdAt = now, updatedAt = now))
      }
      dao.setPref(AppPrefEntity(KEY_ACTIVE_COOP, coopId))
      dao.setPref(AppPrefEntity(KEY_ACTIVE_ROLE, CoopRole.SUPER_ADMIN.name))
    }
    Result.success(coopId)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleStorageError(e, OperationType.CREATE, "cooperatives")
    Result.failure(e)
  }

  suspend fun saveAuditLog(
    coopId: String,
    staffUids: List<String>,
    actorRole: String,
    module: String,
    action: String,
    targetType: String,
    targetId: String,
    summary: String,
    beforeSummary: String = "",
    afterSummary: String = "",
  ) {
    val logId = newId("aud")
    val now = CoopTimestamp.now()
    val log = AuditLog(
      id = logId,
      coopId = coopId,
      staffUids = staffUids,
      actorUid = LOCAL_UID,
      actorEmail = LOCAL_EMAIL,
      actorRole = actorRole,
      module = module,
      action = action,
      targetType = targetType,
      targetId = targetId,
      summary = summary,
      beforeSummary = beforeSummary,
      afterSummary = afterSummary,
      createdAt = now,
    )
    putDoc(coopId, "audit_logs", logId, log)
  }
}
