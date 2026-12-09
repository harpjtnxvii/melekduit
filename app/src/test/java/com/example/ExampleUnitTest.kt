package com.example

import com.example.core.addMonthsIso
import com.example.core.compareIsoDates
import com.example.core.isValidEmailOrBlank
import com.example.core.isValidIsoDate
import com.example.core.isValidIsoMonth
import com.example.core.isValidPhoneOrBlank
import com.example.core.parseDoubleStrictOrNull
import com.example.core.parseNonNegativeLongOrNull
import com.example.data.model.Account
import com.example.data.model.CoopRole
import com.example.data.model.Cooperative
import com.example.data.model.LoanPayment
import com.example.data.model.Member
import com.example.data.model.MemberLoan
import com.example.data.model.SavingsMutation
import com.example.data.model.ShuAllocationItem
import com.example.domain.AutoJournalEngine
import com.example.domain.DefaultCoopTemplates
import com.example.domain.DepreciationAndShuEngine
import com.example.domain.LoanAndReceiptEngine
import com.example.domain.LoanCalculationMethod
import com.example.domain.MigrationAndExportEngine
import com.example.domain.TxSubType
import com.example.ui.theme.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  private fun defaultAccounts(): List<Account> =
    DefaultCoopTemplates.defaultAccounts("coop_1", listOf("local_admin")).map { it.second }

  @Test
  fun savings_principal_and_mandatory_withdrawals_debit_correct_equity_accounts() {
    val accounts = defaultAccounts()

    val prinWd = AutoJournalEngine.buildForSubType(
      subType = TxSubType.SAVINGS_PRINCIPAL_WD,
      amount = 100_000L,
      unitId = "bu_02",
      memo = "Withdrawal Principal",
      accounts = accounts,
      currentCashBalance = 500_000L,
      currentInventoryBalance = 0L,
    )
    assertTrue(prinWd.isValid)
    assertEquals("SAVINGS_PRINCIPAL", accounts.first { it.id == prinWd.lines[0].accountId }.role)
    assertEquals("CASH", accounts.first { it.id == prinWd.lines[1].accountId }.role)

    val mandWd = AutoJournalEngine.buildForSubType(
      subType = TxSubType.SAVINGS_MANDATORY_WD,
      amount = 50_000L,
      unitId = "bu_02",
      memo = "Withdrawal Mandatory",
      accounts = accounts,
      currentCashBalance = 500_000L,
      currentInventoryBalance = 0L,
    )
    assertTrue(mandWd.isValid)
    assertEquals("SAVINGS_MANDATORY", accounts.first { it.id == mandWd.lines[0].accountId }.role)
    assertEquals("CASH", accounts.first { it.id == mandWd.lines[1].accountId }.role)
  }

  @Test
  fun parse_csv_members_template_supports_quoted_fields_and_template_headers() {
    val csv = """
      memberNo,fullName,phone,address,principalBalance,mandatoryBalance,voluntaryBalance
      ANG-101,Budi Santoso,08123456789,"Jl. Merdeka, No 5",100000,50000,200000
      ANG-102,Siti Aminah,08129876543,Jl. Melati No 2,150000,50000,300000
    """.trimIndent()

    val existing = listOf(Member(id = "m1", memberNo = "ANG-102", fullName = "Siti Aminah"))
    val preview = MigrationAndExportEngine.parseCsvImportPreview(
      fileName = "sample_members_import.csv",
      csvText = csv,
      coopId = "coop_1",
      staffUids = listOf("local_admin"),
      existingMembers = existing,
      existingAccounts = emptyList(),
    )

    assertTrue(preview.valid)
    assertEquals(1, preview.parsedMembers.size)
    assertEquals("Jl. Merdeka, No 5", preview.parsedMembers[0].address)
    assertEquals(100_000L, preview.parsedMembers[0].principalBalance)
    assertEquals(50_000L, preview.parsedMembers[0].mandatoryBalance)
    assertEquals(200_000L, preview.parsedMembers[0].voluntaryBalance)
    assertEquals(1, preview.warnings.size)
  }

  @Test
  fun parse_csv_members_rejects_malformed_savings_amounts_and_invalid_phone() {
    val csv = """
      memberNo,fullName,phone,address,principalBalance,mandatoryBalance,voluntaryBalance
      ANG-201,Andi Wijaya,123,Jl. Mawar,abc,50000,0
    """.trimIndent()

    val preview = MigrationAndExportEngine.parseCsvImportPreview(
      fileName = "bad_members.csv",
      csvText = csv,
      coopId = "coop_1",
      staffUids = listOf("local_admin"),
      existingMembers = emptyList(),
      existingAccounts = emptyList(),
    )

    assertFalse(preview.valid)
    assertTrue(preview.errors.isNotEmpty())
  }

  @Test
  fun strict_validation_helpers_validate_dates_months_contacts_and_numbers() {
    assertFalse(isValidIsoDate("2026-02-29"))
    assertFalse(isValidIsoDate("2026-13-01"))
    assertTrue(isValidIsoDate("2024-02-29"))
    assertTrue(isValidIsoDate("2026-12-09"))

    assertTrue(isValidIsoMonth("2026-01"))
    assertTrue(isValidIsoMonth("2026-12"))
    assertFalse(isValidIsoMonth("2026-00"))
    assertFalse(isValidIsoMonth("2026-13"))

    assertTrue(compareIsoDates("2026-01-01", "2026-12-31") < 0)
    assertEquals("2027-01-15", addMonthsIso("2026-01-15", 12))

    assertTrue(isValidEmailOrBlank(""))
    assertTrue(isValidEmailOrBlank("pengurus@koperasi.id"))
    assertFalse(isValidEmailOrBlank("invalid-email"))

    assertTrue(isValidPhoneOrBlank(""))
    assertTrue(isValidPhoneOrBlank("+62 812-3456-7890"))
    assertFalse(isValidPhoneOrBlank("123"))

    assertEquals(150_000L, parseNonNegativeLongOrNull("150.000"))
    assertNull(parseNonNegativeLongOrNull("abc"))
    assertNull(parseNonNegativeLongOrNull("-500"))
    assertEquals(1.5, parseDoubleStrictOrNull("1,5")!!, 0.0001)
    assertNull(parseDoubleStrictOrNull("abc"))
  }

  @Test
  fun parse_csv_coa_template_skips_duplicate_codes_and_parses_subcategory() {
    val existing = defaultAccounts()
    val csv = """
      code,name,category,subcategory
      1101,Duplicate Cash,ASSET,Cash & Bank
      1199,Bank BRI Syariah,ASSET,"Current Assets, Bank"
    """.trimIndent()

    val preview = MigrationAndExportEngine.parseCsvImportPreview(
      fileName = "sample_coa_import.csv",
      csvText = csv,
      coopId = "coop_1",
      staffUids = listOf("local_admin"),
      existingMembers = emptyList(),
      existingAccounts = existing,
    )

    assertTrue(preview.valid)
    assertEquals(1, preview.parsedAccounts.size)
    assertEquals("1199", preview.parsedAccounts[0].code)
    assertEquals("Current Assets, Bank", preview.parsedAccounts[0].subcategory)
    assertEquals(1, preview.warnings.size)
  }

  @Test
  fun shu_validation_requires_exactly_10000_bps_and_allocates_exact_total() {
    val defaults = DefaultCoopTemplates.defaultShuAllocations()
    val (valid, bps) = DepreciationAndShuEngine.validateShuAllocations(defaults)
    assertTrue(valid)
    assertEquals(10_000, bps)

    val allocated = DepreciationAndShuEngine.computeAllocatedAmounts(12_345_678L, defaults)
    assertEquals(12_345_678L, allocated.sumOf { it.allocatedAmount })

    val invalidList = listOf(ShuAllocationItem("RES", "Reserve", percentBps = 5000))
    val (invalidOk, invalidBps) = DepreciationAndShuEngine.validateShuAllocations(invalidList)
    assertFalse(invalidOk)
    assertEquals(5000, invalidBps)
  }

  @Test
  fun default_templates_and_roles_provide_instant_offline_workspace_structure() {
    val units = DefaultCoopTemplates.defaultBusinessUnits("coop_default", listOf("local_admin"), "2026-01-01")
    val accounts = DefaultCoopTemplates.defaultAccounts("coop_default", listOf("local_admin"))
    assertEquals(8, units.size)
    assertTrue(accounts.size >= 30)
    assertTrue(CoopRole.SUPER_ADMIN.canManageProfileAndUsers())
    assertFalse(CoopRole.SUPERVISOR.canRecordTransactions())
  }

  @Test
  fun loan_simulator_computes_exact_principal_repayment_for_flat_and_effective() {
    val principal = 10_000_000L
    val flat = LoanAndReceiptEngine.simulateLoan(
      principal = principal,
      monthlyRatePct = 1.5,
      termMonths = 12,
      method = LoanCalculationMethod.FLAT,
    )
    assertEquals(12, flat.schedule.size)
    assertEquals(principal, flat.schedule.sumOf { it.principalPart })
    assertEquals(0L, flat.schedule.last().remainingPrincipal)
    assertEquals(1_800_000L, flat.totalInterest)
    assertEquals(principal + flat.totalInterest, flat.totalRepayment)

    val eff = LoanAndReceiptEngine.simulateLoan(
      principal = principal,
      monthlyRatePct = 1.5,
      termMonths = 12,
      method = LoanCalculationMethod.EFFECTIVE,
    )
    assertEquals(12, eff.schedule.size)
    assertEquals(principal, eff.schedule.sumOf { it.principalPart })
    assertEquals(0L, eff.schedule.last().remainingPrincipal)
    assertTrue(eff.totalInterest in 1L until flat.totalInterest)
    assertEquals(principal + eff.totalInterest, eff.totalRepayment)
  }

  @Test
  fun bilingual_receipt_and_card_summary_formatters_include_expected_details() {
    val coop = Cooperative(id = "c1", name = "Koperasi Sejahtera")
    val member = Member(
      id = "m1",
      memberNo = "ANG-001",
      fullName = "Budi Santoso",
      principalBalance = 100_000L,
      mandatoryBalance = 50_000L,
      voluntaryBalance = 200_000L,
      outstandingLoan = 1_500_000L,
    )
    val idSummary = LoanAndReceiptEngine.formatMemberCardSummary(coop, member, AppLanguage.ID)
    val enSummary = LoanAndReceiptEngine.formatMemberCardSummary(coop, member, AppLanguage.EN)
    assertTrue(idSummary.contains("RINGKASAN KARTU ANGGOTA"))
    assertTrue(idSummary.contains("ANG-001"))
    assertTrue(enSummary.contains("DIGITAL MEMBER CARD SUMMARY"))

    val mut = SavingsMutation(
      id = "s1",
      memberId = "m1",
      memberName = "Budi Santoso",
      savingsType = "MANDATORY",
      direction = "DEPOSIT",
      amount = 50_000L,
      mutationDate = "2026-12-01",
      notes = "Wajib Des",
    )
    val receiptId = LoanAndReceiptEngine.formatSavingsReceipt(coop, mut, AppLanguage.ID)
    assertTrue(receiptId.contains("KWITANSI SIMPANAN KOPERASI"))
    assertTrue(receiptId.contains("Budi Santoso"))

    val loan = MemberLoan(id = "l1", loanNo = "PINJ-001", memberName = "Budi Santoso", principalAmount = 1_000_000L, principalPaid = 100_000L)
    val pay = LoanPayment(id = "p1", loanId = "l1", paymentDate = "2026-12-01", principalPaid = 100_000L, interestPaid = 15_000L)
    val loanReceiptEn = LoanAndReceiptEngine.formatLoanInstallmentReceipt(coop, loan, pay, AppLanguage.EN)
    assertTrue(loanReceiptEn.contains("LOAN INSTALLMENT RECEIPT"))
    assertTrue(loanReceiptEn.contains("PINJ-001"))
  }
}
