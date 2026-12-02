package com.pika.gallery.security

import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.MessageDigest
import java.security.SecureRandom

/** 4-digit PIN lock (+ optional fingerprint / face) guarding the whole app. */
object AppLock {
    const val PIN_LENGTH = 4
    private const val MAX_TRIES = 5
    private const val LOCKOUT_MS = 30_000L
    /** Coming back after being away this long asks for the PIN again. */
    private const val GRACE_MS = 30_000L

    /** False until the PIN (or biometrics) was entered in this process. */
    var unlocked by mutableStateOf(false)
        private set

    private var leftAt = 0L

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("app_lock", Context.MODE_PRIVATE)

    fun hasPin(ctx: Context) = sp(ctx).contains("hash")

    fun setPin(ctx: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        sp(ctx).edit().putString("salt", salt).putString("hash", hash(salt, pin)).putInt("fails", 0).apply()
        unlocked = true
    }

    sealed interface Result {
        data object Ok : Result
        data class Wrong(val triesLeft: Int) : Result
        data class LockedOut(val seconds: Int) : Result
    }

    fun check(ctx: Context, pin: String): Result {
        lockoutSeconds(ctx).takeIf { it > 0 }?.let { return Result.LockedOut(it) }
        val p = sp(ctx)
        val salt = p.getString("salt", null) ?: return Result.Ok
        if (hash(salt, pin) == p.getString("hash", null)) {
            p.edit().putInt("fails", 0).apply()
            unlocked = true
            return Result.Ok
        }
        val fails = p.getInt("fails", 0) + 1
        return if (fails >= MAX_TRIES) {
            p.edit().putInt("fails", 0).putLong("until", System.currentTimeMillis() + LOCKOUT_MS).apply()
            Result.LockedOut((LOCKOUT_MS / 1000).toInt())
        } else {
            p.edit().putInt("fails", fails).apply()
            Result.Wrong(MAX_TRIES - fails)
        }
    }

    fun lockoutSeconds(ctx: Context): Int {
        val left = sp(ctx).getLong("until", 0L) - System.currentTimeMillis()
        return if (left > 0) ((left + 999) / 1000).toInt() else 0
    }

    fun unlockWithBiometric(ctx: Context) {
        sp(ctx).edit().putInt("fails", 0).apply()
        unlocked = true
    }

    fun biometricAvailable(ctx: Context): Boolean =
        BiometricManager.from(ctx).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    fun biometricEnabled(ctx: Context) = sp(ctx).getBoolean("bio", false) && biometricAvailable(ctx)

    fun setBiometricEnabled(ctx: Context, on: Boolean) = sp(ctx).edit().putBoolean("bio", on).apply()

    fun onAppHidden() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun onAppShown() {
        if (unlocked && leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > GRACE_MS) unlocked = false
        leftAt = 0
    }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }
}
