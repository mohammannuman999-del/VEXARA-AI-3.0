package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.agent.DeviceTelemetrySnapshot
import com.example.agent.PhoneActionRequest
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageRole
import com.example.domain.model.VoiceLanguageMode
import com.example.domain.parser.ParsedMemorySuggestion
import com.example.security.ApiKeyStatus
import com.example.ui.theme.AbyssalBlack
import com.example.ui.theme.BorderBlueGlow
import com.example.ui.theme.BorderCyanGlow
import com.example.ui.theme.BorderVioletGlow
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanCore
import com.example.ui.theme.DeepNavyBase
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudGlassPanel
import com.example.ui.theme.HudGridLine
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonOrange
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextLavender
import com.example.ui.theme.TextMutedIndigo
import com.example.ui.theme.TextStarlight
import com.example.voice.VoiceState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun FuturisticGridBackdrop(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(AbyssalBlack, DeepNavyBase, AbyssalBlack),
            )
        )
        // Subtle radial ambient core glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(CyanCore.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.25f),
                radius = size.minDimension * 0.72f,
            ),
            radius = size.minDimension * 0.72f,
            center = Offset(size.width * 0.5f, size.height * 0.25f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NeonViolet.copy(alpha = 0.07f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.75f),
                radius = size.minDimension * 0.65f,
            ),
            radius = size.minDimension * 0.65f,
            center = Offset(size.width * 0.85f, size.height * 0.75f),
        )

        val stepPx = 36.dp.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(
                color = HudGridLine,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f,
            )
            x += stepPx
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(
                color = HudGridLine,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
            y += stepPx
        }
    }
}

@Composable
fun VexaraTopDashboardBar(
    apiKeyStatus: ApiKeyStatus,
    selectedModelId: String,
    telemetry: DeviceTelemetrySnapshot,
    voiceLanguageMode: VoiceLanguageMode,
    continuousConversation: Boolean,
    isScreenShareActive: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (connLabel, connColor) = when {
        !telemetry.isOnline -> "OFFLINE" to CoralAlert
        !apiKeyStatus.isConfigured -> "KEY NEEDED" to NeonOrange
        apiKeyStatus.lastVerifiedAt != null -> "ONLINE" to NeonGreen
        else -> "KEY SAVED" to CyanCore
    }

    val voiceTag = when (voiceLanguageMode) {
        VoiceLanguageMode.BANGLA_PRIMARY -> "BN"
        VoiceLanguageMode.AUTO_BANGLA_ENGLISH -> "AUTO"
        VoiceLanguageMode.ENGLISH_PRIMARY -> "EN"
    }

    Surface(
        color = HudGlassPanel,
        border = BorderStroke(1.dp, BorderCyanGlow),
        shape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_dashboard_bar"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                VexaraOrbAvatar(
                    voiceState = VoiceState.Idle,
                    size = 38.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "VEXARA",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextStarlight,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = CyanCore.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CyanCore.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "AI 4.0",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanCore,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        if (isScreenShareActive) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = NeonOrange.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, NeonOrange),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = "LIVE SCREEN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonOrange,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = selectedModelId,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMutedIndigo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "CREATED BY NUMAN • YOUR AI, YOUR IDENTITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanCore.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("top_settings_shortcut"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(id = R.string.settings_open_desc),
                        tint = CyanCore,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Connection status pill
                HudTelemetryChip(
                    icon = if (telemetry.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    text = connLabel,
                    accent = connColor,
                    modifier = Modifier.testTag("hud_connection_status"),
                )

                // Battery pill (only shown when Android provides valid reading)
                telemetry.batteryPercent?.let { pct ->
                    val batColor = when {
                        telemetry.isCharging -> NeonGreen
                        pct <= 20 -> CoralAlert
                        else -> ElectricBlue
                    }
                    HudTelemetryChip(
                        icon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        text = "$pct%",
                        accent = batColor,
                        modifier = Modifier.testTag("hud_battery_status"),
                    )
                }

                // Current time
                if (telemetry.currentTimeLabel.isNotBlank()) {
                    HudTelemetryChip(
                        icon = Icons.Rounded.Schedule,
                        text = telemetry.currentTimeLabel,
                        accent = TextLavender,
                        modifier = Modifier.testTag("hud_time_status"),
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // Voice Mode indicator
                Surface(
                    color = DeepViolet.copy(alpha = 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (continuousConversation) NeonGreen else NeonViolet.copy(alpha = 0.55f),
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("hud_voice_mode_indicator"),
                ) {
                    Text(
                        text = if (continuousConversation) "$voiceTag • LOOP" else voiceTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (continuousConversation) NeonGreen else TextLavender,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HudTelemetryChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ObsidianElevated.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun VexaraCoreAvatar(
    voiceState: VoiceState,
    isSending: Boolean,
    size: Dp = 152.dp,
    modifier: Modifier = Modifier,
) {
    val effectiveThinking = voiceState is VoiceState.Processing || (isSending && voiceState is VoiceState.Idle)
    val infiniteTransition = rememberInfiniteTransition(label = "vexara_core_anim")

    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )
    val outerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (effectiveThinking) 1500 else 4200,
                easing = LinearEasing,
            ),
        ),
        label = "outer_orbit",
    )
    val innerOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (voiceState is VoiceState.Speaking) 1800 else 3200,
                easing = LinearEasing,
            ),
        ),
        label = "inner_orbit",
    )

    val (primaryGlow, secondaryGlow, stateLabel) = when {
        voiceState is VoiceState.Listening -> Triple(CyanCore, ElectricBlue, "LISTENING • বাংলা / EN")
        effectiveThinking -> Triple(NeonOrange, NeonViolet, "THINKING • GEMINI")
        voiceState is VoiceState.Speaking -> Triple(NeonGreen, CyanCore, "SPEAKING • ${voiceState.chunkIndex}/${voiceState.totalChunks}")
        voiceState is VoiceState.Error -> Triple(CoralAlert, NeonOrange, "VOICE NOTICE")
        else -> Triple(CyanCore, NeonViolet, "IDLE • READY")
    }

    val dynamicScale = when {
        voiceState is VoiceState.Listening -> 1f + (voiceState.rmsDb.coerceIn(0f, 12f) / 40f)
        voiceState is VoiceState.Speaking -> breathScale
        effectiveThinking -> 1.03f
        else -> breathScale
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.testTag("vexara_core_avatar"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxR = (this.size.minDimension / 2f) * dynamicScale.coerceAtMost(1.08f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.34f),
                            secondaryGlow.copy(alpha = 0.12f),
                            Color.Transparent,
                        )
                    ),
                    radius = maxR,
                )
                // Outer HUD arc
                drawArc(
                    brush = Brush.sweepGradient(listOf(primaryGlow, secondaryGlow, Color.Transparent, primaryGlow)),
                    startAngle = outerOrbitAngle,
                    sweepAngle = 250f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
                // Inner counter-rotating arc
                val inset = 9.dp.toPx()
                drawArc(
                    brush = Brush.sweepGradient(listOf(secondaryGlow, primaryGlow, Color.Transparent, secondaryGlow)),
                    startAngle = innerOrbitAngle,
                    sweepAngle = 190f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(this.size.width - inset * 2f, this.size.height - inset * 2f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            Image(
                painter = painterResource(id = R.drawable.img_vexara_core_avatar_1797254777251),
                contentDescription = stringResource(id = R.string.avatar_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size * 0.77f)
                    .clip(CircleShape)
                    .border(1.5.dp, primaryGlow.copy(alpha = 0.85f), CircleShape),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            color = primaryGlow.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, primaryGlow.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = primaryGlow,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 3.dp)
                    .testTag("avatar_state_badge"),
            )
        }
    }
}

