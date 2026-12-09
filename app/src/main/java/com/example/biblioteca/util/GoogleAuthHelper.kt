package com.example.biblioteca.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentSender
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.biblioteca.BuildConfig
import com.google.android.gms.auth.api.identity.GetSignInIntentRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val GOOGLE_AUTH_TIMEOUT_MS = 12_000L

/**
 * Helper to obtain a Google ID token via Play Services Identity Sign-In Intent
 * (avoids translucent OEM CredentialChooserActivity freezes on some Android/HyperOS builds)
 * with Credential Manager [GetSignInWithGoogleOption] as fallback.
 */
object GoogleAuthHelper {

    /**
     * Requests a PendingIntent [IntentSender] for launching the classic Google account chooser dialog.
     */
    suspend fun requestSignInIntentSender(context: Context): Result<IntentSender> {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isBlank()) {
            return Result.failure(
                IllegalStateException(
                    "Falta configurar GOOGLE_WEB_CLIENT_ID en local.properties para habilitar Google OAuth."
                )
            )
        }

        val activity = context.findActivity()
            ?: return Result.failure(
                IllegalStateException("No se encontró una pantalla activa para abrir Google.")
            )

        return try {
            val request = GetSignInIntentRequest.builder()
                .setServerClientId(webClientId)
                .build()

            val pendingIntent = withTimeout(GOOGLE_AUTH_TIMEOUT_MS) {
                Identity.getSignInClient(activity)
                    .getSignInIntent(request)
                    .awaitResult()
            }
            Result.success(pendingIntent.intentSender)
        } catch (_: TimeoutCancellationException) {
            Result.failure(
                Exception("Google tardó demasiado en responder en el dispositivo. Intenta de nuevo.")
            )
        } catch (e: ApiException) {
            Result.failure(Exception(mapApiExceptionMessage(e)))
        } catch (e: Exception) {
            Result.failure(Exception("No se pudo iniciar con Google: ${e.message}"))
        }
    }

    /**
     * Extracts the verified Google ID token from the Activity result returned by the Sign-In Intent.
     */
    fun extractIdTokenFromIntent(context: Context, data: Intent?): Result<String> {
        return try {
            val credential = Identity.getSignInClient(context).getSignInCredentialFromIntent(data)
            val idToken = credential.googleIdToken
            if (idToken.isNullOrBlank()) {
                Result.failure(
                    IllegalStateException("Google no devolvió un token de identidad válido.")
                )
            } else {
                Result.success(idToken)
            }
        } catch (e: ApiException) {
            Result.failure(Exception(mapApiExceptionMessage(e)))
        } catch (e: Exception) {
            Result.failure(Exception("Error al procesar respuesta de Google: ${e.message}"))
        }
    }

    /**
     * Secondary fallback using Credential Manager explicit [GetSignInWithGoogleOption] flow.
     */
    suspend fun requestGoogleIdToken(context: Context): Result<String> {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isBlank()) {
            return Result.failure(
                IllegalStateException(
                    "Falta configurar GOOGLE_WEB_CLIENT_ID en local.properties para habilitar Google OAuth."
                )
            )
        }

        val activity = context.findActivity()
            ?: return Result.failure(
                IllegalStateException("No se encontró una pantalla activa para abrir Google.")
            )

        return try {
            val credentialManager = CredentialManager.create(activity)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = withTimeout(GOOGLE_AUTH_TIMEOUT_MS) {
                credentialManager.getCredential(
                    context = activity,
                    request = request
                )
            }

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(googleIdTokenCredential.idToken)
            } else {
                Result.failure(IllegalStateException("Credencial recibida no compatible con Google ID."))
            }
        } catch (_: TimeoutCancellationException) {
            Result.failure(
                Exception("El selector de Google no respondió a tiempo. Intenta con tu código universitario.")
            )
        } catch (_: GetCredentialCancellationException) {
            Result.failure(Exception("Inicio con Google cancelado por el usuario."))
        } catch (_: NoCredentialException) {
            Result.failure(
                Exception("No se encontró una cuenta de Google disponible en el dispositivo o falta configurar SHA-1 en Google Cloud.")
            )
        } catch (e: GetCredentialException) {
            Result.failure(Exception("No se pudo iniciar sesión con Google: ${e.errorMessage ?: e.message}"))
        } catch (e: Exception) {
            Result.failure(Exception("Error al conectar con Google: ${e.message}"))
        }
    }

    private fun mapApiExceptionMessage(e: ApiException): String {
        return when (e.statusCode) {
            CommonStatusCodes.CANCELED -> "Inicio con Google cancelado por el usuario."
            CommonStatusCodes.NETWORK_ERROR -> "Error de red al conectar con Google. Verifica tu conexión."
            CommonStatusCodes.DEVELOPER_ERROR ->
                "Error de configuración OAuth en Google Cloud (verifica SHA-1 y Client ID)."
            CommonStatusCodes.SIGN_IN_REQUIRED ->
                "No se encontró una cuenta de Google activa en este teléfono."
            else -> "No se pudo completar el inicio con Google (código ${e.statusCode})."
        }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { error ->
        if (cont.isActive) cont.resumeWithException(error)
    }
    addOnCanceledListener {
        if (cont.isActive) cont.cancel()
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
