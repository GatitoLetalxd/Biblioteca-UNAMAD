package com.example.biblioteca.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.biblioteca.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Helper to obtain a Google ID token through Android Credential Manager.
 */
object GoogleAuthHelper {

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
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .setServerClientId(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                context = activity,
                request = request
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(googleIdTokenCredential.idToken)
            } else {
                Result.failure(IllegalStateException("Credencial recibida no compatible con Google ID."))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(Exception("Inicio con Google cancelado por el usuario."))
        } catch (e: NoCredentialException) {
            Result.failure(
                Exception("No se encontró una cuenta de Google disponible en el dispositivo o falta configurar SHA-1 en Google Cloud.")
            )
        } catch (e: GetCredentialException) {
            Result.failure(Exception("No se pudo iniciar sesión con Google: ${e.errorMessage ?: e.message}"))
        } catch (e: Exception) {
            Result.failure(Exception("Error al conectar con Google: ${e.message}"))
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
