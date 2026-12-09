package com.example.domain

import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.data.model.Cooperative
import com.example.data.model.LoanPayment
import com.example.data.model.Member
import com.example.data.model.MemberLoan
import com.example.data.model.MemberShuShare
import com.example.data.model.SavingsMutation
import com.example.ui.theme.AppLanguage
import kotlin.math.pow
import kotlin.math.roundToLong

enum class LoanCalculationMethod {
  FLAT,
  EFFECTIVE,
}

data class LoanInstallmentRow(
  val month: Int,
  val principalPart: Long,
  val interestPart: Long,
  val totalInstallment: Long,
  val remainingPrincipal: Long,
)

data class LoanSimulationSummary(
  val principal: Long,
  val monthlyRatePct: Double,
  val termMonths: Int,
  val method: LoanCalculationMethod,
  val firstMonthInstallment: Long,
  val lastMonthInstallment: Long,
  val totalInterest: Long,
  val totalRepayment: Long,
  val schedule: List<LoanInstallmentRow>,
)

object LoanAndReceiptEngine {

  fun simulateLoan(
    principal: Long,
    monthlyRatePct: Double,
    termMonths: Int,
    method: LoanCalculationMethod,
  ): LoanSimulationSummary {
    val safePrincipal = principal.coerceAtLeast(0L)
    val safeTerm = termMonths.coerceIn(1, 360)
    val r = (monthlyRatePct / 100.0).coerceAtLeast(0.0)
    if (safePrincipal == 0L) {
      return LoanSimulationSummary(0L, monthlyRatePct, safeTerm, method, 0L, 0L, 0L, 0L, emptyList())
    }

    val schedule = mutableListOf<LoanInstallmentRow>()
    var remaining = safePrincipal
    var totalInterest = 0L

    when (method) {
      LoanCalculationMethod.FLAT -> {
        val basePrincipal = safePrincipal / safeTerm
        val monthlyInterest = (safePrincipal * r).roundToLong()
        for (m in 1..safeTerm) {
          val pPart = if (m == safeTerm) remaining else basePrincipal
          remaining = (remaining - pPart).coerceAtLeast(0L)
          totalInterest += monthlyInterest
          schedule += LoanInstallmentRow(
            month = m,
            principalPart = pPart,
            interestPart = monthlyInterest,
            totalInstallment = pPart + monthlyInterest,
            remainingPrincipal = remaining,
          )
        }
      }
      LoanCalculationMethod.EFFECTIVE -> {
        if (r == 0.0) {
          val basePrincipal = safePrincipal / safeTerm
          for (m in 1..safeTerm) {
            val pPart = if (m == safeTerm) remaining else basePrincipal
            remaining = (remaining - pPart).coerceAtLeast(0L)
            schedule += LoanInstallmentRow(m, pPart, 0L, pPart, remaining)
          }
        } else {
          // Standard annuity (bunga efektif / anuitas bulanan)
          val factor = (1.0 + r).pow(safeTerm.toDouble())
          val annuity = ((safePrincipal * r * factor) / (factor - 1.0)).roundToLong()
          for (m in 1..safeTerm) {
            val interestPart = (remaining * r).roundToLong()
            val pPart = if (m == safeTerm) remaining else (annuity - interestPart).coerceIn(0L, remaining)
            remaining = (remaining - pPart).coerceAtLeast(0L)
            totalInterest += interestPart
            schedule += LoanInstallmentRow(
              month = m,
              principalPart = pPart,
              interestPart = interestPart,
              totalInstallment = pPart + interestPart,
              remainingPrincipal = remaining,
            )
          }
        }
      }
    }

    return LoanSimulationSummary(
      principal = safePrincipal,
      monthlyRatePct = monthlyRatePct,
      termMonths = safeTerm,
      method = method,
      firstMonthInstallment = schedule.firstOrNull()?.totalInstallment ?: 0L,
      lastMonthInstallment = schedule.lastOrNull()?.totalInstallment ?: 0L,
      totalInterest = totalInterest,
      totalRepayment = safePrincipal + totalInterest,
      schedule = schedule,
    )
  }

