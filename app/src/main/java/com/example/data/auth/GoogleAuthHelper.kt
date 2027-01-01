package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

sealed class GoogleIdTokenResult {
    data class Success(val idToken: String) : GoogleIdTokenResult()
    data object Cancelled : GoogleIdTokenResult()
    data object NotConfigured : GoogleIdTokenResult()
    data class Error(val message: String) : GoogleIdTokenResult()
}

object GoogleAuthHelper {

    private const val TAG = "GoogleAuth"
    private const val PLACEHOLDER_CLIENT_ID = "YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com"

    private fun readWebClientId(): String {
        return BuildConfig.GOOGLE_WEB_CLIENT_ID
            .trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .trim()
    }

    fun isConfigured(): Boolean {
        val id = readWebClientId()
        return id.isNotEmpty() && id != PLACEHOLDER_CLIENT_ID
    }

    fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val combined = when {
            manufacturer.isEmpty() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }
        return combined.ifBlank { "Android Device" }
    }

    /**
     * Requests a Google ID token via Jetpack Credential Manager.
     * Uses [GetGoogleIdOption] first and falls back to [GetSignInWithGoogleOption]
     * when no saved Google credential is available on the device.
     */
    suspend fun requestGoogleIdToken(activity: Activity): GoogleIdTokenResult {
        val serverClientId = readWebClientId()
        if (serverClientId.isEmpty() || serverClientId == PLACEHOLDER_CLIENT_ID) {
            Log.w(TAG, "GOOGLE_WEB_CLIENT_ID belum dikonfigurasi.")
            return GoogleIdTokenResult.NotConfigured
        }

        val credentialManager = CredentialManager.create(activity)

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(false)
            .build()

        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, primaryRequest)
            extractGoogleIdToken(result.credential)
        } catch (e: GetCredentialCancellationException) {
            handleCancellation(e)
        } catch (_: NoCredentialException) {
            Log.w(TAG, "No saved Google credential found; trying GetSignInWithGoogleOption fallback.")
            requestWithSignInFallback(activity, credentialManager, serverClientId)
        } catch (e: GetCredentialException) {
            handleCredentialException(e, "Gagal membuka pilihan akun Google. Silakan coba lagi atau masuk dengan kata sandi.")
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected credential error: ${e.javaClass.simpleName}")
            GoogleIdTokenResult.Error("Gagal memperoleh kredensial Google. Silakan coba lagi.")
        }
    }

    private suspend fun requestWithSignInFallback(
        activity: Activity,
        credentialManager: CredentialManager,
        serverClientId: String
    ): GoogleIdTokenResult {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId)
            .build()

        val fallbackRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, fallbackRequest)
            extractGoogleIdToken(result.credential)
        } catch (e: GetCredentialCancellationException) {
            handleCancellation(e)
        } catch (_: NoCredentialException) {
            Log.w(TAG, "Fallback returned NoCredentialException.")
            GoogleIdTokenResult.Error("Tidak ada akun Google yang tersedia di perangkat ini.")
        } catch (e: GetCredentialException) {
            handleCredentialException(e, "Gagal masuk dengan akun Google. Silakan coba lagi atau gunakan kata sandi.")
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected fallback credential error: ${e.javaClass.simpleName}")
            GoogleIdTokenResult.Error("Gagal masuk dengan akun Google. Silakan coba lagi.")
        }
    }

    private fun handleCancellation(e: GetCredentialCancellationException): GoogleIdTokenResult {
        val rawMsg = e.errorMessage?.toString().orEmpty().trim()
        val lower = rawMsg.lowercase()
        val isPlainUserCancel = rawMsg.isEmpty() ||
            ((lower.contains("user") || lower.contains("dismiss")) &&
                !lower.contains("reauth") &&
                !lower.contains("developer") &&
                !lower.contains("28444") &&
                !lower.contains("28436") &&
                !lower.contains("16") &&
                !lower.contains("cannot find"))

        if (isPlainUserCancel) {
            Log.i(TAG, "Google sign-in cancelled by user.")
            return GoogleIdTokenResult.Cancelled
        }

        // Google Play Services often reports OAuth/SHA-1/reauth failures as GetCredentialCancellationException.
        Log.w(TAG, "Google sign-in cancelled with diagnostic: type=${e.type}, message=$rawMsg")
        val hint = buildConfigHint(lower)
        return GoogleIdTokenResult.Error(
            if (hint != null) "$hint ($rawMsg)" else "Login Google dibatalkan oleh layanan Google: $rawMsg"
        )
    }

    private fun handleCredentialException(
        e: GetCredentialException,
        defaultMessage: String
    ): GoogleIdTokenResult {
        val rawMsg = e.errorMessage?.toString()?.trim().orEmpty()
        Log.w(TAG, "Credential error: type=${e.type}, message=$rawMsg")
        val hint = buildConfigHint(rawMsg.lowercase())
        val message = when {
            hint != null && rawMsg.isNotEmpty() -> "$hint ($rawMsg)"
            hint != null -> hint
            rawMsg.isNotEmpty() -> rawMsg
            else -> defaultMessage
        }
        return GoogleIdTokenResult.Error(message)
    }

    private fun buildConfigHint(lowerMsg: String): String? {
        return when {
            lowerMsg.contains("reauth") || lowerMsg.contains("[16]") ->
                "Verifikasi akun Google gagal. Pastikan SHA-1 APK, package name id.co.asiaraya.hris, Web Client ID, dan daftar Test users di OAuth consent screen sudah sesuai"
            lowerMsg.contains("developer") || lowerMsg.contains("28444") || lowerMsg.contains("28436") || lowerMsg.contains("not configured") ->
                "Konfigurasi Google OAuth belum sesuai. Periksa Web Client ID di .env serta Android OAuth Client (package id.co.asiaraya.hris + SHA-1) di Google Cloud Console"
            else -> null
        }
    }

    private fun extractGoogleIdToken(credential: Credential): GoogleIdTokenResult {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return try {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val token = googleIdTokenCredential.idToken
                if (token.isBlank()) {
                    Log.w(TAG, "Google ID token was blank.")
                    GoogleIdTokenResult.Error("Token Google kosong. Silakan coba lagi.")
                } else {
                    Log.i(TAG, "Google ID token retrieved successfully.")
                    GoogleIdTokenResult.Success(token)
                }
            } catch (_: GoogleIdTokenParsingException) {
                Log.w(TAG, "Failed to parse GoogleIdTokenCredential.")
                GoogleIdTokenResult.Error("Format kredensial Google tidak valid. Silakan coba lagi.")
            }
        }
        Log.w(TAG, "Unexpected credential type: ${credential.type}")
        return GoogleIdTokenResult.Error("Kredensial Google tidak berisi ID token.")
    }

    /**
     * Clears Credential Manager state on logout so the user is prompted to pick an account next time.
     * Does not replace calling the HRIS logout API.
     */
    suspend fun clearCredentialState(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Safe best-effort cleanup
        }
    }

    fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
