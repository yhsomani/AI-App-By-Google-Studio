package com.aistudio.birthdayautopilot.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.aistudio.birthdayautopilot.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun formatAuthError(error: Throwable): String = when (error) {
    is NoCredentialException ->
        "No Google account found on this device. Add a Google account in Settings and try again."
    is GetCredentialProviderConfigurationException ->
        "Google Play services Credential Manager is missing or misconfigured on this device."
    is GetCredentialUnsupportedException ->
        "Google Sign-In via Credential Manager is not supported on this device."
    is GoogleIdTokenParsingException ->
        "Could not parse the Google ID token (${error.message ?: "invalid format"})."
    is GetCredentialUnknownException -> {
        val detail = error.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: error.message ?: "unknown error"
        "Google Sign-In failed (${error.type}): $detail"
    }
    is GetCredentialCustomException -> {
        val detail = error.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: error.message ?: "custom error"
        "Google Sign-In failed (${error.type}): $detail"
    }
    is FirebaseAuthException -> when (error.errorCode) {
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "Google Sign-In is not enabled in Firebase Authentication (ERROR_OPERATION_NOT_ALLOWED)."
        "ERROR_NETWORK_REQUEST_FAILED" ->
            "Network error while verifying Google sign-in. Check internet access and try again."
        "ERROR_USER_DISABLED" ->
            "This account has been disabled in Firebase Authentication (ERROR_USER_DISABLED)."
        "ERROR_INVALID_CREDENTIAL" ->
            "The Google credential was rejected or expired (${error.errorCode}). Please try again."
        else ->
            "Firebase authentication failed (${error.errorCode}): ${error.localizedMessage ?: "try again"}"
    }
    else -> error.localizedMessage?.takeIf { it.isNotBlank() }
        ?: "Sign in failed (${error::class.simpleName}). Please try again."
}

internal sealed interface GoogleSignInOutcome {
    data object Success : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}

private fun resolveWebClientId(context: Context): String? = try {
    context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
} catch (_: Exception) {
    null
}

internal suspend fun executeAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    hasCurrentUser: () -> Boolean = { Firebase.auth.currentUser != null },
    clientIdProvider: (Context) -> String? = ::resolveWebClientId,
    credentialFetcher: suspend (Activity, GetCredentialRequest) -> androidx.credentials.Credential = { activity, request ->
        credentialManager.getCredential(activity, request).credential
    },
    idTokenExtractor: (android.os.Bundle) -> String = { data ->
        GoogleIdTokenCredential.createFrom(data).idToken
    },
    firebaseSignIn: suspend (String) -> Unit = { token ->
        Firebase.auth.signInWithCredential(
            GoogleAuthProvider.getCredential(token, null),
        ).await()
    },
): Boolean {
    if (hasCurrentUser()) return true
    val activity = context.findActivity() ?: return false
    val clientId = clientIdProvider(context)?.takeIf { it.isNotBlank() } ?: return false
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    return try {
        val cred = credentialFetcher(activity, request)
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = idTokenExtractor(cred.data)
            if (token.isBlank()) {
                Log.w("Auth", "Silent auto-sign-in received blank Google ID token.")
                return false
            }
            firebaseSignIn(token)
            true
        } else {
            Log.w("Auth", "Silent sign-in returned unexpected credential type: ${cred.type}")
            false
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Auth", "Silent auto-sign-in skipped: ${e::class.simpleName}: ${e.message}")
        false
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    scope.launch {
        val signedIn = executeAutoSignIn(context, credentialManager)
        if (signedIn) onAuthSuccess() else onUnauthenticated()
    }
}

internal suspend fun executeGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    clientIdProvider: (Context) -> String? = ::resolveWebClientId,
    credentialFetcher: suspend (Activity, GetCredentialRequest) -> androidx.credentials.Credential = { activity, request ->
        credentialManager.getCredential(activity, request).credential
    },
    idTokenExtractor: (android.os.Bundle) -> String = { data ->
        GoogleIdTokenCredential.createFrom(data).idToken
    },
    firebaseSignIn: suspend (String) -> Unit = { token ->
        Firebase.auth.signInWithCredential(
            GoogleAuthProvider.getCredential(token, null),
        ).await()
    },
): GoogleSignInOutcome {
    val activity = context.findActivity()
        ?: return GoogleSignInOutcome.Error("Unable to launch Google Sign-In without an Activity context.")
    val clientId = clientIdProvider(context)?.takeIf { it.isNotBlank() }
        ?: return GoogleSignInOutcome.Error("Google Sign-In configuration missing: default_web_client_id not found.")
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    return try {
        val cred = credentialFetcher(activity, request)
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = idTokenExtractor(cred.data)
            if (token.isBlank()) {
                return GoogleSignInOutcome.Error("Received an empty Google ID token. Please try again.")
            }
            firebaseSignIn(token)
            GoogleSignInOutcome.Success
        } else {
            GoogleSignInOutcome.Error("Unexpected credential type returned (${cred.type}).")
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
        GoogleSignInOutcome.Cancelled
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Google Sign-In failed: ${e::class.simpleName}", e)
        GoogleSignInOutcome.Error(formatAuthError(e))
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    scope.launch {
        when (val outcome = executeGoogleSignIn(context, credentialManager)) {
            GoogleSignInOutcome.Success -> onAuthSuccess()
            GoogleSignInOutcome.Cancelled -> onAuthCancelled()
            is GoogleSignInOutcome.Error -> onAuthError(outcome.message)
        }
    }
}

internal suspend fun executeSignOut(
    clearCredentials: suspend () -> Unit,
    firebaseSignOut: () -> Unit,
) = withContext(NonCancellable) {
    try {
        clearCredentials()
    } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
    } finally {
        firebaseSignOut()
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        executeSignOut(
            clearCredentials = { credentialManager.clearCredentialState(ClearCredentialStateRequest()) },
            firebaseSignOut = { Firebase.auth.signOut() },
        )
        onSignOutComplete()
    }
}

sealed interface AccountDeleteResult {
    data object Deleted : AccountDeleteResult
    data object DataDeletedSignOutRequired : AccountDeleteResult
    data class Error(val message: String) : AccountDeleteResult
}

internal suspend fun executeDeleteAccountAndSignOut(
    hasCurrentUser: () -> Boolean,
    deleteUser: suspend () -> Unit,
    clearCredentials: suspend () -> Unit,
    firebaseSignOut: () -> Unit,
): AccountDeleteResult = withContext(NonCancellable) {
    val result = if (hasCurrentUser()) {
        try {
            deleteUser()
            AccountDeleteResult.Deleted
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            Log.w("Auth", "Auth user deletion requires recent login; signing out after data wipe.", e)
            AccountDeleteResult.DataDeletedSignOutRequired
        } catch (e: Exception) {
            Log.e("Auth", "Failed to delete Firebase Auth user", e)
            AccountDeleteResult.Error(e.localizedMessage ?: "Cloud data removed, but account removal needs re-sign-in.")
        }
    } else {
        AccountDeleteResult.Deleted
    }
    try {
        clearCredentials()
    } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state after account deletion: ${e.message}")
    } finally {
        firebaseSignOut()
    }
    result
}

suspend fun deleteFirebaseAuthUserAndSignOut(
    credentialManager: CredentialManager,
): AccountDeleteResult = executeDeleteAccountAndSignOut(
    hasCurrentUser = { Firebase.auth.currentUser != null },
    deleteUser = { Firebase.auth.currentUser?.delete()?.await() },
    clearCredentials = { credentialManager.clearCredentialState(ClearCredentialStateRequest()) },
    firebaseSignOut = { Firebase.auth.signOut() },
)
