package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SyncStatus
import com.example.ui.theme.Gold300
import com.example.ui.theme.Gold400
import com.example.ui.theme.Gold500
import com.example.ui.theme.Gold900
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PurpleHaze100
import com.example.ui.theme.PurpleHaze200
import com.example.ui.theme.PurpleHaze300
import com.example.ui.theme.PurpleHaze400
import com.example.ui.theme.PurpleHaze50
import com.example.ui.theme.PurpleHaze500
import com.example.ui.theme.PurpleHaze600
import com.example.ui.theme.PurpleHaze950
import com.example.ui.theme.Silver100
import com.example.ui.theme.Silver200
import com.example.ui.theme.Silver300
import com.example.ui.theme.Silver400
import com.example.ui.theme.Silver500
import com.example.ui.theme.Silver900
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceRaised

val ArayBrandGradient = Brush.linearGradient(
    colors = listOf(PurpleHaze200, Gold400, Silver300)
)

@Composable
fun ArayGradientTitle(
    text: String,
    fontSize: TextUnit = 28.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = InterFontFamily,
            fontSize = fontSize,
            fontWeight = fontWeight,
            brush = ArayBrandGradient
        ),
        modifier = modifier
    )
}

enum class ArayLogoSize(val wordSize: TextUnit, val tagSize: TextUnit) {
    SM(22.sp, 11.sp),
    MD(34.sp, 13.sp),
    LG(48.sp, 14.sp),
    XL(64.sp, 16.sp)
}

@Composable
fun ArayLogo(
    size: ArayLogoSize = ArayLogoSize.MD,
    showTagline: Boolean = true,
    alpha: Float = 1f,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.alpha(alpha),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "ARAY",
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = size.wordSize,
                letterSpacing = (-1.2).sp,
                brush = ArayBrandGradient
            )
        )
        if (showTagline) {
            Text(
                text = "Are you Ready? and....Yapping!",
                color = Silver300.copy(alpha = 0.8f),
                fontSize = size.tagSize,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp
            )
        }
    }
}

enum class ArayButtonVariant { PRIMARY, GOLD, SILVER, GHOST, DANGER }

