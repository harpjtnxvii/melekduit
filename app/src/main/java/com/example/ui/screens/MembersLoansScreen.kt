@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.currentMonthIso
import com.example.core.formatDateId
import com.example.core.formatIdr
import com.example.core.isValidIsoDate
import com.example.core.isValidIsoMonth
import com.example.core.isValidPhoneOrBlank
import com.example.core.parseNonNegativeLongOrNull
import com.example.core.todayIso
import com.example.data.model.Member
import com.example.domain.AutoJournalEngine
import com.example.domain.LoanAndReceiptEngine
import com.example.domain.TxSubType
import com.example.ui.CoopViewModel
import com.example.ui.CoopWorkspaceData
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CoopAccentContainer
import com.example.ui.components.CoopCard
import com.example.ui.components.CoopModalSheet
import com.example.ui.components.CoopPillButton
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineErrorText
import com.example.ui.components.MoneyText
import com.example.ui.components.RoleReadOnlyBanner
import com.example.ui.components.SearchFilterField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.LocalCoopStrings

internal fun sharePlainTextReceipt(context: Context, subject: String, body: String) {
  val sendIntent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, subject)
    putExtra(Intent.EXTRA_TEXT, body)
  }
  context.startActivity(Intent.createChooser(sendIntent, subject))
}

@Composable
fun MembersLoansScreen(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  modifier: Modifier = Modifier,
) {
  val s = LocalCoopStrings.current
  var tab by remember { mutableIntStateOf(0) }
  var quickDepositMember by remember { mutableStateOf<Member?>(null) }
  val tabs = listOf(
    "${s.membersTabTitle} (${data.members.size})",
    s.savingsTabTitle,
    "${s.loansTabTitle} (${data.loans.size})",
  )
  val canEdit = data.currentRole.canManageMembers()

  Column(modifier = modifier.fillMaxSize()) {
    SecondaryTabRow(selectedTabIndex = tab) {
      tabs.forEachIndexed { idx, label ->
        Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label) })
      }
    }
    when (tab) {
      0 -> MembersDirectoryTab(
        data = data,
        viewModel = viewModel,
        canEdit = canEdit,
        onQuickDeposit = { member ->
          quickDepositMember = member
          tab = 1
        },
      )
      1 -> SavingsAndBulkTab(
        data = data,
        viewModel = viewModel,
        canEdit = canEdit,
        preselectedMember = quickDepositMember,
        onConsumePreselected = { quickDepositMember = null },
      )
      else -> LoansManagementTab(data, viewModel, canEdit)
    }
  }
}