@Composable
fun LiveVoiceWaveform(
    voiceState: VoiceState,
    isSending: Boolean,
    modifier: Modifier = Modifier,
) {
    val active = voiceState is VoiceState.Listening ||
        voiceState is VoiceState.Speaking ||
        voiceState is VoiceState.Processing ||
        isSending

    val infiniteTransition = rememberInfiniteTransition(label = "waveform_phase")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 950 else 2800, easing = LinearEasing),
        ),
        label = "wave_phase",
    )

    val barColor = when {
        voiceState is VoiceState.Listening -> CyanCore
        voiceState is VoiceState.Speaking -> NeonGreen
        voiceState is VoiceState.Processing || isSending -> NeonOrange
        voiceState is VoiceState.Error -> CoralAlert
        else -> ElectricBlue.copy(alpha = 0.55f)
    }

    val rmsFactor = when (voiceState) {
        is VoiceState.Listening -> (0.35f + (voiceState.rmsDb.coerceIn(0f, 12f) / 14f)).coerceIn(0.35f, 1f)
        is VoiceState.Speaking -> 0.85f
        is VoiceState.Processing -> 0.55f
        else -> if (isSending) 0.55f else 0.16f
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .testTag("voice_waveform"),
    ) {
        val barCount = 24
        val spacing = size.width / (barCount + 1)
        val barWidth = 3.dp.toPx()
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val normPos = i.toFloat() / barCount.toFloat()
            val envelope = sin(normPos * PI).toFloat().coerceAtLeast(0.2f)
            val wave = (sin(phase + i * 0.55f) * 0.5f + 0.5f)
            val barH = (size.height * 0.86f * envelope * (0.22f + 0.78f * wave * rmsFactor))
                .coerceAtLeast(4.dp.toPx())
            val x = spacing * (i + 1) - barWidth / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun VexaraOrbAvatar(
    voiceState: VoiceState,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val ringColor = when (voiceState) {
        is VoiceState.Listening -> CyanCore
        is VoiceState.Speaking -> NeonGreen
        is VoiceState.Processing -> NeonOrange
        is VoiceState.Error -> CoralAlert
        is VoiceState.Idle -> ElectricBlue
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.5.dp, ringColor.copy(alpha = 0.85f), CircleShape),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_vexara_core_avatar_1797254777251),
            contentDescription = stringResource(id = R.string.avatar_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun VoiceStatusStrip(
    voiceState: VoiceState,
    isSending: Boolean,
    onStopSpeaking: () -> Unit,
    onClearVoiceError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = voiceState !is VoiceState.Idle || isSending
    AnimatedVisibility(visible = visible, modifier = modifier) {
        val accent = when (voiceState) {
            is VoiceState.Listening -> CyanCore
            is VoiceState.Speaking -> NeonGreen
            is VoiceState.Error -> CoralAlert
            else -> NeonOrange
        }
        Surface(
            color = ObsidianElevated.copy(alpha = 0.92f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = when (voiceState) {
                        is VoiceState.Error -> Icons.Rounded.ErrorOutline
                        is VoiceState.Speaking -> Icons.AutoMirrored.Rounded.VolumeUp
                        else -> Icons.Rounded.GraphicEq
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val headline = when (voiceState) {
                        is VoiceState.Listening -> "আপনার কথা শুনছি... (Bangla / EN)"
                        is VoiceState.Processing -> "ভেক্সারা Gemini-তে ভাবছে..."
                        is VoiceState.Speaking -> "বলছি (${voiceState.chunkIndex}/${voiceState.totalChunks})"
                        is VoiceState.Error -> "ভয়েস সতর্কতা"
                        VoiceState.Idle -> "Gemini AI উত্তর তৈরি করছে..."
                    }
                    val detail = when (voiceState) {
                        is VoiceState.Listening -> voiceState.partialTranscript.ifBlank { "কথা বলুন..." }
                        is VoiceState.Processing -> voiceState.recognizedText
                        is VoiceState.Speaking -> voiceState.currentText
                        is VoiceState.Error -> voiceState.message
                        VoiceState.Idle -> "Processing..."
                    }
                    Text(text = headline, style = MaterialTheme.typography.labelMedium, color = accent)
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextStarlight,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (voiceState is VoiceState.Speaking) {
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = onStopSpeaking,
                        border = BorderStroke(1.dp, CoralAlert),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stop_speaking_banner_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(id = R.string.stop_speaking_desc),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop")
                    }
                } else if (voiceState is VoiceState.Error) {
                    IconButton(
                        onClick = onClearVoiceError,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dismiss_voice_error_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss error",
                            tint = TextLavender,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatMessageBubble(
    message: ChatMessage,
    onSpeakClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUser = message.role == MessageRole.USER
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val timeLabel = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestamp))

    Column(
        horizontalAlignment = alignment,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        val bubbleBrush = when {
            message.isError -> Brush.linearGradient(
                listOf(Color(0xFF3A1023), Color(0xFF230A18))
            )
            isUser -> Brush.linearGradient(
                listOf(CobaltBlue.copy(alpha = 0.85f), DeepViolet.copy(alpha = 0.85f))
            )
            else -> Brush.linearGradient(
                listOf(ObsidianElevated.copy(alpha = 0.92f), ObsidianSurface.copy(alpha = 0.92f))
            )
        }
        val borderColor = when {
            message.isError -> CoralAlert.copy(alpha = 0.7f)
            isUser -> CyanCore.copy(alpha = 0.6f)
            else -> BorderVioletGlow
        }
        val shape = if (isUser) {
            RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
        } else {
            RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
        }

        Box(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(shape)
                .background(bubbleBrush)
                .border(1.dp, borderColor, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column {
                if (!isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (message.isError) CoralAlert else CyanCore,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (message.isError) "VEXARA Notice" else "VEXARA 3.0",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (message.isError) CoralAlert else CyanCore,
                        )
                        message.modelUsed?.let { model ->
                            Text(
                                text = "• $model",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMutedIndigo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextStarlight,
                )

                message.actionSummary?.let { badge ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = ObsidianVoid.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderBlueGlow),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) TextStarlight.copy(alpha = 0.78f) else TextMutedIndigo,
                    )
                    if (!isUser && !message.isError) {
                        IconButton(
                            onClick = { onSpeakClick(message.content) },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("speak_message_${message.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Speak reply",
                                tint = CyanCore,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PendingActionCard(
    action: PhoneActionRequest,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudGlassPanel),
        border = BorderStroke(1.dp, CyanCore.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = CyanCore,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "অনুমতি নিশ্চিত করুন • ${action.type.label}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanCore,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = action.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = TextStarlight,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, TextMutedIndigo),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("decline_action_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("বাতিল")
                }
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanCore,
                        contentColor = AbyssalBlack,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_action_button"),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("চালু করুন")
                }
            }
        }
    }
}

@Composable
fun MemorySuggestionCard(
    suggestion: ParsedMemorySuggestion,
    onApprove: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudGlassPanel),
        border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = NeonViolet,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "স্মার্ট মেমোরিতে সেভ করবেন? (${suggestion.category.label})",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonViolet,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${suggestion.title}: ${suggestion.content}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextStarlight,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_memory_button"),
                ) {
                    Text("দরকার নেই")
                }
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        contentColor = AbyssalBlack,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("approve_memory_button"),
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Memory")
                }
            }
        }
    }
}