@Composable
fun ArayButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ArayButtonVariant = ArayButtonVariant.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
) {
    val shape = RoundedCornerShape(14.dp)
    val bgBrush = when (variant) {
        ArayButtonVariant.PRIMARY -> Brush.linearGradient(listOf(PurpleHaze500, PurpleHaze600))
        ArayButtonVariant.GOLD -> Brush.linearGradient(listOf(Gold400, Gold500))
        ArayButtonVariant.SILVER -> Brush.linearGradient(
            listOf(Silver300.copy(alpha = 0.14f), Silver300.copy(alpha = 0.08f))
        )
        ArayButtonVariant.GHOST -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
        ArayButtonVariant.DANGER -> Brush.linearGradient(
            listOf(StatusDanger.copy(alpha = 0.85f), StatusDanger.copy(alpha = 0.7f))
        )
    }
    val textColor = when (variant) {
        ArayButtonVariant.PRIMARY -> PurpleHaze50
        ArayButtonVariant.GOLD -> Gold900
        ArayButtonVariant.SILVER -> Silver200
        ArayButtonVariant.GHOST -> Silver400
        ArayButtonVariant.DANGER -> Color.White
    }
    val borderStroke = when (variant) {
        ArayButtonVariant.SILVER -> BorderStroke(1.dp, Silver300.copy(alpha = 0.22f))
        ArayButtonVariant.GHOST -> BorderStroke(1.dp, Silver300.copy(alpha = 0.14f))
        else -> null
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (enabled) bgBrush else Brush.linearGradient(listOf(Silver300.copy(alpha = 0.1f), Silver300.copy(alpha = 0.1f))))
            .then(if (borderStroke != null) Modifier.border(borderStroke, shape) else Modifier)
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(contentPadding)
            .alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = textColor
                )
                Spacer(Modifier.width(8.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = textColor,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ArayCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Silver300.copy(alpha = 0.13f),
    backgroundColor: Color = SurfaceRaised.copy(alpha = 0.85f),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

enum class ArayBadgeVariant { PURPLE, GOLD, SILVER, SUCCESS, WARNING, DANGER, INFO }

@Composable
fun ArayBadge(
    text: String,
    variant: ArayBadgeVariant = ArayBadgeVariant.SILVER,
    modifier: Modifier = Modifier
) {
    val (bg, fg, border) = when (variant) {
        ArayBadgeVariant.PURPLE -> Triple(PurpleHaze500.copy(alpha = 0.22f), PurpleHaze100, PurpleHaze400.copy(alpha = 0.35f))
        ArayBadgeVariant.GOLD -> Triple(Gold400.copy(alpha = 0.18f), Gold300, Gold400.copy(alpha = 0.4f))
        ArayBadgeVariant.SILVER -> Triple(Silver300.copy(alpha = 0.12f), Silver200, Silver300.copy(alpha = 0.22f))
        ArayBadgeVariant.SUCCESS -> Triple(StatusSuccess.copy(alpha = 0.16f), StatusSuccess, StatusSuccess.copy(alpha = 0.35f))
        ArayBadgeVariant.WARNING -> Triple(StatusWarning.copy(alpha = 0.16f), StatusWarning, StatusWarning.copy(alpha = 0.35f))
        ArayBadgeVariant.DANGER -> Triple(StatusDanger.copy(alpha = 0.16f), StatusDanger, StatusDanger.copy(alpha = 0.35f))
        ArayBadgeVariant.INFO -> Triple(StatusInfo.copy(alpha = 0.16f), StatusInfo, StatusInfo.copy(alpha = 0.35f))
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

@Composable
fun ArayProgress(
    value: Float,
    max: Float = 100f,
    useGold: Boolean = false,
    showLabel: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fraction = if (max > 0f) (value / max).coerceIn(0f, 1f) else 0f
    val fillBrush = if (useGold) {
        Brush.horizontalGradient(listOf(Gold400, Gold300))
    } else {
        Brush.horizontalGradient(listOf(PurpleHaze500, PurpleHaze300))
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(Silver900)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fillBrush)
            )
        }
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${(fraction * 100).toInt()}% used",
                color = Silver500,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun AraySyncStatusPill(
    status: SyncStatus,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (icon, color, label) = when (status) {
        SyncStatus.LOCAL_ONLY -> Triple(Icons.Default.CheckCircle, Silver300, "Local")
        SyncStatus.PENDING -> Triple(Icons.Default.Schedule, StatusWarning, "Pending")
        SyncStatus.UPLOADING -> Triple(Icons.Default.Sync, StatusInfo, "Uploading")
        SyncStatus.SYNCED -> Triple(Icons.Default.CloudDone, StatusSuccess, "Synced")
        SyncStatus.FAILED -> Triple(Icons.Default.ErrorOutline, StatusDanger, "Failed")
        SyncStatus.RETRYING -> Triple(Icons.Default.Sync, StatusWarning, "Retrying")
        SyncStatus.OFFLINE -> Triple(Icons.Default.CloudOff, Silver500, "Offline")
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(12.dp))
        if (!compact) {
            Text(text = label, color = color, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun AraySplash(message: String = "Warming up the booth...") {
    val transition = rememberInfiniteTransition(label = "splash")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(PurpleHaze950, SurfaceBase, PurpleHaze950)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ArayLogo(size = ArayLogoSize.XL)
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(
                color = Gold400,
                trackColor = PurpleHaze500.copy(alpha = 0.25f),
                strokeWidth = 3.dp,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = message,
                color = Silver400.copy(alpha = pulse),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic
            )
        }
    }
}

@Composable
fun AraySettingRow(
    icon: ImageVector,
    label: String,
    hint: String? = null,
    danger: Boolean = false,
    control: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background((if (danger) StatusWarning else PurpleHaze500).copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (danger) StatusWarning else PurpleHaze300,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = Silver100,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!hint.isNullOrBlank()) {
                Text(
                    text = hint,
                    color = Silver500,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        control()
    }
}

@Composable
fun AraySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = PurpleHaze500,
            uncheckedThumbColor = Silver300,
            uncheckedTrackColor = Silver900,
            uncheckedBorderColor = Silver500.copy(alpha = 0.4f)
        )
    )
}
