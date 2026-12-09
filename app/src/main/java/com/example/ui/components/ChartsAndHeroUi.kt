package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.formatIdr
import com.example.ui.theme.CoopIcons
import com.example.ui.theme.CoopNavy
import com.example.ui.theme.CoopNavyDark
import com.example.ui.theme.CoopSlateIndigo
import com.example.ui.theme.LocalCoopStrings
import com.example.ui.theme.LocalHighContrast

@Composable
fun HeroBannerHeader(
  title: String,
  subtitle: String,
  badgeText: String,
  badgeContainer: Color,
  badgeContent: Color,
  modifier: Modifier = Modifier,
  @DrawableRes imageRes: Int = R.drawable.img_coop_hero_banner_1796014426561,
) {
  val s = LocalCoopStrings.current
  val highContrast = LocalHighContrast.current
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    border = if (highContrast) BorderStroke(2.dp, MaterialTheme.colorScheme.outline) else null,
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(138.dp)) {
      Image(
        painter = painterResource(id = imageRes),
        contentDescription = title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.linearGradient(
              colors = listOf(
                CoopNavyDark.copy(alpha = if (highContrast) 0.99f else 0.94f),
                CoopNavy.copy(alpha = if (highContrast) 0.94f else 0.86f),
                CoopSlateIndigo.copy(alpha = if (highContrast) 0.65f else 0.50f),
              )
            )
          )
      )
      Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top,
        ) {
          Row(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              color = Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
            ) {
              Icon(
                imageVector = CoopIcons.Cooperative,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.padding(9.dp).size(19.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          StatusChip(
            text = badgeText,
            containerColor = badgeContainer,
            contentColor = badgeContent,
          )
        }

        Surface(
          color = Color.White.copy(alpha = 0.14f),
          shape = RoundedCornerShape(999.dp),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = CoopIcons.DatabaseVault,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.94f),
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = s.heroVaultTag,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.95f),
            )
          }
        }
      }
    }
  }
}

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  description: String,
  modifier: Modifier = Modifier,
  showIllustration: Boolean = true,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  val highContrast = LocalHighContrast.current
  CoopCard(
    modifier = modifier.fillMaxWidth(),
    containerColor = if (highContrast) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (showIllustration) {
        Image(
          painter = painterResource(id = R.drawable.img_coop_empty_ledger_1796014426642),
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(116.dp, 86.dp)
            .clip(MaterialTheme.shapes.medium),
        )
      } else {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(12.dp).size(28.dp),
          )
        }
      }
      Spacer(Modifier.height(12.dp))
      Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
      Spacer(Modifier.height(4.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (!actionLabel.isNullOrBlank() && onAction != null) {
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = onAction) {
          Text(actionLabel)
        }
      }
    }
  }
}

data class BarChartPoint(val label: String, val value: Long, val color: Color)

@Composable
fun SimpleBarChartCard(
  title: String,
  points: List<BarChartPoint>,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
) {
  val s = LocalCoopStrings.current
  val resolvedSubtitle = subtitle ?: s.chartTapHint
  var selectedIndex by remember(points.size) { mutableIntStateOf(-1) }
  var animateTrigger by remember { mutableStateOf(false) }
  LaunchedEffect(points) { animateTrigger = true }
  val animProgress by animateFloatAsState(
    targetValue = if (animateTrigger) 1f else 0f,
    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
    label = "barChartProgress",
  )

  CoopCard(modifier = modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          if (resolvedSubtitle.isNotBlank() && points.any { it.value > 0L }) {
            Text(resolvedSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        if (selectedIndex in points.indices) {
          val total = points.sumOf { it.value.coerceAtLeast(0L) }.coerceAtLeast(1L)
          val pct = (points[selectedIndex].value.coerceAtLeast(0L) * 100.0) / total
          StatusChip(
            text = String.format("%.1f%%", pct),
            containerColor = points[selectedIndex].color.copy(alpha = 0.16f),
            contentColor = points[selectedIndex].color,
          )
        }
      }
      Spacer(Modifier.height(14.dp))
      if (points.isEmpty() || points.all { it.value <= 0L }) {
        Text(
          s.chartEmptyText,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        val maxVal = points.maxOf { it.value.coerceAtLeast(0L) }.coerceAtLeast(1L)
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        val dividerColor = MaterialTheme.colorScheme.outlineVariant
        Canvas(modifier = Modifier.fillMaxWidth().height(132.dp)) {
          val count = points.size
          val barWidth = ((size.width / count) * 0.50f).coerceAtMost(56.dp.toPx())
          val slotWidth = size.width / count
          drawLine(
            color = dividerColor,
            start = Offset(0f, size.height),
            end = Offset(size.width, size.height),
            strokeWidth = 1.dp.toPx(),
          )
          points.forEachIndexed { idx, pt ->
            val ratio = (pt.value.coerceAtLeast(0L).toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val barH = (size.height * ratio * animProgress).coerceAtLeast(if (pt.value > 0L) 6.dp.toPx() else 0f)
            val x = idx * slotWidth + (slotWidth - barWidth) / 2f
            val alpha = if (selectedIndex == -1 || selectedIndex == idx) 1f else 0.35f
            drawRoundRect(
              color = trackColor,
              topLeft = Offset(x, 0f),
              size = Size(barWidth, size.height),
              cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
            if (barH > 0f) {
              drawRoundRect(
                color = pt.color.copy(alpha = alpha),
                topLeft = Offset(x, size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
              )
            }
          }
        }
        Spacer(Modifier.height(12.dp))
        points.forEachIndexed { idx, pt ->
          val isSelected = selectedIndex == idx
          Surface(
            color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { selectedIndex = if (selectedIndex == idx) -1 else idx },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                  modifier = Modifier
                    .size(10.dp)
                    .background(pt.color, CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = pt.label,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(Modifier.width(8.dp))
              MoneyText(pt.value, color = pt.color)
            }
          }
        }
      }
    }
  }
}

@Composable
fun BalanceRatioBar(
  leftLabel: String,
  leftAmount: Long,
  rightLabel: String,
  rightAmount: Long,
  leftColor: Color,
  rightColor: Color,
  modifier: Modifier = Modifier,
) {
  val total = (leftAmount.coerceAtLeast(0L) + rightAmount.coerceAtLeast(0L)).coerceAtLeast(1L)
  val leftRatio by animateFloatAsState(
    targetValue = (leftAmount.coerceAtLeast(0L).toFloat() / total.toFloat()).coerceIn(0f, 1f),
    animationSpec = tween(durationMillis = 280),
    label = "ratioBar",
  )
  CoopCard(modifier = modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          "$leftLabel: ${formatIdr(leftAmount)}",
          style = MaterialTheme.typography.labelSmall,
          color = leftColor,
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          "$rightLabel: ${formatIdr(rightAmount)}",
          style = MaterialTheme.typography.labelSmall,
          color = rightColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(10.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(rightColor.copy(alpha = 0.22f)),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(leftRatio)
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(leftColor),
        )
      }
    }
  }
}
