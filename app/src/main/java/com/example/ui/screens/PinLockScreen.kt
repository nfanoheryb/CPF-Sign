package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.crypto.PinHashHelper
import com.example.ui.theme.HeroBannerAccent
import com.example.ui.theme.HeroBannerBg
import com.example.ui.theme.HeroBannerMuted
import com.example.ui.theme.HeroBannerText
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class PinScreenMode {
    /** Unlock an already-protected session. */
    UNLOCK,
    /** Create a new 4-digit PIN (enter + confirm). */
    SETUP,
    /** Verify current PIN before changing/disabling, or set a brand-new PIN from Vault. */
    CHANGE_VERIFY_OLD,
    CHANGE_NEW,
}

@Composable
fun PinLockScreen(
    mode: PinScreenMode,
    canSkipOrCancel: Boolean = false,
    skipLabel: String = "Mandalo aloha",
    onVerifyPin: (String) -> Boolean,
    onPinCreated: (String) -> Unit,
    onOldPinVerified: () -> Unit = {},
    onUnlocked: () -> Unit,
    onSkipOrCancel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var entered by remember(mode) { mutableStateOf("") }
    var firstSetupPin by remember(mode) { mutableStateOf<String?>(null) }
    var errorMessage by remember(mode) { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var cooldownSeconds by remember { mutableIntStateOf(0) }
    val shakeOffset = remember { Animatable(0f) }

    val isCreateFlow = mode == PinScreenMode.SETUP || mode == PinScreenMode.CHANGE_NEW
    val isConfirming = isCreateFlow && firstSetupPin != null

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    suspend fun triggerError(msg: String) {
        errorMessage = msg
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        for (x in listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f)) {
            shakeOffset.animateTo(x, animationSpec = tween(durationMillis = 40))
        }
        entered = ""
    }

    var pendingSubmit by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingSubmit) {
        val candidate = pendingSubmit ?: return@LaunchedEffect
        pendingSubmit = null
        delay(90L)
        when (mode) {
            PinScreenMode.UNLOCK -> {
                if (onVerifyPin(candidate)) {
                    failedAttempts = 0
                    errorMessage = null
                    onUnlocked()
                } else {
                    failedAttempts += 1
                    if (failedAttempts >= 5) {
                        cooldownSeconds = 15
                        failedAttempts = 0
                        triggerError("Diso im-5. Miandrasa 15 segondra.")
                    } else {
                        triggerError("Diso ny kaody. Andramo indray.")
                    }
                }
            }
            PinScreenMode.CHANGE_VERIFY_OLD -> {
                if (onVerifyPin(candidate)) {
                    errorMessage = null
                    onOldPinVerified()
                } else {
                    triggerError("Diso ny kaody taloha.")
                }
            }
            PinScreenMode.SETUP, PinScreenMode.CHANGE_NEW -> {
                val first = firstSetupPin
                if (first == null) {
                    firstSetupPin = candidate
                    entered = ""
                    errorMessage = null
                } else if (first == candidate) {
                    errorMessage = null
                    onPinCreated(candidate)
                } else {
                    firstSetupPin = null
                    triggerError("Tsy nitovy ny kaody. Avereno hatrany am-boalohany.")
                }
            }
        }
    }

    fun onDigit(digit: String) {
        if (cooldownSeconds > 0 || pendingSubmit != null) return
        if (entered.length >= PinHashHelper.PIN_LENGTH) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        val updated = entered + digit
        entered = updated
        if (updated.length == PinHashHelper.PIN_LENGTH) {
            pendingSubmit = updated
        }
    }

    fun onBackspace() {
        if (entered.isNotEmpty() && pendingSubmit == null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            entered = entered.dropLast(1)
            errorMessage = null
        }
    }

    fun onClear() {
        if (pendingSubmit == null) {
            entered = ""
            errorMessage = null
        }
    }

    val title = when {
        mode == PinScreenMode.UNLOCK -> stringResource(R.string.pin_unlock_title)
        mode == PinScreenMode.CHANGE_VERIFY_OLD -> stringResource(R.string.pin_verify_old_title)
        isConfirming -> stringResource(R.string.pin_confirm_title)
        mode == PinScreenMode.CHANGE_NEW -> stringResource(R.string.pin_new_title)
        else -> stringResource(R.string.pin_setup_title)
    }

    val subtitle = when {
        cooldownSeconds > 0 -> "Miandrasa ${cooldownSeconds}s vao manandrana indray…"
        mode == PinScreenMode.UNLOCK -> stringResource(R.string.pin_unlock_subtitle)
        mode == PinScreenMode.CHANGE_VERIFY_OLD -> stringResource(R.string.pin_verify_old_subtitle)
        isConfirming -> stringResource(R.string.pin_confirm_subtitle)
        else -> stringResource(R.string.pin_setup_subtitle)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HeroBannerBg,
                        Color(0xFF06110E),
                        Color(0xFF040A08),
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(8.dp))

            // Top Brand & Status Emblem
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = HeroBannerAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, HeroBannerAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isCreateFlow) Icons.Rounded.Shield else Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.cd_pin_emblem),
                            tint = HeroBannerAccent,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp),
                    color = HeroBannerAccent,
                )

                AnimatedContent(
                    targetState = title,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "pin_title_anim",
                ) { t ->
                    Text(
                        text = t,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = HeroBannerText,
                        textAlign = TextAlign.Center,
                    )
                }

                Text(
                    text = errorMessage ?: subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (errorMessage != null) Color(0xFFFF8A80) else HeroBannerMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.height(40.dp),
                )

                // 4 Animated PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                        .testTag("pin_dots_row"),
                ) {
                    repeat(PinHashHelper.PIN_LENGTH) { idx ->
                        val filled = idx < entered.length
                        val dotSize by animateDpAsState(
                            targetValue = if (filled) 18.dp else 14.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "pin_dot_size",
                        )
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                errorMessage != null -> Color(0xFFFF5252)
                                filled -> HeroBannerAccent
                                else -> Color.Transparent
                            },
                            animationSpec = tween(150),
                            label = "pin_dot_color",
                        )
                        val borderColor by animateColorAsState(
                            targetValue = when {
                                errorMessage != null -> Color(0xFFFF5252)
                                filled -> HeroBannerAccent
                                else -> HeroBannerMuted.copy(alpha = 0.55f)
                            },
                            animationSpec = tween(150),
                            label = "pin_dot_border",
                        )
                        Surface(
                            shape = CircleShape,
                            color = dotColor,
                            border = BorderStroke(2.dp, borderColor),
                            modifier = Modifier.size(dotSize),
                        ) {}
                    }
                }
            }

            // Sleek Circular Numeric Keypad
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        row.forEach { d ->
                            PinKeypadDigit(
                                digit = d,
                                enabled = cooldownSeconds == 0,
                                onClick = { onDigit(d) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PinKeypadAction(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear),
                        enabled = entered.isNotEmpty() && cooldownSeconds == 0,
                        testTag = "pin_clear_btn",
                        onClick = ::onClear,
                    )
                    PinKeypadDigit(
                        digit = "0",
                        enabled = cooldownSeconds == 0,
                        onClick = { onDigit("0") },
                    )
                    PinKeypadAction(
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = stringResource(R.string.cd_pin_backspace),
                        enabled = entered.isNotEmpty() && cooldownSeconds == 0,
                        testTag = "pin_backspace_btn",
                        onClick = ::onBackspace,
                    )
                }
            }

            // Bottom Optional Skip / Cancel button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (canSkipOrCancel) {
                    TextButton(
                        onClick = onSkipOrCancel,
                        modifier = Modifier.testTag("pin_skip_cancel_btn"),
                    ) {
                        Text(
                            text = skipLabel,
                            color = HeroBannerMuted,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.pin_security_footer),
                        style = MaterialTheme.typography.labelSmall,
                        color = HeroBannerMuted.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeypadDigit(
    digit: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.08f else 0.03f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.14f else 0.05f)),
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = HeroBannerAccent),
                onClick = onClick,
            )
            .testTag("pin_key_$digit"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 26.sp,
                ),
                color = if (enabled) HeroBannerText else HeroBannerMuted.copy(alpha = 0.4f),
            )
        }
    }
}

@Composable
private fun PinKeypadAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = HeroBannerAccent),
                onClick = onClick,
            )
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) HeroBannerText else HeroBannerMuted.copy(alpha = 0.3f),
            modifier = Modifier.size(26.dp),
        )
    }
}
