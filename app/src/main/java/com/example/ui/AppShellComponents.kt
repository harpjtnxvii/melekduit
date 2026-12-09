package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.isValidPhoneOrBlank
import com.example.core.parseNonNegativeLongOrNull
import com.example.ui.components.CoopModalSheet
import com.example.ui.components.CoopPillButton
import com.example.ui.components.DropdownSelector
import com.example.ui.components.InlineErrorText
import com.example.ui.components.StatusChip
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.CoopNavy
import com.example.ui.theme.CoopNavyDark
import com.example.ui.theme.CoopSlateIndigo
import com.example.ui.theme.LocalCoopStrings

@Composable
internal fun StageSidebarContent(
  currentRoute: CoopRoute,
  coopName: String,
  periodLabel: String,
  unitLabel: String,
  isPeriodOpen: Boolean,
  onNavigate: (CoopRoute) -> Unit,
  onOpenDisplaySettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = LocalCoopStrings.current
  Column(modifier = modifier.background(CoopNavyDark).navigationBarsPadding()) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(CoopNavy, CoopNavyDark)
          )
        )
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = Color.White.copy(alpha = 0.14f),
          shape = RoundedCornerShape(10.dp),
        ) {
          Icon(
            imageVector = CoopIcons.Cooperative,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.padding(8.dp).size(18.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            "MELEK DUIT",
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
          )
          Text(
            coopName,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(Modifier.height(12.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        StatusChip(
          text = periodLabel,
          containerColor = if (isPeriodOpen) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.errorContainer,
          contentColor = if (isPeriodOpen) Color.White else MaterialTheme.colorScheme.onErrorContainer,
        )
        StatusChip(
          text = unitLabel,
          containerColor = Color.White.copy(alpha = 0.12f),
          contentColor = Color.White.copy(alpha = 0.9f),
        )
      }
    }

    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)) {
      WorkflowStage.entries.forEachIndexed { stageIdx, stage ->
        item(key = "stage_${stage.name}") {
          if (stageIdx > 0) {
            HorizontalDivider(
              color = Color.White.copy(alpha = 0.08f),
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
          }
          Text(
            text = stage.localizedTitle(s).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.56f),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
          )
        }
        val stageRoutes = CoopRoute.entries.filter { it.stage == stage && it.showInSidebar }
        items(stageRoutes, key = { it.route }) { r ->
          val selected = currentRoute == r
          Surface(
            color = if (selected) CoopSlateIndigo.copy(alpha = 0.48f) else Color.Transparent,
            shape = RoundedCornerShape(12.dp),
            border = if (selected) BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)) else null,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 10.dp, vertical = 2.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable { onNavigate(r) }
              .testTag("nav_${r.route}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (selected) {
                Box(
                  modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White),
                )
                Spacer(Modifier.width(8.dp))
              }
              Icon(
                imageVector = r.icon,
                contentDescription = r.localizedLabel(s),
                tint = if (selected) Color.White else Color.White.copy(alpha = 0.74f),
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(12.dp))
              Text(
                text = r.localizedLabel(s),
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.88f),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    // Bottom quick bar inside Drawer for Language / Theme / Contrast
    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
    Surface(
      color = Color.White.copy(alpha = 0.08f),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onOpenDisplaySettings),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(CoopIcons.ContrastMode, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(
          text = s.displaySettingsTitle,
          style = MaterialTheme.typography.labelMedium,
          color = Color.White,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
internal fun AppearanceSettingsSheet(
  currentLanguage: AppLanguage,
  isDarkTheme: Boolean,
  isHighContrast: Boolean,
  onSelectLanguage: (AppLanguage) -> Unit,
  onSelectDarkTheme: (Boolean) -> Unit,
  onSelectHighContrast: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalCoopStrings.current
  CoopModalSheet(
    title = s.displaySettingsTitle,
    subtitle = s.displaySettingsSubtitle,
    onDismiss = onDismiss,
    footer = {
      CoopPillButton(
        text = s.doneLabel,
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth(),
      )
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(s.languageLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = currentLanguage == AppLanguage.ID,
          onClick = { onSelectLanguage(AppLanguage.ID) },
          label = { Text("Bahasa Indonesia") },
          modifier = Modifier.testTag("lang_id_chip"),
        )
        FilterChip(
          selected = currentLanguage == AppLanguage.EN,
          onClick = { onSelectLanguage(AppLanguage.EN) },
          label = { Text("English") },
          modifier = Modifier.testTag("lang_en_chip"),
        )
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(s.themeModeLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = !isDarkTheme,
          onClick = { onSelectDarkTheme(false) },
          label = { Text(s.lightThemeLabel) },
          leadingIcon = { Icon(CoopIcons.Sun, contentDescription = null, modifier = Modifier.size(16.dp)) },
          modifier = Modifier.testTag("theme_light_chip"),
        )
        FilterChip(
          selected = isDarkTheme,
          onClick = { onSelectDarkTheme(true) },
          label = { Text(s.darkThemeLabel) },
          leadingIcon = { Icon(CoopIcons.Moon, contentDescription = null, modifier = Modifier.size(16.dp)) },
          modifier = Modifier.testTag("theme_dark_chip"),
        )
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(s.contrastModeLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = !isHighContrast,
          onClick = { onSelectHighContrast(false) },
          label = { Text(s.standardContrastLabel) },
          modifier = Modifier.testTag("contrast_standard_chip"),
        )
        FilterChip(
          selected = isHighContrast,
          onClick = { onSelectHighContrast(true) },
          label = { Text(s.highContrastLabel) },
          leadingIcon = { Icon(CoopIcons.ContrastMode, contentDescription = null, modifier = Modifier.size(16.dp)) },
          modifier = Modifier.testTag("contrast_high_chip"),
        )
      }
    }
  }
}

@Composable
internal fun PeriodUnitFilterSheet(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  onDismiss: () -> Unit,
) {
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  CoopModalSheet(
    title = s.filterScopeDesc,
    subtitle = if (isId) "Sesuaikan periode buku & cakupan unit usaha" else "Switch active accounting period & business unit scope",
    onDismiss = onDismiss,
    footer = {
      CoopPillButton(
        text = s.doneLabel,
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth(),
      )
    },
  ) {
    if (data.periods.isNotEmpty()) {
      DropdownSelector(
        label = if (isId) "Periode Akuntansi" else "Accounting Period",
        selectedLabel = data.activePeriod?.name ?: s.allPeriodsLabel,
        options = data.periods,
        optionLabel = { "${it.name} (${it.status})" },
        onSelect = { viewModel.selectPeriod(it.id) },
      )
    }
    val unitOptions = listOf("" to "${s.consolidatedLabel} (All Units)") + data.businessUnits.map { it.id to "${it.code} ${it.name}" }
    val selectedLabel = unitOptions.firstOrNull { it.first == data.selectedUnitId }?.second ?: s.consolidatedLabel
    DropdownSelector(
      label = if (isId) "Cakupan Laporan / Unit" else "Reporting / Ledger Scope",
      selectedLabel = selectedLabel,
      options = unitOptions,
      optionLabel = { it.second },
      onSelect = { viewModel.selectUnitFilter(it.first) },
    )
  }
}

@Composable
internal fun CreateCoopSheet(
  existingNames: List<String> = emptyList(),
  onCreate: (name: String, legalNo: String, address: String, phone: String, principal: Long, mandatory: Long) -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalCoopStrings.current
  val isId = s.language == AppLanguage.ID
  var cname by remember { mutableStateOf("") }
  var clegal by remember { mutableStateOf("") }
  var caddr by remember { mutableStateOf("") }
  var cphone by remember { mutableStateOf("") }
  var cprin by remember { mutableStateOf("100000") }
  var cmand by remember { mutableStateOf("50000") }
  var submitted by remember { mutableStateOf(false) }

  val duplicateName = existingNames.any { it.trim().equals(cname.trim(), ignoreCase = true) }
  val phoneValid = isValidPhoneOrBlank(cphone)
  val prinParsed = parseNonNegativeLongOrNull(cprin)
  val mandParsed = parseNonNegativeLongOrNull(cmand)
  val nameErr = when {
    !submitted -> null
    cname.trim().length < 2 -> if (isId) "Nama koperasi minimal 2 karakter." else "Cooperative name must be at least 2 characters."
    duplicateName -> if (isId) "Koperasi dengan nama tersebut sudah ada." else "A cooperative with this name already exists."
    else -> null
  }
  val phoneErr = if (submitted && !phoneValid) {
    if (isId) "Nomor telepon harus 7–16 digit." else "Phone must contain 7–16 valid digits."
  } else null
  val savingsErr = if (submitted && (prinParsed == null || mandParsed == null)) {
    if (isId) "Nominal Simpanan Pokok & Wajib harus angka >= 0." else "Principal & Mandatory amounts must be numbers >= 0."
  } else null
  val allValid = nameErr == null && cname.trim().length >= 2 && !duplicateName && phoneValid && prinParsed != null && mandParsed != null

  CoopModalSheet(
    title = s.createNewCoopLabel,
    subtitle = if (isId) "Otomatis menyiapkan Bagan Akun & 8 unit usaha standar" else "Auto-provisions Chart of Accounts & 8 standard units",
    onDismiss = onDismiss,
    footer = {
      CoopPillButton(
        text = if (isId) "Buat Koperasi" else "Create Cooperative",
        onClick = {
          submitted = true
          if (allValid) {
            onCreate(cname.trim(), clegal.trim(), caddr.trim(), cphone.trim(), prinParsed!!, mandParsed!!)
            onDismiss()
          }
        },
        modifier = Modifier.fillMaxWidth(),
      )
    },
  ) {
    OutlinedTextField(
      value = cname,
      onValueChange = { cname = it },
      label = { Text(if (isId) "Nama Koperasi *" else "Cooperative Name *") },
      isError = nameErr != null,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    InlineErrorText(nameErr)
    OutlinedTextField(
      value = clegal,
      onValueChange = { clegal = it },
      label = { Text(if (isId) "Nomor Badan Hukum" else "Legal No.") },
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = caddr,
      onValueChange = { caddr = it },
      label = { Text(if (isId) "Alamat" else "Address") },
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = cphone,
      onValueChange = { cphone = it },
      label = { Text(if (isId) "Telepon" else "Phone") },
      isError = phoneErr != null,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    InlineErrorText(phoneErr)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = cprin,
        onValueChange = { cprin = it },
        label = { Text(if (isId) "Simp. Pokok (Rp)" else "Principal (Rp)") },
        isError = submitted && prinParsed == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = Modifier.weight(1f),
        singleLine = true,
      )
      OutlinedTextField(
        value = cmand,
        onValueChange = { cmand = it },
        label = { Text(if (isId) "Simp. Wajib (Rp)" else "Mandatory (Rp)") },
        isError = submitted && mandParsed == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.weight(1f),
        singleLine = true,
      )
    }
    InlineErrorText(savingsErr)
  }
}
