package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.UiState
import com.example.data.repo.CoopRepository
import com.example.ui.CoopAppShell
import com.example.ui.CoopViewModel
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.MelekDuitTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      var retryTick by remember { mutableIntStateOf(0) }

      key(retryTick) {
        val repo = remember(retryTick) { CoopRepository(context) }
        val coopViewModel: CoopViewModel = viewModel(
          key = "local_coop_$retryTick",
          factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
              CoopViewModel(repo = repo) as T
          },
        )
        val workspaceState by coopViewModel.workspaceState.collectAsStateWithLifecycle()
        val isDarkTheme by coopViewModel.darkTheme.collectAsStateWithLifecycle()
        val isHighContrast by coopViewModel.highContrast.collectAsStateWithLifecycle()
        val appLanguage by coopViewModel.appLanguage.collectAsStateWithLifecycle()
        val isBusy by coopViewModel.isBusy.collectAsStateWithLifecycle()

        MelekDuitTheme(
          darkTheme = isDarkTheme,
          highContrast = isHighContrast,
          language = appLanguage,
        ) {
          when (val state = workspaceState) {
            UiState.Loading -> PreparingWorkspaceView()
            is UiState.Error -> ErrorWorkspaceView(
              message = state.message,
              onRetry = { retryTick++ },
            )
            is UiState.Success -> {
              val data = state.data
              if (data.activeCoop == null) {
                PreparingWorkspaceView()
              } else {
                CoopAppShell(
                  data = data,
                  viewModel = coopViewModel,
                  isDarkTheme = isDarkTheme,
                  isHighContrast = isHighContrast,
                  appLanguage = appLanguage,
                  isBusy = isBusy,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PreparingWorkspaceView() {
  val s = com.example.ui.theme.LocalCoopStrings.current
  Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(
              imageVector = CoopIcons.Cooperative,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(12.dp).size(28.dp),
            )
          }
          CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
          Text(
            text = s.loadingWorkspaceTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
          )
          Text(
            text = s.loadingWorkspaceSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

@Composable
private fun ErrorWorkspaceView(
  message: String,
  onRetry: () -> Unit,
) {
  val s = com.example.ui.theme.LocalCoopStrings.current
  Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = s.storageIssueTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
          )
          Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(4.dp))
          Button(
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("workspace_retry_button"),
          ) {
            Icon(CoopIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(" ${s.retryLabel}")
          }
        }
      }
    }
  }
}
