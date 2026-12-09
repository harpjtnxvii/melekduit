package com.example.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.CoopRole
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.BudgetingScreen
import com.example.ui.screens.ChartOfAccountsScreen
import com.example.ui.screens.CoopSetupScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinancialReportsScreen
import com.example.ui.screens.FixedAssetsScreen
import com.example.ui.screens.GeneralJournalScreen
import com.example.ui.screens.GeneralLedgerScreen
import com.example.ui.screens.ImportExportAuditScreen
import com.example.ui.screens.MembersLoansScreen
import com.example.ui.screens.RatChecklistScreen
import com.example.ui.screens.ReconciliationScreen
import com.example.ui.screens.ShuDistributionScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.TrialBalanceScreen
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.CoopStrings
import com.example.ui.theme.LocalCoopStrings
import com.example.ui.theme.LocalHighContrast
import kotlinx.coroutines.launch

enum class WorkflowStage(val title: String) {
  PREPARATION("1. Preparation"),
  RECORDING("2. Recording"),
  RECONCILIATION("3. Reconciliation"),
  REPORTING("4. Reporting"),
  ANALYSIS("5. Analysis"),
  FINALIZATION("6. Finalization");

  fun localizedTitle(s: CoopStrings): String = when (this) {
    PREPARATION -> s.stagePreparation
    RECORDING -> s.stageRecording
    RECONCILIATION -> s.stageReconciliation
    REPORTING -> s.stageReporting
    ANALYSIS -> s.stageAnalysis
    FINALIZATION -> s.stageFinalization
  }
}

