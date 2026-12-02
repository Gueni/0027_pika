package com.pika.gallery.security

import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Asks for the PIN to unlock the app. */
@Composable
fun UnlockScreen() {
    val ctx = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    var wait by remember { mutableIntStateOf(AppLock.lockoutSeconds(ctx)) }
    val bio = remember { AppLock.biometricEnabled(ctx) }
    val showBio: () -> Unit = { (ctx as? FragmentActivity)?.let { promptBiometric(it) } }

    LaunchedEffect(Unit) { if (bio) showBio() }
    LaunchedEffect(wait) {
        if (wait > 0) {
            delay(1000)
            wait = AppLock.lockoutSeconds(ctx)
            if (wait == 0) error = null
        }
    }

    PinPad(
        title = "Enter your PIN",
        subtitle = if (wait > 0) "Too many tries — wait $wait s" else error,
        isError = error != null || wait > 0,
        enabled = wait == 0,
        onBiometric = if (bio) showBio else null,
        onComplete = { pin ->
            when (val r = AppLock.check(ctx, pin)) {
                AppLock.Result.Ok -> true
                is AppLock.Result.Wrong -> {
                    error = "Wrong PIN · ${r.triesLeft} ${if (r.triesLeft == 1) "try" else "tries"} left"
                    false
                }
                is AppLock.Result.LockedOut -> {
                    wait = r.seconds
                    false
                }
            }
        },
    )
}

/** Create (or change) the PIN: type it, then type it again. */
@Composable
fun SetPinScreen(title: String = "Create a 4-digit PIN", onCancel: (() -> Unit)? = null, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    PinPad(
        title = if (first == null) title else "Type it again to confirm",
        subtitle = error ?: if (first == null) "You'll need it every time you open Pika" else null,
        isError = error != null,
        onCancel = onCancel,
        onComplete = { pin ->
            val f = first
            when {
                f == null -> { first = pin; error = null; true }
                f == pin -> { AppLock.setPin(ctx, pin); onDone(); true }
                else -> { first = null; error = "PINs didn't match — start again"; false }
            }
        },
    )
}

fun promptBiometric(activity: FragmentActivity) {
    val prompt = BiometricPrompt(
        activity, ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                AppLock.unlockWithBiometric(activity)
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock Pika")
        .setSubtitle("Use your fingerprint or face")
        .setAllowedAuthenticators(BIOMETRIC_WEAK)
        .setNegativeButtonText("Use PIN")
        .build()
    try {
        prompt.authenticate(info)
    } catch (_: Exception) {
    }
}

/**
 * Dots + number pad. [onComplete] runs as soon as 4 digits are in; return true when accepted
 * (dots stay filled) or false to shake and clear.
 */
@Composable
private fun PinPad(
    title: String,
    subtitle: String?,
    isError: Boolean,
    enabled: Boolean = true,
    onBiometric: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    onComplete: (String) -> Boolean,
) {
    var pin by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    fun press(d: Char) {
        if (!enabled || pin.length >= AppLock.PIN_LENGTH) return
        pin += d
        if (pin.length == AppLock.PIN_LENGTH) {
            val entered = pin
            if (onComplete(entered)) {
                pin = "" // next step (confirm) or the app shows instantly
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    for (x in listOf(24f, -24f, 16f, -16f, 8f, 0f)) shake.animateTo(x, spring(stiffness = 6000f))
                    pin = ""
                }
            }
        }
    }

    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxSize().background(cs.background).systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF5B4BFF), Color(0xFFFF6FA8)))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle ?: " ",
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) cs.error else cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
            Row(Modifier.offset(x = shake.value.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(AppLock.PIN_LENGTH) { i ->
                    val filled = i < pin.length
                    val scale by animateFloatAsState(if (filled) 1.15f else 1f, label = "dot")
                    Box(
                        Modifier.size((14 * scale).dp).clip(CircleShape)
                            .background(if (filled) (if (isError && pin.length == AppLock.PIN_LENGTH) cs.error else cs.primary) else Color.Transparent)
                            .border(2.dp, if (filled) Color.Transparent else cs.outline, CircleShape)
                    )
                }
            }
            Spacer(Modifier.height(44.dp))
            val rows = listOf("123", "456", "789")
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        r.forEach { d -> Key(enabled, { press(d) }) { Text("$d", fontSize = 28.sp, fontWeight = FontWeight.Medium) } }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    when {
                        onBiometric != null -> Key(true, onBiometric) { Icon(Icons.Rounded.Fingerprint, "Fingerprint or face", Modifier.size(30.dp)) }
                        else -> Spacer(Modifier.size(76.dp))
                    }
                    Key(enabled, { press('0') }) { Text("0", fontSize = 28.sp, fontWeight = FontWeight.Medium) }
                    Key(pin.isNotEmpty(), { pin = pin.dropLast(1) }, plain = true) {
                        Icon(Icons.AutoMirrored.Rounded.Backspace, "Delete")
                    }
                }
            }
            if (onCancel != null) {
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onCancel) { Text("Cancel") }
            }
        }
    }
}

@Composable
private fun Key(enabled: Boolean, onClick: () -> Unit, plain: Boolean = false, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (plain) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(76.dp),
    ) { Box(contentAlignment = Alignment.Center) { content() } }
}
