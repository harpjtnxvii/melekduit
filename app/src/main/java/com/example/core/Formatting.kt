package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
private val isoDatePattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")
private val isoMonthPattern = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
private val emailPattern = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private val phoneAllowedPattern = Regex("^[+()0-9\\-\\s]{7,20}$")

fun formatIdr(amount: Long): String {
  val nf = NumberFormat.getNumberInstance(idLocale)
  val absText = nf.format(abs(amount))
  return if (amount < 0) "-Rp $absText" else "Rp $absText"
}

fun formatDateId(isoDate: String): String {
  if (isoDate.isBlank()) return "-"
  return try {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val formatter = SimpleDateFormat("dd MMM yyyy", idLocale)
    val parsed = parser.parse(isoDate)
    if (parsed != null) formatter.format(parsed) else isoDate
  } catch (_: Exception) {
    isoDate
  }
}

fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun currentMonthIso(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

fun currentYearInt(): Int = SimpleDateFormat("yyyy", Locale.US).format(Date()).toIntOrNull() ?: 2026

fun isValidIsoDate(raw: String): Boolean {
  val trimmed = raw.trim()
  if (!isoDatePattern.matches(trimmed)) return false
  return try {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    parser.parse(trimmed) != null
  } catch (_: Exception) {
    false
  }
}

fun isValidIsoMonth(raw: String): Boolean = isoMonthPattern.matches(raw.trim())

fun compareIsoDates(startIso: String, endIso: String): Int {
  return try {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val d1 = parser.parse(startIso.trim())
    val d2 = parser.parse(endIso.trim())
    if (d1 != null && d2 != null) d1.compareTo(d2) else startIso.trim().compareTo(endIso.trim())
  } catch (_: Exception) {
    startIso.trim().compareTo(endIso.trim())
  }
}

fun addMonthsIso(startIso: String, months: Int): String {
  if (!isValidIsoDate(startIso)) return startIso
  return try {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val parsed = parser.parse(startIso.trim()) ?: return startIso
    val cal = Calendar.getInstance(Locale.US).apply {
      time = parsed
      add(Calendar.MONTH, months)
    }
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
  } catch (_: Exception) {
    startIso
  }
}

fun isValidEmailOrBlank(raw: String): Boolean {
  val trimmed = raw.trim()
  return trimmed.isEmpty() || emailPattern.matches(trimmed)
}

fun isValidPhoneOrBlank(raw: String): Boolean {
  val trimmed = raw.trim()
  if (trimmed.isEmpty()) return true
  if (!phoneAllowedPattern.matches(trimmed)) return false
  val digitCount = trimmed.count { it.isDigit() }
  return digitCount in 7..16
}

fun parseLongInput(raw: String): Long {
  val digits = raw.replace(".", "").replace(",", "").replace(" ", "").trim()
  return digits.toLongOrNull() ?: 0L
}

fun parseNonNegativeLongOrNull(raw: String): Long? {
  val cleaned = raw.replace(".", "").replace(",", "").replace(" ", "").trim()
  if (cleaned.isEmpty()) return null
  val parsed = cleaned.toLongOrNull() ?: return null
  return parsed.takeIf { it >= 0L }
}

fun parseCsvOptionalNonNegativeLong(raw: String?): Pair<Boolean, Long> {
  val trimmed = raw?.trim().orEmpty()
  if (trimmed.isEmpty()) return true to 0L
  val parsed = trimmed.replace(" ", "").toLongOrNull() ?: return false to 0L
  return if (parsed >= 0L) (true to parsed) else (false to 0L)
}

fun parseDoubleInput(raw: String): Double {
  return raw.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
}

fun parseDoubleStrictOrNull(raw: String): Double? {
  val trimmed = raw.replace(",", ".").trim()
  if (trimmed.isEmpty()) return null
  val parsed = trimmed.toDoubleOrNull() ?: return null
  return parsed.takeIf { it.isFinite() }
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}
