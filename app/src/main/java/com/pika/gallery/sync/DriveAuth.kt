package com.pika.gallery.sync

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

object DriveAuth {
    /** Full Drive access: needed to see files already in your folders (e.g. synced from the PC) and skip them. */
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive"

    private fun request(): AuthorizationRequest = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
        .build()

    suspend fun authorize(context: Context): AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(request()).await()

    /** Returns a token without UI, or null if the user needs to (re)consent. */
    suspend fun silentToken(context: Context): String? = try {
        val r = authorize(context)
        if (r.hasResolution()) null else r.accessToken
    } catch (_: Exception) {
        null
    }

    fun resultFromIntent(context: Context, data: Intent?): AuthorizationResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)

    suspend fun clearToken(context: Context, token: String) = withContext(Dispatchers.IO) {
        try {
            GoogleAuthUtil.clearToken(context, token)
        } catch (_: Exception) {
        }
    }

    fun explain(e: Throwable): String = if (e.message?.contains("UNREGISTERED_ON_API_CONSOLE") == true) {
        "Google doesn't know this app yet. Create the Android OAuth client in Google Cloud Console " +
            "using the package name and SHA-1 below, then try again (it can take a few minutes to activate)."
    } else when ((e as? ApiException)?.statusCode) {
        10 -> "Google sign-in isn't set up for this build yet (DEVELOPER_ERROR). " +
            "Create the Android OAuth client shown under \"Setup\" below, then try again."
        7 -> "Network error — check your connection."
        16, 12501 -> "Sign-in was cancelled (code ${(e as ApiException).statusCode}). If you didn't cancel it yourself, " +
            "the OAuth client for this app probably isn't set up yet — see \"Setup\" below."
        else -> "Google error: " + (e.message ?: e.javaClass.simpleName)
    }

    fun signingSha1(context: Context): String = try {
        val info = context.packageManager.getPackageInfo(
            context.packageName, PackageManager.GET_SIGNING_CERTIFICATES
        )
        val sig = info.signingInfo?.apkContentsSigners?.firstOrNull()
        if (sig == null) "unknown"
        else MessageDigest.getInstance("SHA-1").digest(sig.toByteArray())
            .joinToString(":") { "%02X".format(it) }
    } catch (_: Exception) {
        "unknown"
    }
}