enum class CoopRoute(
  val route: String,
  val label: String,
  val stage: WorkflowStage,
  val icon: ImageVector,
  val showInSidebar: Boolean = true,
) {
  DASHBOARD("dashboard", "01. Dashboard", WorkflowStage.PREPARATION, CoopIcons.Dashboard),
  COOP_SETUP("coop_setup", "02. Coop Setup & RBAC", WorkflowStage.PREPARATION, CoopIcons.Setup),
  COA("chart_of_accounts", "03. Chart of Accounts", WorkflowStage.PREPARATION, CoopIcons.CoaHierarchy),
  MEMBERS_LOANS("members_loans", "04. Members & Loans", WorkflowStage.PREPARATION, CoopIcons.Members),
  BUDGETING("budgeting", "05. Budgeting & RAPB", WorkflowStage.PREPARATION, CoopIcons.Budgeting),
  TRANSACTIONS("transactions", "06. Transactions", WorkflowStage.RECORDING, CoopIcons.Transaction),
  GENERAL_JOURNAL("general_journal", "07. General Journal", WorkflowStage.RECORDING, CoopIcons.Journal),
  GENERAL_LEDGER("general_ledger", "08. General Ledger", WorkflowStage.RECONCILIATION, CoopIcons.LedgerBook),
  TRIAL_BALANCE("trial_balance", "09. Trial Balance", WorkflowStage.RECONCILIATION, CoopIcons.TrialBalance),
  RECONCILIATION("reconciliation", "10. Reconciliation", WorkflowStage.RECONCILIATION, CoopIcons.Reconciliation),
  FIXED_ASSETS("fixed_assets", "11. Fixed Assets", WorkflowStage.RECONCILIATION, CoopIcons.FixedAssets),
  FINANCIAL_REPORTS("financial_reports", "12. 5 Statements & CALK", WorkflowStage.REPORTING, CoopIcons.Statements),
  SHU_DISTRIBUTION("shu_distribution", "13. SHU Distribution", WorkflowStage.ANALYSIS, CoopIcons.ShuPie),
  ANALYSIS("analysis", "14. Ratios & Diagnosis", WorkflowStage.ANALYSIS, CoopIcons.Analytics),
  RAT_CHECKLIST("rat_checklist", "15. RAT & Calendar", WorkflowStage.FINALIZATION, CoopIcons.RatChecklist),
  IMPORT_EXPORT("import_export", "16. Import & Export", WorkflowStage.FINALIZATION, CoopIcons.ImportExport),
  // Consolidated into ImportExportAuditScreen Tab 2 to eliminate duplicate sidebar entry
  AUDIT_LOG("audit_log", "Audit Log", WorkflowStage.FINALIZATION, CoopIcons.AuditHistory, showInSidebar = false);

  fun localizedLabel(s: CoopStrings): String = when (this) {
    DASHBOARD -> s.routeDashboard
    COOP_SETUP -> s.routeSetup
    COA -> s.routeCoa
    MEMBERS_LOANS -> s.routeMembersLoans
    BUDGETING -> s.routeBudgeting
    TRANSACTIONS -> s.routeTransactions
    GENERAL_JOURNAL -> s.routeJournal
    GENERAL_LEDGER -> s.routeLedger
    TRIAL_BALANCE -> s.routeTrialBalance
    RECONCILIATION -> s.routeReconciliation
    FIXED_ASSETS -> s.routeFixedAssets
    FINANCIAL_REPORTS -> s.routeFinancialReports
    SHU_DISTRIBUTION -> s.routeShuDistribution
    ANALYSIS -> s.routeAnalysis
    RAT_CHECKLIST -> s.routeRatChecklist
    IMPORT_EXPORT -> s.routeImportExport
    AUDIT_LOG -> s.routeAuditLog
  }

  companion object {
    fun fromRoute(route: String?): CoopRoute = entries.firstOrNull { it.route == route } ?: DASHBOARD
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoopAppShell(
  data: CoopWorkspaceData,
  viewModel: CoopViewModel,
  isDarkTheme: Boolean,
  isHighContrast: Boolean = false,
  appLanguage: AppLanguage = AppLanguage.EN,
  isBusy: Boolean,
) {
  val s = LocalCoopStrings.current
  val highContrast = LocalHighContrast.current
  val navController = rememberNavController()
  val backStack by navController.currentBackStackEntryAsState()
  val currentRoute = CoopRoute.fromRoute(backStack?.destination?.route)
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var showFilterDialog by remember { mutableStateOf(false) }
  var showDisplayDialog by remember { mutableStateOf(false) }
  var showCoopMenu by remember { mutableStateOf(false) }
  var showNewCoopDialog by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    viewModel.messages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  fun navigateTo(route: CoopRoute) {
    navController.navigate(route.route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
    scope.launch { drawerState.close() }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isWideScreen = maxWidth >= 600.dp

    val scaffoldContent: @Composable () -> Unit = {
      val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
      Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
          Column {
            TopAppBar(
              scrollBehavior = scrollBehavior,
              colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
              ),
              navigationIcon = {
                if (!isWideScreen) {
                  IconButton(onClick = { scope.launch { drawerState.open() } }, modifier = Modifier.testTag("open_drawer_button")) {
                    Icon(CoopIcons.MenuHamburger, contentDescription = s.openMenuDesc)
                  }
                }
              },
              title = {
                Column {
                  Text(
                    text = currentRoute.localizedLabel(s),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${data.activeCoop?.name ?: ""} • ${data.currentRole.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              },
              actions = {
                // Quick Display / Language / Contrast Pill
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(999.dp),
                  border = BorderStroke(
                    if (highContrast) 1.5.dp else 1.dp,
                    if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
                  ),
                  modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { showDisplayDialog = true }
                    .testTag("display_settings_button"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(CoopIcons.Globe, contentDescription = s.displaySettingsTitle, modifier = Modifier.size(14.dp))
                    Text(
                      text = appLanguage.shortBadge,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
                IconButton(onClick = { showFilterDialog = true }, modifier = Modifier.testTag("period_unit_filter_button")) {
                  if (data.selectedUnitId.isNotBlank() || data.activePeriod?.status == "CLOSED") {
                    BadgedBox(badge = { Badge() }) {
                      Icon(CoopIcons.FilterSliders, contentDescription = s.filterScopeDesc)
                    }
                  } else {
                    Icon(CoopIcons.FilterSliders, contentDescription = s.filterScopeDesc)
                  }
                }
                IconButton(onClick = { viewModel.toggleDarkTheme() }, modifier = Modifier.testTag("toggle_theme_button")) {
                  Icon(if (isDarkTheme) CoopIcons.Sun else CoopIcons.Moon, contentDescription = s.themeModeLabel)
                }
                Box {
                  IconButton(onClick = { showCoopMenu = true }, modifier = Modifier.testTag("coop_account_menu_button")) {
                    Icon(CoopIcons.Cooperative, contentDescription = s.switchCoopRoleDesc)
                  }
                  DropdownMenu(expanded = showCoopMenu, onDismissRequest = { showCoopMenu = false }) {
                    data.cooperatives.forEach { coop ->
                      val isCurrent = coop.id == data.activeCoop?.id
                      DropdownMenuItem(
                        text = { Text(coop.name, fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal) },
                        trailingIcon = if (isCurrent) {
                          { Icon(Icons.Filled.Check, contentDescription = s.activeLabel, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp)) }
                        } else null,
                        onClick = {
                          showCoopMenu = false
                          viewModel.switchCooperative(coop.id)
                        },
                      )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                      text = { Text(s.createNewCoopLabel) },
                      leadingIcon = { Icon(Icons.Filled.AddBusiness, contentDescription = null) },
                      onClick = { showCoopMenu = false; showNewCoopDialog = true },
                    )
                    HorizontalDivider()
                    CoopRole.entries.forEach { role ->
                      val activeRole = data.currentRole == role
                      DropdownMenuItem(
                        text = { Text("${role.label}", fontWeight = if (activeRole) FontWeight.SemiBold else FontWeight.Normal) },
                        leadingIcon = { Icon(CoopIcons.UserSwitch, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (activeRole) {
                          { Icon(Icons.Filled.Check, contentDescription = role.label, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)) }
                        } else null,
                        onClick = {
                          showCoopMenu = false
                          viewModel.switchActiveRole(role)
                        },
                      )
                    }
                  }
                }
              },
            )
            HorizontalDivider(
              thickness = if (highContrast) 1.5.dp else 0.75.dp,
              color = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
            )
          }
        },
        bottomBar = {
          if (!isWideScreen) {
            val primaryRoutes = listOf(
              CoopRoute.DASHBOARD,
              CoopRoute.TRANSACTIONS,
              CoopRoute.MEMBERS_LOANS,
              CoopRoute.FINANCIAL_REPORTS,
              CoopRoute.RAT_CHECKLIST,
            )
            Column {
              HorizontalDivider(
                thickness = if (highContrast) 1.5.dp else 0.75.dp,
                color = if (highContrast) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
              )
              NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
              ) {
                primaryRoutes.forEach { r ->
                  val shortTitle = when (r) {
                    CoopRoute.DASHBOARD -> s.navHome
                    CoopRoute.TRANSACTIONS -> s.navTx
                    CoopRoute.MEMBERS_LOANS -> s.navMembers
                    CoopRoute.FINANCIAL_REPORTS -> s.navReports
                    CoopRoute.RAT_CHECKLIST -> s.navRat
                    else -> r.localizedLabel(s)
                  }
                  NavigationBarItem(
                    selected = currentRoute == r,
                    onClick = { navigateTo(r) },
                    icon = { Icon(r.icon, contentDescription = r.localizedLabel(s), modifier = Modifier.size(21.dp)) },
                    label = { Text(shortTitle, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                      selectedIconColor = MaterialTheme.colorScheme.primary,
                      selectedTextColor = MaterialTheme.colorScheme.primary,
                      indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                  )
                }
              }
            }
          }
        },
      ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
          ) {
            NavHost(
              navController = navController,
              startDestination = CoopRoute.DASHBOARD.route,
              enterTransition = { fadeIn(animationSpec = tween(180)) },
              exitTransition = { fadeOut(animationSpec = tween(180)) },
              modifier = Modifier.fillMaxSize().widthIn(max = 960.dp),
            ) {
            composable(CoopRoute.DASHBOARD.route) { DashboardScreen(data = data, onNavigate = ::navigateTo) }
            composable(CoopRoute.COOP_SETUP.route) { CoopSetupScreen(data, viewModel) }
            composable(CoopRoute.COA.route) { ChartOfAccountsScreen(data, viewModel) }
            composable(CoopRoute.MEMBERS_LOANS.route) { MembersLoansScreen(data, viewModel) }
            composable(CoopRoute.BUDGETING.route) { BudgetingScreen(data, viewModel) }
            composable(CoopRoute.TRANSACTIONS.route) { TransactionsScreen(data, viewModel) }
            composable(CoopRoute.GENERAL_JOURNAL.route) { GeneralJournalScreen(data, viewModel) }
            composable(CoopRoute.GENERAL_LEDGER.route) { GeneralLedgerScreen(data, viewModel) }
            composable(CoopRoute.TRIAL_BALANCE.route) { TrialBalanceScreen(data) }
            composable(CoopRoute.RECONCILIATION.route) { ReconciliationScreen(data, viewModel) }
            composable(CoopRoute.FIXED_ASSETS.route) { FixedAssetsScreen(data, viewModel) }
            composable(CoopRoute.FINANCIAL_REPORTS.route) { FinancialReportsScreen(data, viewModel) }
            composable(CoopRoute.SHU_DISTRIBUTION.route) { ShuDistributionScreen(data, viewModel) }
            composable(CoopRoute.ANALYSIS.route) { AnalysisScreen(data) }
            composable(CoopRoute.RAT_CHECKLIST.route) { RatChecklistScreen(data, viewModel) }
            composable(CoopRoute.IMPORT_EXPORT.route) { ImportExportAuditScreen(data, viewModel, showAuditInitially = false) }
            composable(CoopRoute.AUDIT_LOG.route) { ImportExportAuditScreen(data, viewModel, showAuditInitially = true) }
            }
          }
        }
      }
    }

    val activePeriodLabel = data.activePeriod?.name ?: s.allPeriodsLabel
    val activeUnitLabel = if (data.selectedUnitId.isBlank()) s.consolidatedLabel
    else data.businessUnits.firstOrNull { it.id == data.selectedUnitId }?.code ?: "Unit"
    val isPeriodOpen = data.activePeriod?.status != "CLOSED"

    if (isWideScreen) {
      Row(modifier = Modifier.fillMaxSize()) {
        StageSidebarContent(
          currentRoute = currentRoute,
          coopName = data.activeCoop?.name ?: "Melek Duit Koperasi",
          periodLabel = activePeriodLabel,
          unitLabel = activeUnitLabel,
          isPeriodOpen = isPeriodOpen,
          onNavigate = ::navigateTo,
          onOpenDisplaySettings = { showDisplayDialog = true },
          modifier = Modifier.width(276.dp).fillMaxHeight(),
        )
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          scaffoldContent()
        }
      }
    } else {
      ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
          ModalDrawerSheet(
            modifier = Modifier.width(300.dp),
            windowInsets = WindowInsets(0, 0, 0, 0),
          ) {
            StageSidebarContent(
              currentRoute = currentRoute,
              coopName = data.activeCoop?.name ?: "Melek Duit Koperasi",
              periodLabel = activePeriodLabel,
              unitLabel = activeUnitLabel,
              isPeriodOpen = isPeriodOpen,
              onNavigate = ::navigateTo,
              onOpenDisplaySettings = {
                scope.launch { drawerState.close() }
                showDisplayDialog = true
              },
              modifier = Modifier.fillMaxSize(),
            )
          }
        },
        content = scaffoldContent,
      )
    }
  }

  if (showDisplayDialog) {
    AppearanceSettingsSheet(
      currentLanguage = appLanguage,
      isDarkTheme = isDarkTheme,
      isHighContrast = isHighContrast,
      onSelectLanguage = { viewModel.setAppLanguage(it) },
      onSelectDarkTheme = { viewModel.setDarkTheme(it) },
      onSelectHighContrast = { viewModel.setHighContrast(it) },
      onDismiss = { showDisplayDialog = false },
    )
  }

  if (showFilterDialog) {
    PeriodUnitFilterSheet(data = data, viewModel = viewModel, onDismiss = { showFilterDialog = false })
  }

  if (showNewCoopDialog) {
    CreateCoopSheet(
      existingNames = data.cooperatives.map { it.name },
      onCreate = { cname, clegal, caddr, cphone, p, m -> viewModel.createCooperative(cname, clegal, caddr, cphone, p, m) },
      onDismiss = { showNewCoopDialog = false },
    )
  }
}