  fun formatMemberCardSummary(coop: Cooperative, member: Member, language: AppLanguage): String {
    return if (language == AppLanguage.ID) {
      buildString {
        appendLine("RINGKASAN KARTU ANGGOTA")
        appendLine(coop.name)
        appendLine("-----------------------------")
        appendLine("No. Anggota : ${member.memberNo}")
        appendLine("Nama        : ${member.fullName}")
        appendLine("Status      : ${member.status}")
        appendLine("Simp. Pokok : ${formatIdr(member.principalBalance)}")
        appendLine("Simp. Wajib : ${formatIdr(member.mandatoryBalance)}")
        appendLine("Simp. Sukarela: ${formatIdr(member.voluntaryBalance)}")
        appendLine("Total Simpanan: ${formatIdr(member.totalSavings)}")
        appendLine("Sisa Pinjaman : ${formatIdr(member.outstandingLoan)}")
      }
    } else {
      buildString {
        appendLine("DIGITAL MEMBER CARD SUMMARY")
        appendLine(coop.name)
        appendLine("-----------------------------")
        appendLine("Member No   : ${member.memberNo}")
        appendLine("Name        : ${member.fullName}")
        appendLine("Status      : ${member.status}")
        appendLine("Principal   : ${formatIdr(member.principalBalance)}")
        appendLine("Mandatory   : ${formatIdr(member.mandatoryBalance)}")
        appendLine("Voluntary   : ${formatIdr(member.voluntaryBalance)}")
        appendLine("Total Savings: ${formatIdr(member.totalSavings)}")
        appendLine("Loan Balance : ${formatIdr(member.outstandingLoan)}")
      }
    }
  }

  fun formatSavingsReceipt(coop: Cooperative, mut: SavingsMutation, language: AppLanguage): String {
    return if (language == AppLanguage.ID) {
      buildString {
        appendLine("KWITANSI SIMPANAN KOPERASI")
        appendLine(coop.name)
        appendLine("-----------------------------")
        appendLine("Tanggal : ${formatDateId(mut.mutationDate)}")
        appendLine("Anggota : ${mut.memberName}")
        appendLine("Jenis   : ${mut.savingsType} (${mut.direction})")
        appendLine("Nominal : ${formatIdr(mut.amount)}")
        if (mut.notes.isNotBlank()) appendLine("Catatan : ${mut.notes}")
        appendLine("Dicatat secara lokal (SAK EP)")
      }
    } else {
      buildString {
        appendLine("COOPERATIVE SAVINGS RECEIPT")
        appendLine(coop.name)
        appendLine("-----------------------------")
        appendLine("Date    : ${formatDateId(mut.mutationDate)}")
        appendLine("Member  : ${mut.memberName}")
        appendLine("Type    : ${mut.savingsType} (${mut.direction})")
        appendLine("Amount  : ${formatIdr(mut.amount)}")
        if (mut.notes.isNotBlank()) appendLine("Notes   : ${mut.notes}")
        appendLine("Recorded locally (SAK EP)")
      }
    }
  }

  fun formatLoanInstallmentReceipt(
    coop: Cooperative,
    loan: MemberLoan,
    payment: LoanPayment,
    language: AppLanguage,
  ): String {
    val total = payment.principalPaid + payment.interestPaid + payment.penaltyPaid
    return if (language == AppLanguage.ID) {
      buildString {
        appendLine("KWITANSI ANGSURAN PINJAMAN")
        appendLine(coop.name)
        appendLine("-----------------------------")
        appendLine("No. Pinjaman : ${loan.loanNo}")
        appendLine("Anggota      : ${loan.memberName}")
        appendLine("Tanggal      : ${formatDateId(payment.paymentDate)}")
        appendLine("Pokok        : ${formatIdr(payment.principalPaid)}")
        appendLine("Jasa/Bunga   : ${formatIdr(payment.interestPaid)}")
        if (payment.penaltyPaid > 0L) appendLine("Denda        : ${formatIdr(payment.penaltyPaid)}")
        appendLine("Total Bayar  : ${formatIdr(total)}")
        appendLine("Sisa Pokok   : ${formatIdr(loan.remainingPrincipal)}")
      }
    } else {
      buildString {
        appendLine("LOAN INSTALLMENT RECEIPT")
        appendLine(coop.name)
        appendLine("-----------------------------")
        appendLine("Loan No      : ${loan.loanNo}")
        appendLine("Member       : ${loan.memberName}")
        appendLine("Date         : ${formatDateId(payment.paymentDate)}")
        appendLine("Principal    : ${formatIdr(payment.principalPaid)}")
        appendLine("Interest     : ${formatIdr(payment.interestPaid)}")
        if (payment.penaltyPaid > 0L) appendLine("Penalty      : ${formatIdr(payment.penaltyPaid)}")
        appendLine("Total Paid   : ${formatIdr(total)}")
        appendLine("Remaining    : ${formatIdr(loan.remainingPrincipal)}")
      }
    }
  }