@Composable
private fun MembersDirectoryTab(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  canEdit: Boolean,
  onQuickDeposit: (Member) -> Unit,
) {
  val coop = data.activeCoop ?: return
  val context = LocalContext.current
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var query by remember { mutableStateOf("") }
  var editingMember by remember { mutableStateOf<Member?>(null) }
  var showMemberForm by remember { mutableStateOf(false) }
  var selectedCardMember by remember { mutableStateOf<Member?>(null) }
  var statusConfirmMember by remember { mutableStateOf<Member?>(null) }

  val filtered = remember(data.members, query) {
    val q = query.trim().lowercase()
    if (q.isBlank()) data.members
    else data.members.filter { it.fullName.lowercase().contains(q) || it.memberNo.lowercase().contains(q) || it.phone.lowercase().contains(q) }
  }

  LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (!canEdit) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      SectionHeader(
        s.memberRegisterTitle,
        "${if (isId) "Total Simpanan Anggota" else "Total Member Savings"}: ${formatIdr(data.members.sumOf { it.totalSavings })}",
        action = {
          if (canEdit) {
            OutlinedButton(onClick = { editingMember = null; showMemberForm = true }, modifier = Modifier.testTag("add_member_button")) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Text(s.addMemberLabel)
            }
          }
        },
      )
    }
    item {
      SearchFilterField(
        query = query,
        onQueryChange = { query = it },
        placeholder = s.searchMemberHint,
        modifier = Modifier.testTag("search_member_input"),
      )
    }
    if (filtered.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Filled.Badge,
          title = if (data.members.isEmpty()) (if (isId) "Belum Ada Anggota Terdaftar" else "No Members Registered")
          else (if (isId) "Anggota Tidak Ditemukan" else "No Matching Members"),
          description = if (isId) "Daftarkan anggota untuk melacak Simpanan Pokok, Wajib, Sukarela, dan pinjaman."
          else "Add cooperative members to track Principal, Mandatory, Voluntary savings and loans.",
          actionLabel = when {
            query.isNotBlank() -> s.clearFiltersLabel
            canEdit && data.members.isEmpty() -> s.addMemberLabel
            else -> null
          },
          onAction = when {
            query.isNotBlank() -> { { query = "" } }
            canEdit && data.members.isEmpty() -> { { editingMember = null; showMemberForm = true } }
            else -> null
          },
        )
      }
    } else {
      items(filtered, key = { it.id }) { m ->
        CoopCard(
          onClick = { selectedCardMember = m },
          modifier = Modifier.testTag("member_card_${m.memberNo}"),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${m.memberNo} — ${m.fullName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("${if (isId) "Gabung" else "Joined"} ${formatDateId(m.joinDate)} • ${m.phone.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              StatusChip(
                text = m.status,
                containerColor = if (m.status == "ACTIVE") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (m.status == "ACTIVE") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${if (isId) "Pokok" else "Prin"}: ${formatIdr(m.principalBalance)}", style = MaterialTheme.typography.labelSmall)
              Text("${if (isId) "Wajib" else "Mand"}: ${formatIdr(m.mandatoryBalance)}", style = MaterialTheme.typography.labelSmall)
              Text("${if (isId) "Sukarela" else "Vol"}: ${formatIdr(m.voluntaryBalance)}", style = MaterialTheme.typography.labelSmall)
            }
            if (m.outstandingLoan > 0L) {
              Text(
                "${if (isId) "Sisa Pinjaman" else "Outstanding Loan"}: ${formatIdr(m.outstandingLoan)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  if (showMemberForm) {
    val base = editingMember ?: Member(
      coopId = coop.id,
      staffUids = coop.staffUids,
      memberNo = "ANG-${(data.members.size + 1).toString().padStart(3, '0')}",
      joinDate = todayIso(),
    )
    var no by remember(base.id) { mutableStateOf(base.memberNo) }
    var fullName by remember(base.id) { mutableStateOf(base.fullName) }
    var phone by remember(base.id) { mutableStateOf(base.phone) }
    var address by remember(base.id) { mutableStateOf(base.address) }
    var exempt by remember(base.id) { mutableStateOf(base.exemptMandatory) }
    var submitted by remember(base.id) { mutableStateOf(false) }

    val noTrim = no.trim()
    val nameTrim = fullName.trim()
    val duplicateNo = data.members.any { it.id != base.id && it.memberNo.equals(noTrim, ignoreCase = true) }
    val phoneValid = isValidPhoneOrBlank(phone)
    val valid = noTrim.length >= 2 && nameTrim.length >= 2 && !duplicateNo && phoneValid

    CoopModalSheet(
      title = if (editingMember == null) s.addMemberLabel else (if (isId) "Ubah Data Anggota" else "Edit Member"),
      subtitle = coop.name,
      onDismiss = { showMemberForm = false; editingMember = null },
      footer = {
        CoopPillButton(
          text = s.saveLabel,
          onClick = {
            submitted = true
            if (valid) {
              val member = base.copy(
                memberNo = noTrim,
                fullName = nameTrim,
                phone = phone.trim(),
                address = address.trim(),
                exemptMandatory = exempt,
              )
              viewModel.runWrite(if (isId) "Anggota ${member.fullName} disimpan." else "Member ${member.fullName} saved.") {
                viewModel.writes.saveMember(member, data.currentRole.name)
              }
              showMemberForm = false; editingMember = null
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("confirm_add_member_button"),
        )
      },
    ) {
      OutlinedTextField(
        value = no,
        onValueChange = { no = it },
        label = { Text(if (isId) "No. Anggota *" else "Member No. *") },
        isError = submitted && (noTrim.length < 2 || duplicateNo),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = fullName,
        onValueChange = { fullName = it },
        label = { Text(if (isId) "Nama Lengkap *" else "Full Name *") },
        isError = submitted && nameTrim.length < 2,
        modifier = Modifier.fillMaxWidth().testTag("member_name_input"),
        singleLine = true,
      )
      OutlinedTextField(
        value = phone,
        onValueChange = { phone = it },
        label = { Text(if (isId) "No. HP / WhatsApp" else "Phone") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        isError = submitted && !phoneValid,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = address,
        onValueChange = { address = it },
        label = { Text(if (isId) "Alamat" else "Address") },
        modifier = Modifier.fillMaxWidth(),
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = exempt, onCheckedChange = { exempt = it })
        Text(if (isId) "Bebaskan dari tagihan Simpanan Wajib bulanan" else "Exempt from Monthly Mandatory Savings", style = MaterialTheme.typography.bodySmall)
      }
      if (submitted && !valid) {
        InlineErrorText(
          when {
            duplicateNo -> if (isId) "No. Anggota '$noTrim' sudah digunakan." else "Member No. '$noTrim' is already in use."
            !phoneValid -> if (isId) "Format nomor telepon tidak valid (7–16 digit)." else "Invalid phone number format (7–16 digits)."
            else -> if (isId) "No. Anggota dan Nama Lengkap minimal 2 karakter." else "Member No. and Full Name require at least 2 characters."
          },
        )
      }
    }
  }

  selectedCardMember?.let { m ->
    CoopModalSheet(
      title = if (isId) "Kartu Anggota Digital" else "Digital Member Card",
      subtitle = "${coop.name} • ${m.memberNo}",
      onDismiss = { selectedCardMember = null },
      footer = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = {
              val summary = LoanAndReceiptEngine.formatMemberCardSummary(coop, m, s.language)
              sharePlainTextReceipt(context, "${s.shareSummaryLabel}: ${m.fullName}", summary)
            },
            modifier = Modifier.weight(1f).testTag("share_member_card_button"),
          ) {
            Icon(CoopIcons.ShareReceipt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(s.shareSummaryLabel, maxLines = 1)
          }
          if (canEdit) {
            CoopPillButton(
              text = s.quickDepositLabel,
              icon = Icons.Filled.Savings,
              onClick = {
                selectedCardMember = null
                onQuickDeposit(m)
              },
              modifier = Modifier.weight(1f).testTag("quick_deposit_member_button"),
            )
          }
        }
      },
    ) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(m.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            StatusChip(
              text = m.status,
              containerColor = if (m.status == "ACTIVE") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
              contentColor = if (m.status == "ACTIVE") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text("${if (isId) "Gabung" else "Joined"}: ${formatDateId(m.joinDate)} • ${m.phone.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (m.address.isNotBlank()) Text(m.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(if (isId) "Simp. Pokok" else "Principal Savings", style = MaterialTheme.typography.bodySmall)
        MoneyText(m.principalBalance)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(if (isId) "Simp. Wajib" else "Mandatory Savings", style = MaterialTheme.typography.bodySmall)
        MoneyText(m.mandatoryBalance)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(if (isId) "Simp. Sukarela" else "Voluntary Savings", style = MaterialTheme.typography.bodySmall)
        MoneyText(m.voluntaryBalance)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(if (isId) "Total Simpanan" else "Total Savings", fontWeight = FontWeight.Bold)
        MoneyText(m.totalSavings, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
      }
      if (m.outstandingLoan > 0L) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(if (isId) "Sisa Pinjaman" else "Active Loan Balance", style = MaterialTheme.typography.bodySmall)
          MoneyText(m.outstandingLoan, color = MaterialTheme.colorScheme.error)
        }
      }
      val memberMutations = remember(data.savingsMutations, m.id) {
        data.savingsMutations.filter { it.memberId == m.id }.take(4)
      }
      val memberLoans = remember(data.loans, m.id) {
        data.loans.filter { it.memberId == m.id }.take(2)
      }
      if (memberMutations.isNotEmpty() || memberLoans.isNotEmpty()) {
        HorizontalDivider()
        Text(
          if (isId) "Aktivitas Terbaru" else "Recent Activity",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
        memberMutations.forEach { mut ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              "${mut.savingsType} (${mut.direction}) • ${formatDateId(mut.mutationDate)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            MoneyText(
              amount = mut.amount,
              color = if (mut.direction == "DEPOSIT") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
        memberLoans.forEach { ln ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              "${ln.loanNo} (${ln.status}) • ${formatDateId(ln.disbursementDate)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            Text(
              "${if (isId) "Sisa" else "Rem"} ${formatIdr(ln.remainingPrincipal)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
      if (canEdit) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = {
              editingMember = m
              selectedCardMember = null
              showMemberForm = true
            },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(s.editLabel)
          }
          val nextStatus = if (m.status == "ACTIVE") "INACTIVE" else "ACTIVE"
          OutlinedButton(
            onClick = {
              statusConfirmMember = m
              selectedCardMember = null
            },
            modifier = Modifier.weight(1f),
          ) {
            Text(nextStatus)
          }
        }
      }
    }
  }

  statusConfirmMember?.let { m ->
    val nextStatus = if (m.status == "ACTIVE") "INACTIVE" else "ACTIVE"
    val toInactive = nextStatus == "INACTIVE"
    ConfirmActionDialog(
      title = if (isId) {
        if (toInactive) "Nonaktifkan ${m.fullName}?" else "Aktifkan ${m.fullName}?"
      } else {
        if (toInactive) "Deactivate ${m.fullName}?" else "Activate ${m.fullName}?"
      },
      message = if (isId) {
        if (toInactive) "Anggota nonaktif dikecualikan dari tagihan simpanan wajib dan pencairan pinjaman baru."
        else "Anggota akan diaktifkan kembali untuk transaksi simpanan dan pinjaman."
      } else {
        if (toInactive) "Inactive members are excluded from bulk mandatory savings billing and new loan disbursements."
        else "Member will be restored to active status for savings and loan transactions."
      },
      confirmLabel = nextStatus,
      isDestructive = toInactive,
      onConfirm = {
        viewModel.runWrite(if (isId) "Status anggota: $nextStatus." else "Member marked $nextStatus.") {
          viewModel.writes.saveMember(m.copy(status = nextStatus), data.currentRole.name)
        }
        statusConfirmMember = null
      },
      onDismiss = { statusConfirmMember = null },
    )
  }
}

@Composable
private fun SavingsAndBulkTab(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  canEdit: Boolean,
  preselectedMember: Member? = null,
  onConsumePreselected: () -> Unit = {},
) {
  val coop = data.activeCoop ?: return
  val context = LocalContext.current
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var billingMonth by remember { mutableStateOf(currentMonthIso()) }
  var bulkAmountStr by remember(coop.defaultMandatorySavings) { mutableStateOf(coop.defaultMandatorySavings.toString()) }
  var showSingleSavings by remember(preselectedMember?.id) { mutableStateOf(preselectedMember != null) }
  var confirmBulkSave by remember { mutableStateOf(false) }
  var mutFilter by remember { mutableStateOf("ALL") }

  val validMonth = isValidIsoMonth(billingMonth)
  val parsedBulk = parseNonNegativeLongOrNull(bulkAmountStr)
  val bulkAmount = parsedBulk ?: 0L

  val paidThisMonthMemberIds = remember(data.savingsMutations, billingMonth) {
    data.savingsMutations
      .filter { it.savingsType == "MANDATORY" && it.direction == "DEPOSIT" && it.billingMonth == billingMonth.trim() }
      .map { it.memberId }
      .toSet()
  }
  val unpaidActiveMembers = remember(data.members, paidThisMonthMemberIds) {
    data.members.filter { it.status == "ACTIVE" && !it.exemptMandatory && it.id !in paidThisMonthMemberIds }
  }
  val totalDeposits = remember(data.savingsMutations) {
    data.savingsMutations.filter { it.direction == "DEPOSIT" }.sumOf { it.amount }
  }
  val totalWithdrawals = remember(data.savingsMutations) {
    data.savingsMutations.filter { it.direction == "WITHDRAWAL" }.sumOf { it.amount }
  }
  val filteredMutations = remember(data.savingsMutations, mutFilter) {
    when (mutFilter) {
      "DEPOSIT", "WITHDRAWAL" -> data.savingsMutations.filter { it.direction == mutFilter }
      "PRINCIPAL", "MANDATORY", "VOLUNTARY" -> data.savingsMutations.filter { it.savingsType == mutFilter }
      else -> data.savingsMutations
    }
  }

  LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (!canEdit) {
      item { RoleReadOnlyBanner(data.currentRole.label) }
    }
    item {
      CoopAccentContainer(accentColor = MaterialTheme.colorScheme.secondary) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          SectionHeader(
            if (isId) "Tagihan Simpanan Wajib Bulanan" else "Bulk Monthly Mandatory Savings",
            if (isId) "Otomatis cegah tagihan ganda di bulan yang sama" else "Prevents duplicate billing in the same month",
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = billingMonth,
              onValueChange = { billingMonth = it },
              label = { Text(if (isId) "Bulan (yyyy-MM)" else "Month (yyyy-MM)") },
              isError = !validMonth,
              modifier = Modifier.weight(1f),
              singleLine = true,
            )
            OutlinedTextField(
              value = bulkAmountStr,
              onValueChange = { bulkAmountStr = it },
              label = { Text(if (isId) "Nominal / Anggota" else "Amount / Member") },
              isError = parsedBulk == null || bulkAmount <= 0L,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
              singleLine = true,
            )
          }
          Text(
            if (isId) {
              "Anggota belum bayar: ${unpaidActiveMembers.size} • Total Tagihan: ${formatIdr(unpaidActiveMembers.size * bulkAmount)}"
            } else {
              "Eligible unpaid active members: ${unpaidActiveMembers.size} • Total Batch: ${formatIdr(unpaidActiveMembers.size * bulkAmount)}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
          if (!validMonth) {
            InlineErrorText(if (isId) "Format bulan wajib yyyy-MM (misal 2026-12)." else "Month must use yyyy-MM format (e.g. 2026-12).")
          } else if (parsedBulk == null || bulkAmount <= 0L) {
            InlineErrorText(if (isId) "Nominal per anggota harus lebih dari Rp 0." else "Amount per member must be greater than Rp 0.")
          }
          CoopPillButton(
            text = if (isId) "Tagih Simpanan Wajib (${unpaidActiveMembers.size})"
            else "Collect Bulk Mandatory (${unpaidActiveMembers.size})",
            icon = Icons.Filled.Savings,
            enabled = canEdit && validMonth && unpaidActiveMembers.isNotEmpty() && parsedBulk != null && bulkAmount > 0L,
            onClick = { confirmBulkSave = true },
            modifier = Modifier.fillMaxWidth().testTag("post_bulk_mandatory_button"),
          )
        }
      }
    }

    if (data.savingsMutations.isNotEmpty()) {
      item {
        CoopCard {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text(if (isId) "Total Setoran" else "Total Deposits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              MoneyText(totalDeposits, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(if (isId) "Total Penarikan" else "Total Withdrawals", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              MoneyText(totalWithdrawals, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    item {
      SectionHeader(
        if (isId) "Mutasi Simpanan Anggota" else "Member Savings Mutations",
        if (isId) "Otomatis catat jurnal & siapkan kwitansi" else "Auto-posts journal & printable receipt",
        action = {
          if (canEdit && data.members.isNotEmpty()) {
            OutlinedButton(onClick = { showSingleSavings = true }, modifier = Modifier.testTag("single_savings_button")) {
              Text(if (isId) "Setor / Tarik" else "New Entry")
            }
          }
        },
      )
    }

    if (data.savingsMutations.isNotEmpty()) {
      item {
        val filters = listOf("ALL", "DEPOSIT", "WITHDRAWAL", "MANDATORY", "VOLUNTARY")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(filters) { f ->
            val label = when (f) {
              "ALL" -> if (isId) "Semua" else "All"
              "DEPOSIT" -> if (isId) "Setoran" else "Deposit"
              "WITHDRAWAL" -> if (isId) "Penarikan" else "Withdrawal"
              "MANDATORY" -> if (isId) "Wajib" else "Mandatory"
              else -> if (isId) "Sukarela" else "Voluntary"
            }
            FilterChip(
              selected = mutFilter == f,
              onClick = { mutFilter = f },
              label = { Text(label) },
              modifier = Modifier.testTag("savings_filter_$f"),
            )
          }
        }
      }
    }

    if (filteredMutations.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Filled.Savings,
          title = if (data.savingsMutations.isEmpty()) (if (isId) "Belum Ada Mutasi Simpanan" else "No Savings Mutations Yet")
          else (if (isId) "Tidak Ada Mutasi Sesuai Filter" else "No Matching Mutations"),
          description = if (isId) "Catat setoran anggota atau jalankan tagihan wajib di atas." else "Record member deposits/withdrawals or run bulk billing above.",
          actionLabel = if (mutFilter != "ALL") s.clearFiltersLabel else null,
          onAction = if (mutFilter != "ALL") { { mutFilter = "ALL" } } else null,
        )
      }
    } else {
      items(filteredMutations.take(25), key = { it.id }) { mut ->
        CoopCard {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${mut.memberName} • ${mut.savingsType}", style = MaterialTheme.typography.titleSmall)
              Text("${formatDateId(mut.mutationDate)} • ${mut.direction}${if (mut.billingMonth.isNotBlank()) " (${mut.billingMonth})" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              MoneyText(
                amount = mut.amount,
                color = if (mut.direction == "DEPOSIT") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
              )
              IconButton(
                onClick = {
                  val receipt = LoanAndReceiptEngine.formatSavingsReceipt(coop, mut, s.language)
                  sharePlainTextReceipt(context, "${s.shareReceiptLabel}: ${mut.memberName}", receipt)
                },
              ) {
                Icon(CoopIcons.ShareReceipt, contentDescription = s.shareReceiptLabel, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(20.dp)) }
  }

  if (confirmBulkSave) {
    val totalBatch = unpaidActiveMembers.size * bulkAmount
    ConfirmActionDialog(
      title = if (isId) "Posting Simpanan Wajib Massal?" else "Post Bulk Mandatory Savings?",
      message = if (isId) {
        "Mencatat ${unpaidActiveMembers.size} anggota untuk bulan ${billingMonth.trim()} senilai total ${formatIdr(totalBatch)} ke Jurnal Umum?"
      } else {
        "Record ${unpaidActiveMembers.size} members for ${billingMonth.trim()} totaling ${formatIdr(totalBatch)} to General Journal?"
      },
      confirmLabel = if (isId) "Posting" else "Post Batch",
      onConfirm = {
        confirmBulkSave = false
        viewModel.postBulkMandatorySavings(data, billingMonth.trim(), unpaidActiveMembers, bulkAmount)
      },
      onDismiss = { confirmBulkSave = false },
    )
  }

  if (showSingleSavings && data.members.isNotEmpty()) {
    var selectedMember by remember(preselectedMember?.id) {
      mutableStateOf(preselectedMember ?: data.members.first())
    }
    var savType by remember { mutableStateOf("VOLUNTARY") }
    var direction by remember { mutableStateOf("DEPOSIT") }
    var amountStr by remember { mutableStateOf("100000") }
    var savDateStr by remember { mutableStateOf(todayIso()) }
    var notes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val availableBal = when (savType) {
      "PRINCIPAL" -> selectedMember.principalBalance
      "MANDATORY" -> selectedMember.mandatoryBalance
      else -> selectedMember.voluntaryBalance
    }

    val previewAmt = parseNonNegativeLongOrNull(amountStr) ?: 0L
    val projectedBal = if (direction == "DEPOSIT") availableBal + previewAmt else (availableBal - previewAmt).coerceAtLeast(0L)

    CoopModalSheet(
      title = if (isId) "Catat Simpanan" else "Record Savings",
      subtitle = selectedMember.fullName,
      onDismiss = { showSingleSavings = false; onConsumePreselected() },
      footer = {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(
            if (isId) "Saldo $savType Setelahnya" else "Projected $savType Balance",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          MoneyText(projectedBal, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        CoopPillButton(
          text = if (isId) "Simpan Mutasi" else "Save Entry",
          icon = Icons.Filled.Savings,
          onClick = {
            if (!viewModel.checkPeriodOpen(data)) return@CoopPillButton
            if (selectedMember.status != "ACTIVE") {
              formError = if (isId) "Anggota tidak aktif. Aktifkan lebih dulu sebelum mencatat simpanan." else "Member is INACTIVE. Activate member before posting savings."
              return@CoopPillButton
            }
            val parsedAmt = parseNonNegativeLongOrNull(amountStr)
            if (parsedAmt == null || parsedAmt <= 0L) {
              formError = if (isId) "Nominal harus lebih dari Rp 0." else "Amount must be greater than Rp 0."
              return@CoopPillButton
            }
            val cleanDate = savDateStr.trim()
            if (!isValidIsoDate(cleanDate)) {
              formError = if (isId) "Format tanggal harus yyyy-MM-dd." else "Date must use yyyy-MM-dd format."
              return@CoopPillButton
            }
            if (direction == "WITHDRAWAL" && parsedAmt > availableBal) {
              formError = if (isId) "Penarikan melebihi saldo (${formatIdr(availableBal)})." else "Withdrawal exceeds balance (${formatIdr(availableBal)})."
              return@CoopPillButton
            }
            val subType = when {
              savType == "PRINCIPAL" && direction == "DEPOSIT" -> TxSubType.SAVINGS_PRINCIPAL
              savType == "PRINCIPAL" && direction == "WITHDRAWAL" -> TxSubType.SAVINGS_PRINCIPAL_WD
              savType == "MANDATORY" && direction == "DEPOSIT" -> TxSubType.SAVINGS_MANDATORY
              savType == "MANDATORY" && direction == "WITHDRAWAL" -> TxSubType.SAVINGS_MANDATORY_WD
              savType == "VOLUNTARY" && direction == "DEPOSIT" -> TxSubType.SAVINGS_VOLUNTARY_DEP
              else -> TxSubType.SAVINGS_VOLUNTARY_WD
            }
            val build = AutoJournalEngine.buildForSubType(
              subType = subType,
              amount = parsedAmt,
              unitId = "bu_02",
              memo = "$direction $savType - ${selectedMember.fullName}",
              accounts = data.accounts,
              currentCashBalance = data.statements.cashBalance,
              currentInventoryBalance = data.statements.inventoryBalance,
            )
            if (!build.isValid) {
              formError = build.errorMessage ?: "Invalid journal"
              return@CoopPillButton
            }
            viewModel.runWrite(if (isId) "Simpanan berhasil dicatat." else "Savings mutation recorded.") {
              viewModel.writes.recordSavingsMutation(
                coopId = coop.id,
                staffUids = coop.staffUids,
                actorRole = data.currentRole.name,
                member = selectedMember,
                savingsType = savType,
                direction = direction,
                amount = parsedAmt,
                date = cleanDate,
                billingMonth = if (savType == "MANDATORY") cleanDate.take(7) else "",
                periodId = data.activePeriod!!.id,
                journalNo = viewModel.nextJournalNo("JU", data.journals),
                lines = build.lines,
                notes = notes.trim(),
              )
            }
            showSingleSavings = false
            onConsumePreselected()
          },
          modifier = Modifier.fillMaxWidth().testTag("confirm_single_savings_button"),
        )
      },
    ) {
      DropdownSelector(
        label = if (isId) "Anggota" else "Member",
        selectedLabel = "${selectedMember.memberNo} - ${selectedMember.fullName} (${selectedMember.status})",
        options = data.members,
        optionLabel = { "${it.memberNo} - ${it.fullName} (${it.status})" },
        onSelect = { selectedMember = it; formError = null },
      )
      DropdownSelector(
        label = if (isId) "Jenis Simpanan" else "Savings Type",
        selectedLabel = savType,
        options = listOf("PRINCIPAL", "MANDATORY", "VOLUNTARY"),
        optionLabel = { it },
        onSelect = { savType = it; formError = null },
      )
      DropdownSelector(
        label = if (isId) "Arah Transaksi" else "Direction",
        selectedLabel = direction,
        options = listOf("DEPOSIT", "WITHDRAWAL"),
        optionLabel = { it },
        onSelect = { direction = it; formError = null },
      )
      Text(
        "${if (isId) "Saldo $savType saat ini" else "Current $savType balance"}: ${formatIdr(availableBal)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      OutlinedTextField(
        value = amountStr,
        onValueChange = { amountStr = it; formError = null },
        label = { Text(if (isId) "Nominal (IDR)" else "Amount (IDR)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = formError != null && (parseNonNegativeLongOrNull(amountStr) ?: 0L) <= 0L,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val presets = listOf("50rb" to "50000", "100rb" to "100000", "250rb" to "250000", "500rb" to "500000")
        items(presets) { (label, raw) ->
          SuggestionChip(onClick = { amountStr = raw; formError = null }, label = { Text(label) })
        }
      }
      OutlinedTextField(
        value = savDateStr,
        onValueChange = { savDateStr = it; formError = null },
        label = { Text(if (isId) "Tanggal (yyyy-MM-dd)" else "Date (yyyy-MM-dd)") },
        isError = !isValidIsoDate(savDateStr.trim()),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text(if (isId) "Catatan" else "Notes") },
        modifier = Modifier.fillMaxWidth(),
      )
      InlineErrorText(formError)
    }
  }
}
