package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.credentials.ClearCredentialStateRequest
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

    private const val PLACEHOLDER_CLIENT_ID = "YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com"

    fun isConfigured(): Boolean {
        val id = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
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
        val serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (serverClientId.isEmpty() || serverClientId == PLACEHOLDER_CLIENT_ID) {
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
        } catch (_: GetCredentialCancellationException) {
            GoogleIdTokenResult.Cancelled
        } catch (_: NoCredentialException) {
            requestWithSignInFallback(activity, credentialManager, serverClientId)
        } catch (e: GetCredentialException) {
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
            GoogleIdTokenResult.Error(
                detail ?: "Gagal membuka pilihan akun Google. Silakan coba lagi atau masuk dengan kata sandi."
            )
        } catch (_: Exception) {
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
        } catch (_: GetCredentialCancellationException) {
            GoogleIdTokenResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleIdTokenResult.Error("Tidak ada akun Google yang tersedia di perangkat ini.")
        } catch (e: GetCredentialException) {
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
            GoogleIdTokenResult.Error(
                detail ?: "Gagal masuk dengan akun Google. Silakan coba lagi atau gunakan kata sandi."
            )
        } catch (_: Exception) {
            GoogleIdTokenResult.Error("Gagal masuk dengan akun Google. Silakan coba lagi.")
        }
    }

    private fun extractGoogleIdToken(credential: androidx.credentials.Credential): GoogleIdTokenResult {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return try {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val token = googleIdTokenCredential.idToken
                if (token.isBlank()) {
                    GoogleIdTokenResult.Error("Token Google kosong. Silakan coba lagi.")
                } else {
                    GoogleIdTokenResult.Success(token)
                }
            } catch (_: GoogleIdTokenParsingException) {
                GoogleIdTokenResult.Error("Format kredensial Google tidak valid. Silakan coba lagi.")
            }
        }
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