  fun formatLoanSchedule(
    coop: Cooperative,
    loanNo: String,
    memberName: String,
    summary: LoanSimulationSummary,
    language: AppLanguage,
  ): String {
    return if (language == AppLanguage.ID) {
      buildString {
        appendLine("JADWAL ANGSURAN PINJAMAN")
        appendLine(coop.name)
        appendLine("-----------------------------")
        if (loanNo.isNotBlank()) appendLine("No. Pinjaman : $loanNo")
        if (memberName.isNotBlank()) appendLine("Anggota      : $memberName")
        appendLine("Pokok        : ${formatIdr(summary.principal)}")
        appendLine("Bunga/bln    : ${summary.monthlyRatePct}% (${if (summary.method == LoanCalculationMethod.FLAT) "Flat" else "Efektif"})")
        appendLine("Tenor        : ${summary.termMonths} bulan")
        appendLine("Total Bunga  : ${formatIdr(summary.totalInterest)}")
        appendLine("Total Bayar  : ${formatIdr(summary.totalRepayment)}")
        appendLine("-----------------------------")
        summary.schedule.forEach { row ->
          appendLine("Bln ${row.month}: Pokok ${formatIdr(row.principalPart)} + Jasa ${formatIdr(row.interestPart)} = ${formatIdr(row.totalInstallment)} (Sisa ${formatIdr(row.remainingPrincipal)})")
        }
      }
    } else {
      buildString {
        appendLine("LOAN INSTALLMENT SCHEDULE")
        appendLine(coop.name)
        appendLine("-----------------------------")
        if (loanNo.isNotBlank()) appendLine("Loan No      : $loanNo")
        if (memberName.isNotBlank()) appendLine("Member       : $memberName")
        appendLine("Principal    : ${formatIdr(summary.principal)}")
        appendLine("Monthly Rate : ${summary.monthlyRatePct}% (${if (summary.method == LoanCalculationMethod.FLAT) "Flat" else "Effective"})")
        appendLine("Term         : ${summary.termMonths} months")
        appendLine("Total Int.   : ${formatIdr(summary.totalInterest)}")
        appendLine("Total Repay  : ${formatIdr(summary.totalRepayment)}")
        appendLine("-----------------------------")
        summary.schedule.forEach { row ->
          appendLine("Mo ${row.month}: Prin ${formatIdr(row.principalPart)} + Int ${formatIdr(row.interestPart)} = ${formatIdr(row.totalInstallment)} (Rem ${formatIdr(row.remainingPrincipal)})")
        }
      }
    }
  }

  fun formatShuReceipt(
    coop: Cooperative,
    share: MemberShuShare,
    periodYear: Int,
    language: AppLanguage,
  ): String {
    val remaining = (share.totalShu - share.paidAmount).coerceAtLeast(0L)
    return if (language == AppLanguage.ID) {
      buildString {
        appendLine("SLIP PEMBAGIAN SHU ANGGOTA")
        appendLine(coop.name)
        appendLine("-----------------------------")
        appendLine("Tahun Buku   : $periodYear")
        appendLine("Anggota      : ${share.memberName}")
        appendLine("Jasa Modal   : ${formatIdr(share.capitalShu)}")
        appendLine("Jasa Usaha   : ${formatIdr(share.businessShu)}")
        appendLine("Total SHU    : ${formatIdr(share.totalShu)}")
        appendLine("Sudah Dibayar: ${formatIdr(share.paidAmount)}")
        appendLine("Sisa Hak SHU : ${formatIdr(remaining)}")
        appendLine("Status       : ${share.status}")
      }
    } else {
      buildString {
        appendLine("MEMBER SHU DISTRIBUTION SLIP")
        appendLine(coop.name)
        appendLine("-----------------------------")
        appendLine("Fiscal Year  : $periodYear")
        appendLine("Member       : ${share.memberName}")
        appendLine("Capital Share: ${formatIdr(share.capitalShu)}")
        appendLine("Patronage    : ${formatIdr(share.businessShu)}")
        appendLine("Total SHU    : ${formatIdr(share.totalShu)}")
        appendLine("Paid Amount  : ${formatIdr(share.paidAmount)}")
        appendLine("Remaining    : ${formatIdr(remaining)}")
        appendLine("Status       : ${share.status}")
      }
    }
  }
}
