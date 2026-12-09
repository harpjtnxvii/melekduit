package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * UI/UX-inspired minimalist geometric icon set (24dp grid, 1.8f rounded stroke).
 */
object CoopIcons {
  private val strokeColor = SolidColor(Color.Black)

  private fun strokeIcon(
    name: String,
    strokeWidth: Float = 1.85f,
    block: PathBuilder.() -> Unit,
  ): ImageVector =
    ImageVector.Builder(
      name = name,
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        fill = null,
        stroke = strokeColor,
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathFillType = PathFillType.NonZero,
        pathBuilder = block,
      )
    }.build()

  val Dashboard: ImageVector by lazy {
    strokeIcon("CoopDashboard") {
      // Top-left rounded rect
      moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 11f); lineTo(4f, 11f); close()
      // Top-right card
      moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 8f); lineTo(14f, 8f); close()
      // Bottom-left card
      moveTo(4f, 15f); lineTo(10f, 15f); lineTo(10f, 20f); lineTo(4f, 20f); close()
      // Bottom-right card
      moveTo(14f, 12f); lineTo(20f, 12f); lineTo(20f, 20f); lineTo(14f, 20f); close()
    }
  }

  val Setup: ImageVector by lazy {
    strokeIcon("CoopSetup") {
      moveTo(4f, 7f); lineTo(20f, 7f)
      moveTo(4f, 12f); lineTo(20f, 12f)
      moveTo(4f, 17f); lineTo(20f, 17f)
      moveTo(9f, 5f); lineTo(9f, 9f)
      moveTo(15f, 10f); lineTo(15f, 14f)
      moveTo(11f, 15f); lineTo(11f, 19f)
    }
  }

  val CoaHierarchy: ImageVector by lazy {
    strokeIcon("CoopCoaHierarchy") {
      moveTo(6f, 4f); lineTo(6f, 16f)
      moveTo(6f, 8f); lineTo(13f, 8f)
      moveTo(6f, 16f); lineTo(13f, 16f)
      moveTo(13f, 6f); lineTo(20f, 6f); lineTo(20f, 10f); lineTo(13f, 10f); close()
      moveTo(13f, 14f); lineTo(20f, 14f); lineTo(20f, 18f); lineTo(13f, 18f); close()
    }
  }

  val Members: ImageVector by lazy {
    strokeIcon("CoopMembers") {
      // Primary head
      moveTo(12f, 7f)
      curveTo(12f, 8.9f, 10.5f, 10.4f, 8.6f, 10.4f)
      curveTo(6.7f, 10.4f, 5.2f, 8.9f, 5.2f, 7f)
      curveTo(5.2f, 5.1f, 6.7f, 3.6f, 8.6f, 3.6f)
      curveTo(10.5f, 3.6f, 12f, 5.1f, 12f, 7f)
      // Primary shoulder arc
      moveTo(3f, 20f)
      curveTo(3f, 16.2f, 5.5f, 14f, 8.6f, 14f)
      curveTo(11.7f, 14f, 14.2f, 16.2f, 14.2f, 20f)
      // Secondary head & shoulder
      moveTo(16f, 5f)
      curveTo(17.7f, 5f, 19f, 6.3f, 19f, 8f)
      curveTo(19f, 9.7f, 17.7f, 11f, 16f, 11f)
      moveTo(17.5f, 14.4f)
      curveTo(19.7f, 15.1f, 21f, 17f, 21f, 20f)
    }
  }

  val Budgeting: ImageVector by lazy {
    strokeIcon("CoopBudgeting") {
      // Target outer circle
      moveTo(21f, 12f)
      curveTo(21f, 17f, 17f, 21f, 12f, 21f)
      curveTo(7f, 21f, 3f, 17f, 3f, 12f)
      curveTo(3f, 7f, 7f, 3f, 12f, 3f)
      curveTo(17f, 3f, 21f, 7f, 21f, 12f)
      // Inner target circle
      moveTo(16.2f, 12f)
      curveTo(16.2f, 14.3f, 14.3f, 16.2f, 12f, 16.2f)
      curveTo(9.7f, 16.2f, 7.8f, 14.3f, 7.8f, 12f)
      curveTo(7.8f, 9.7f, 9.7f, 7.8f, 12f, 7.8f)
      curveTo(14.3f, 7.8f, 16.2f, 9.7f, 16.2f, 12f)
      // Center dot
      moveTo(12f, 11.7f); lineTo(12f, 12.3f)
    }
  }

  val Transaction: ImageVector by lazy {
    strokeIcon("CoopTransaction") {
      moveTo(7f, 7f); lineTo(19f, 7f)
      moveTo(15f, 3.5f); lineTo(19f, 7f); lineTo(15f, 10.5f)
      moveTo(17f, 17f); lineTo(5f, 17f)
      moveTo(9f, 13.5f); lineTo(5f, 17f); lineTo(9f, 20.5f)
    }
  }

  val Journal: ImageVector by lazy {
    strokeIcon("CoopJournal") {
      moveTo(6f, 3f); lineTo(15f, 3f); lineTo(19f, 7f); lineTo(19f, 21f); lineTo(6f, 21f); close()
      moveTo(14f, 3f); lineTo(14f, 8f); lineTo(19f, 8f)
      moveTo(9f, 12f); lineTo(15.5f, 12f)
      moveTo(9f, 16f); lineTo(13.5f, 16f)
    }
  }

  val LedgerBook: ImageVector by lazy {
    strokeIcon("CoopLedgerBook") {
      moveTo(3f, 5f); lineTo(10f, 5f)
      curveTo(11.1f, 5f, 12f, 5.9f, 12f, 7f)
      lineTo(12f, 20f)
      curveTo(12f, 18.9f, 11.1f, 18f, 10f, 18f)
      lineTo(3f, 18f); close()
      moveTo(21f, 5f); lineTo(14f, 5f)
      curveTo(12.9f, 5f, 12f, 5.9f, 12f, 7f)
      lineTo(12f, 20f)
      curveTo(12f, 18.9f, 12.9f, 18f, 14f, 18f)
      lineTo(21f, 18f); close()
    }
  }

  val TrialBalance: ImageVector by lazy {
    strokeIcon("CoopTrialBalance") {
      moveTo(12f, 3f); lineTo(12f, 20f)
      moveTo(7f, 20f); lineTo(17f, 20f)
      moveTo(5f, 7f); lineTo(19f, 7f)
      moveTo(5f, 7f); lineTo(3f, 13f); lineTo(7f, 13f); close()
      moveTo(19f, 7f); lineTo(17f, 13f); lineTo(21f, 13f); close()
    }
  }

  val Reconciliation: ImageVector by lazy {
    strokeIcon("CoopReconciliation") {
      moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11.5f)
      curveTo(19f, 16.2f, 16f, 19.6f, 12f, 21f)
      curveTo(8f, 19.6f, 5f, 16.2f, 5f, 11.5f)
      lineTo(5f, 6f); close()
      moveTo(9f, 12f); lineTo(11.2f, 14.2f); lineTo(15.5f, 9.8f)
    }
  }

  val FixedAssets: ImageVector by lazy {
    strokeIcon("CoopFixedAssets") {
      moveTo(4f, 20f); lineTo(20f, 20f)
      moveTo(6f, 20f); lineTo(6f, 5f); lineTo(14f, 5f); lineTo(14f, 20f)
      moveTo(14f, 10f); lineTo(18f, 10f); lineTo(18f, 20f)
      moveTo(9f, 9f); lineTo(11f, 9f)
      moveTo(9f, 13f); lineTo(11f, 13f)
    }
  }

  val Statements: ImageVector by lazy {
    strokeIcon("CoopStatements") {
      moveTo(5f, 3f); lineTo(19f, 3f); lineTo(19f, 21f); lineTo(5f, 21f); close()
      moveTo(8.5f, 17f); lineTo(8.5f, 13f)
      moveTo(12f, 17f); lineTo(12f, 9f)
      moveTo(15.5f, 17f); lineTo(15.5f, 11.5f)
    }
  }

  val ShuPie: ImageVector by lazy {
    strokeIcon("CoopShuPie") {
      moveTo(20.5f, 13f)
      curveTo(19.9f, 17.5f, 16f, 21f, 11.3f, 21f)
      curveTo(6.2f, 21f, 2.5f, 17f, 2.5f, 12f)
      curveTo(2.5f, 7.2f, 6.1f, 3.3f, 10.8f, 3f)
      lineTo(10.8f, 12f); lineTo(20.5f, 13f)
      moveTo(14f, 3.4f)
      curveTo(17.3f, 4.3f, 19.7f, 6.7f, 20.6f, 10f)
      lineTo(14f, 10f); close()
    }
  }

  val Analytics: ImageVector by lazy {
    strokeIcon("CoopAnalytics") {
      moveTo(3f, 12f); lineTo(7.2f, 12f); lineTo(9.8f, 5.5f); lineTo(14.2f, 18.5f); lineTo(16.8f, 12f); lineTo(21f, 12f)
    }
  }

  val RatChecklist: ImageVector by lazy {
    strokeIcon("CoopRatChecklist") {
      moveTo(4f, 7f); lineTo(5.8f, 8.8f); lineTo(9f, 5.5f)
      moveTo(12f, 7f); lineTo(20f, 7f)
      moveTo(4f, 12.5f); lineTo(5.8f, 14.3f); lineTo(9f, 11f)
      moveTo(12f, 12.5f); lineTo(20f, 12.5f)
      moveTo(4f, 18f); lineTo(5.8f, 19.8f); lineTo(9f, 16.5f)
      moveTo(12f, 18f); lineTo(20f, 18f)
    }
  }

  val ImportExport: ImageVector by lazy {
    strokeIcon("CoopImportExport") {
      moveTo(7.5f, 4f); lineTo(7.5f, 16f)
      moveTo(4f, 7.5f); lineTo(7.5f, 4f); lineTo(11f, 7.5f)
      moveTo(16.5f, 20f); lineTo(16.5f, 8f)
      moveTo(13f, 16.5f); lineTo(16.5f, 20f); lineTo(20f, 16.5f)
    }
  }

  val AuditHistory: ImageVector by lazy {
    strokeIcon("CoopAuditHistory") {
      moveTo(3.5f, 12f)
      curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
      curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
      curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
      curveTo(8.8f, 20.5f, 6f, 18.7f, 4.6f, 16f)
      moveTo(3.5f, 7f); lineTo(3.5f, 12f); lineTo(8.2f, 12f)
      moveTo(12f, 7.5f); lineTo(12f, 12.2f); lineTo(15.2f, 14f)
    }
  }

  val Cooperative: ImageVector by lazy {
    strokeIcon("CoopInstitution") {
      moveTo(3f, 9f); lineTo(12f, 4f); lineTo(21f, 9f); close()
      moveTo(5.5f, 9f); lineTo(5.5f, 18f)
      moveTo(10f, 9f); lineTo(10f, 18f)
      moveTo(14f, 9f); lineTo(14f, 18f)
      moveTo(18.5f, 9f); lineTo(18.5f, 18f)
      moveTo(3f, 20f); lineTo(21f, 20f)
    }
  }

  val Wallet: ImageVector by lazy {
    strokeIcon("CoopWallet") {
      moveTo(3f, 6f); lineTo(19f, 6f); lineTo(19f, 9f); lineTo(21f, 9f); lineTo(21f, 15f); lineTo(19f, 15f); lineTo(19f, 19f); lineTo(3f, 19f); close()
      moveTo(15f, 11.8f); lineTo(15.5f, 12.2f)
    }
  }

  val TrendingUp: ImageVector by lazy {
    strokeIcon("CoopTrendingUp") {
      moveTo(3f, 17f); lineTo(9.5f, 10.5f); lineTo(13.5f, 14.5f); lineTo(21f, 7f)
      moveTo(15.5f, 7f); lineTo(21f, 7f); lineTo(21f, 12.5f)
    }
  }

  val FilterSliders: ImageVector by lazy {
    strokeIcon("CoopFilterSliders") {
      moveTo(4f, 6f); lineTo(20f, 6f); lineTo(14f, 13f); lineTo(14f, 19f); lineTo(10f, 17f); lineTo(10f, 13f); close()
    }
  }

  val MenuHamburger: ImageVector by lazy {
    strokeIcon("CoopMenu") {
      moveTo(4f, 7f); lineTo(20f, 7f)
      moveTo(4f, 12f); lineTo(16f, 12f)
      moveTo(4f, 17f); lineTo(20f, 17f)
    }
  }

  val Sun: ImageVector by lazy {
    strokeIcon("CoopSun") {
      moveTo(16f, 12f)
      curveTo(16f, 14.2f, 14.2f, 16f, 12f, 16f)
      curveTo(9.8f, 16f, 8f, 14.2f, 8f, 12f)
      curveTo(8f, 9.8f, 9.8f, 8f, 12f, 8f)
      curveTo(14.2f, 8f, 16f, 9.8f, 16f, 12f)
      moveTo(12f, 2.5f); lineTo(12f, 4.5f)
      moveTo(12f, 19.5f); lineTo(12f, 21.5f)
      moveTo(2.5f, 12f); lineTo(4.5f, 12f)
      moveTo(19.5f, 12f); lineTo(21.5f, 12f)
      moveTo(5.3f, 5.3f); lineTo(6.7f, 6.7f)
      moveTo(17.3f, 17.3f); lineTo(18.7f, 18.7f)
      moveTo(18.7f, 5.3f); lineTo(17.3f, 6.7f)
      moveTo(6.7f, 17.3f); lineTo(5.3f, 18.7f)
    }
  }

  val Moon: ImageVector by lazy {
    strokeIcon("CoopMoon") {
      moveTo(20f, 14.5f)
      curveTo(18.8f, 18.2f, 15.2f, 20.8f, 11.2f, 20.5f)
      curveTo(6.6f, 20.1f, 3.2f, 16f, 3.6f, 11.4f)
      curveTo(3.9f, 7.6f, 6.6f, 4.6f, 10.2f, 3.8f)
      curveTo(8.9f, 7.5f, 10.7f, 11.7f, 14.3f, 13.4f)
      curveTo(16.2f, 14.3f, 18.2f, 14.6f, 20f, 14.5f); close()
    }
  }

  val Refresh: ImageVector by lazy {
    strokeIcon("CoopRefresh") {
      moveTo(20f, 11f)
      curveTo(19.4f, 6.8f, 15.6f, 3.8f, 11.4f, 4.2f)
      curveTo(7.4f, 4.6f, 4.3f, 8f, 4.3f, 12f)
      curveTo(4.3f, 16.4f, 7.9f, 20f, 12.3f, 20f)
      curveTo(15.4f, 20f, 18.1f, 18.2f, 19.4f, 15.5f)
      moveTo(16f, 11f); lineTo(20.2f, 11f); lineTo(20.2f, 6.8f)
    }
  }

  val CheckBadge: ImageVector by lazy {
    strokeIcon("CoopCheckBadge") {
      moveTo(20.5f, 12f)
      curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
      curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
      curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
      curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
      moveTo(8.5f, 12.2f); lineTo(10.8f, 14.5f); lineTo(15.6f, 9.6f)
    }
  }

  val AlertTriangle: ImageVector by lazy {
    strokeIcon("CoopAlertTriangle") {
      moveTo(12f, 3.5f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
      moveTo(12f, 9.5f); lineTo(12f, 13.5f)
      moveTo(12f, 16.5f); lineTo(12f, 16.8f)
    }
  }

  val DatabaseVault: ImageVector by lazy {
    strokeIcon("CoopDatabaseVault") {
      moveTo(4f, 6.5f)
      curveTo(4f, 4.8f, 7.6f, 3.5f, 12f, 3.5f)
      curveTo(16.4f, 3.5f, 20f, 4.8f, 20f, 6.5f)
      curveTo(20f, 8.2f, 16.4f, 9.5f, 12f, 9.5f)
      curveTo(7.6f, 9.5f, 4f, 8.2f, 4f, 6.5f)
      moveTo(4f, 6.5f); lineTo(4f, 17.5f)
      curveTo(4f, 19.2f, 7.6f, 20.5f, 12f, 20.5f)
      curveTo(16.4f, 20.5f, 20f, 19.2f, 20f, 17.5f)
      lineTo(20f, 6.5f)
      moveTo(4f, 12f)
      curveTo(4f, 13.7f, 7.6f, 15f, 12f, 15f)
      curveTo(16.4f, 15f, 20f, 13.7f, 20f, 12f)
    }
  }

  val UserSwitch: ImageVector by lazy {
    strokeIcon("CoopUserSwitch") {
      moveTo(12f, 8f)
      curveTo(12f, 9.9f, 10.4f, 11.5f, 8.5f, 11.5f)
      curveTo(6.6f, 11.5f, 5f, 9.9f, 5f, 8f)
      curveTo(5f, 6.1f, 6.6f, 4.5f, 8.5f, 4.5f)
      curveTo(10.4f, 4.5f, 12f, 6.1f, 12f, 8f)
      moveTo(3f, 19.5f)
      curveTo(3f, 16.2f, 5.5f, 14f, 8.5f, 14f)
      curveTo(10.3f, 14f, 11.9f, 14.8f, 13f, 16f)
      moveTo(15f, 9f); lineTo(20f, 9f)
      moveTo(17.8f, 6.8f); lineTo(20f, 9f); lineTo(17.8f, 11.2f)
      moveTo(20f, 15f); lineTo(15f, 15f)
      moveTo(17.2f, 12.8f); lineTo(15f, 15f); lineTo(17.2f, 17.2f)
    }
  }

  val Globe: ImageVector by lazy {
    strokeIcon("CoopGlobe") {
      moveTo(21f, 12f)
      curveTo(21f, 17f, 17f, 21f, 12f, 21f)
      curveTo(7f, 21f, 3f, 17f, 3f, 12f)
      curveTo(3f, 7f, 7f, 3f, 12f, 3f)
      curveTo(17f, 3f, 21f, 7f, 21f, 12f)
      moveTo(3.5f, 12f); lineTo(20.5f, 12f)
      moveTo(12f, 3f)
      curveTo(14.8f, 6f, 14.8f, 18f, 12f, 21f)
      moveTo(12f, 3f)
      curveTo(9.2f, 6f, 9.2f, 18f, 12f, 21f)
    }
  }

  val ContrastMode: ImageVector by lazy {
    strokeIcon("CoopContrast") {
      moveTo(21f, 12f)
      curveTo(21f, 17f, 17f, 21f, 12f, 21f)
      curveTo(7f, 21f, 3f, 17f, 3f, 12f)
      curveTo(3f, 7f, 7f, 3f, 12f, 3f)
      curveTo(17f, 3f, 21f, 7f, 21f, 12f)
      moveTo(12f, 3.5f); lineTo(12f, 20.5f)
      moveTo(12f, 7f); lineTo(17f, 12f); lineTo(12f, 17f)
    }
  }

  val Calculator: ImageVector by lazy {
    strokeIcon("CoopCalculator") {
      moveTo(5f, 3f); lineTo(19f, 3f); lineTo(19f, 21f); lineTo(5f, 21f); close()
      moveTo(8f, 7f); lineTo(16f, 7f); lineTo(16f, 10f); lineTo(8f, 10f); close()
      moveTo(8.5f, 13.5f); lineTo(9f, 13.5f)
      moveTo(12f, 13.5f); lineTo(12.5f, 13.5f)
      moveTo(15.5f, 13.5f); lineTo(16f, 13.5f)
      moveTo(8.5f, 17f); lineTo(9f, 17f)
      moveTo(12f, 17f); lineTo(16f, 17f)
    }
  }

  val ShareReceipt: ImageVector by lazy {
    strokeIcon("CoopShareReceipt") {
      moveTo(4f, 12f); lineTo(4f, 19.5f); lineTo(20f, 19.5f); lineTo(20f, 12f)
      moveTo(12f, 14f); lineTo(12f, 4f)
      moveTo(8.5f, 7.5f); lineTo(12f, 4f); lineTo(15.5f, 7.5f)
    }
  }
}
