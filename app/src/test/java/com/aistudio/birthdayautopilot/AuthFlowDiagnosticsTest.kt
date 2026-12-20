package com.aistudio.birthdayautopilot

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.aistudio.birthdayautopilot.data.AccountDeleteResult
import com.aistudio.birthdayautopilot.data.GoogleSignInOutcome
import com.aistudio.birthdayautopilot.data.executeAutoSignIn
import com.aistudio.birthdayautopilot.data.executeDeleteAccountAndSignOut
import com.aistudio.birthdayautopilot.data.executeGoogleSignIn
import com.aistudio.birthdayautopilot.data.executeSignOut
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthFlowDiagnosticsTest {

    private fun testActivity(): Activity = Robolectric.buildActivity(Activity::class.java).get()

    private fun testCredentialManager(context: Context): CredentialManager = CredentialManager.create(context)

    @Test
    fun `firebase and google sign-in resources are valid in current build variant`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webClientId = context.getString(R.string.default_web_client_id)
        val appId = context.getString(R.string.google_app_id)
        val projectId = context.getString(R.string.project_id)
        val senderId = context.getString(R.string.gcm_defaultSenderId)
        val apiKey = context.getString(R.string.google_api_key)
        val databaseId = context.getString(R.string.firestore_database_id)
        val recaptchaSiteKey = context.getString(R.string.recaptcha_site_key)

        assertEquals("com.aistudio.birthdayautopilot.krmxqv", BuildConfig.APPLICATION_ID)
        assertTrue("default_web_client_id must be valid OAuth web client ID", webClientId.endsWith(".apps.googleusercontent.com"))
        assertTrue("google_app_id must match Android app ID format", appId.startsWith("1:") && appId.contains(":android:"))
        assertTrue(projectId.isNotBlank())
        assertTrue(senderId.isNotBlank())
        assertTrue(apiKey.isNotBlank())
        assertTrue(databaseId.isNotBlank())
        assertTrue(recaptchaSiteKey.isNotBlank())
    }

    @Test
    fun `executeGoogleSignIn builds single GetSignInWithGoogleOption and exchanges extracted ID token`() = runTest {
        val activity = testActivity()
        val expectedClientId = activity.getString(R.string.default_web_client_id)
        var capturedOptionCount = -1
        var capturedServerClientId: String? = null
        var exchangedToken: String? = null

        val outcome = executeGoogleSignIn(
            context = activity,
            credentialManager = testCredentialManager(activity),
            credentialFetcher = { _, request ->
                capturedOptionCount = request.credentialOptions.size
                val option = request.credentialOptions.single() as GetSignInWithGoogleOption
                capturedServerClientId = option.serverClientId
                CustomCredential(TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle())
            },
            idTokenExtractor = { "eyJhbGciOiJSUzI1NiJ9.test-payload.sig" },
            firebaseSignIn = { token -> exchangedToken = token },
        )

        assertEquals(GoogleSignInOutcome.Success, outcome)
        assertEquals(1, capturedOptionCount)
        assertEquals(expectedClientId, capturedServerClientId)
        assertEquals("eyJhbGciOiJSUzI1NiJ9.test-payload.sig", exchangedToken)
    }

    @Test
    fun `executeGoogleSignIn rejects non-Activity context and missing web client id`() = runTest {
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        var fetcherCalled = false

        val noActivityOutcome = executeGoogleSignIn(
            context = appContext,
            credentialManager = testCredentialManager(appContext),
            credentialFetcher = { _, _ ->
                fetcherCalled = true
                error("Should not fetch credential without Activity")
            },
        )
        assertTrue(noActivityOutcome is GoogleSignInOutcome.Error)
        assertTrue((noActivityOutcome as GoogleSignInOutcome.Error).message.contains("Activity"))
        assertFalse(fetcherCalled)

        val activity = testActivity()
        val missingClientIdOutcome = executeGoogleSignIn(
            context = activity,
            credentialManager = testCredentialManager(activity),
            clientIdProvider = { "   " },
            credentialFetcher = { _, _ ->
                fetcherCalled = true
                error("Should not fetch credential without web client ID")
            },
        )
        assertTrue(missingClientIdOutcome is GoogleSignInOutcome.Error)
        assertTrue((missingClientIdOutcome as GoogleSignInOutcome.Error).message.contains("default_web_client_id"))
        assertFalse(fetcherCalled)
    }

    @Test
    fun `executeGoogleSignIn handles unexpected credential type, blank token, and malformed bundle`() = runTest {
        val activity = testActivity()
        var exchanged = false

        val unexpectedType = executeGoogleSignIn(
            context = activity,
            credentialManager = testCredentialManager(activity),
            credentialFetcher = { _, _ -> CustomCredential("com.example.UNKNOWN", Bundle()) },
            firebaseSignIn = { exchanged = true },
        )
        assertTrue(unexpectedType is GoogleSignInOutcome.Error)
        assertTrue((unexpectedType as GoogleSignInOutcome.Error).message.contains("com.example.UNKNOWN"))
        assertFalse(exchanged)

        val blankToken = executeGoogleSignIn(
            context = activity,
            credentialManager = testCredentialManager(activity),
            credentialFetcher = { _, _ -> CustomCredential(TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle()) },
            idTokenExtractor = { "   " },
            firebaseSignIn = { exchanged = true },
        )
        assertTrue(blankToken is GoogleSignInOutcome.Error)
        assertTrue((blankToken as GoogleSignInOutcome.Error).message.contains("empty Google ID token"))
        assertFalse(exchanged)

        // Uses real GoogleIdTokenCredential.createFrom(Bundle()) parser with missing keys
        val malformedBundle = executeGoogleSignIn(
            context = activity,
            credentialManager = testCredentialManager(activity),
            credentialFetcher = { _, _ -> CustomCredential(TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle()) },
            firebaseSignIn = { exchanged = true },
        )
        assertTrue(malformedBundle is GoogleSignInOutcome.Error)
        assertTrue((malformedBundle as GoogleSignInOutcome.Error).message.contains("Google ID token"))
        assertFalse(exchanged)
    }

    @Test
    fun `executeGoogleSignIn maps credential and token exchange exceptions and preserves CancellationException`() = runTest {
        val activity = testActivity()
        val cm = testCredentialManager(activity)

        val cancelled = executeGoogleSignIn(
            context = activity,
            credentialManager = cm,
            credentialFetcher = { _, _ -> throw GetCredentialCancellationException("User dismissed") },
        )
        assertEquals(GoogleSignInOutcome.Cancelled, cancelled)

        val credentialFailures = listOf(
            NoCredentialException("none") to "No Google account",
            GetCredentialProviderConfigurationException("missing") to "Credential Manager",
            GetCredentialUnsupportedException("unsupported") to "not supported",
            GetCredentialUnknownException("DEVELOPER_ERROR") to "DEVELOPER_ERROR",
            GetCredentialCustomException("com.example.ERR", "detail") to "com.example.ERR",
        )
        credentialFailures.forEach { (exception, expectedSubstring) ->
            val outcome = executeGoogleSignIn(
                context = activity,
                credentialManager = cm,
                credentialFetcher = { _, _ -> throw exception },
            )
            assertTrue("Expected Error for ${exception::class.simpleName}", outcome is GoogleSignInOutcome.Error)
            assertTrue(
                "Expected '$expectedSubstring' in '${(outcome as GoogleSignInOutcome.Error).message}'",
                outcome.message.contains(expectedSubstring),
            )
        }

        val firebaseFailures = listOf(
            FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "disabled") to "ERROR_OPERATION_NOT_ALLOWED",
            FirebaseAuthException("ERROR_NETWORK_REQUEST_FAILED", "offline") to "Network error",
            FirebaseAuthException("ERROR_USER_DISABLED", "disabled") to "ERROR_USER_DISABLED",
            FirebaseAuthException("ERROR_INVALID_CREDENTIAL", "expired") to "ERROR_INVALID_CREDENTIAL",
        )
        firebaseFailures.forEach { (exception, expectedSubstring) ->
            val outcome = executeGoogleSignIn(
                context = activity,
                credentialManager = cm,
                credentialFetcher = { _, _ -> CustomCredential(TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle()) },
                idTokenExtractor = { "valid-test-token" },
                firebaseSignIn = { throw exception },
            )
            assertTrue("Expected Error for ${exception.errorCode}", outcome is GoogleSignInOutcome.Error)
            assertTrue(
                "Expected '$expectedSubstring' in '${(outcome as GoogleSignInOutcome.Error).message}'",
                outcome.message.contains(expectedSubstring),
            )
        }

        var cancellationRethrown = false
        try {
            executeGoogleSignIn(
                context = activity,
                credentialManager = cm,
                credentialFetcher = { _, _ -> throw CancellationException("scope cancelled") },
            )
        } catch (_: CancellationException) {
            cancellationRethrown = true
        }
        assertTrue("CancellationException must propagate", cancellationRethrown)
    }

    @Test
    fun `executeAutoSignIn short-circuits when signed in, builds GetGoogleIdOption, and handles errors`() = runTest {
        val activity = testActivity()
        val cm = testCredentialManager(activity)
        val expectedClientId = activity.getString(R.string.default_web_client_id)

        var fetcherCalls = 0
        assertTrue(
            executeAutoSignIn(
                context = activity,
                credentialManager = cm,
                hasCurrentUser = { true },
                credentialFetcher = { _, _ ->
                    fetcherCalls++
                    error("Should not call CredentialManager when already signed in")
                },
            ),
        )
        assertEquals(0, fetcherCalls)

        var exchangedToken: String? = null
        var capturedAuthorizedOnly = false
        var capturedAutoSelect = false
        var capturedClientId: String? = null
        assertTrue(
            executeAutoSignIn(
                context = activity,
                credentialManager = cm,
                hasCurrentUser = { false },
                credentialFetcher = { _, request ->
                    val option = request.credentialOptions.single() as GetGoogleIdOption
                    capturedAuthorizedOnly = option.filterByAuthorizedAccounts
                    capturedAutoSelect = option.autoSelectEnabled
                    capturedClientId = option.serverClientId
                    CustomCredential(TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle())
                },
                idTokenExtractor = { "silent-token-123" },
                firebaseSignIn = { token -> exchangedToken = token },
            ),
        )
        assertTrue(capturedAuthorizedOnly)
        assertTrue(capturedAutoSelect)
        assertEquals(expectedClientId, capturedClientId)
        assertEquals("silent-token-123", exchangedToken)

        assertFalse(
            executeAutoSignIn(
                context = activity,
                credentialManager = cm,
                hasCurrentUser = { false },
                credentialFetcher = { _, _ -> throw NoCredentialException("no authorized account") },
            ),
        )

        var exchangedAfterBlank = false
        assertFalse(
            executeAutoSignIn(
                context = activity,
                credentialManager = cm,
                hasCurrentUser = { false },
                credentialFetcher = { _, _ -> CustomCredential(TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle()) },
                idTokenExtractor = { "" },
                firebaseSignIn = { exchangedAfterBlank = true },
            ),
        )
        assertFalse(exchangedAfterBlank)

        var autoCancelRethrown = false
        try {
            executeAutoSignIn(
                context = activity,
                credentialManager = cm,
                hasCurrentUser = { false },
                credentialFetcher = { _, _ -> throw CancellationException("cancelled") },
            )
        } catch (_: CancellationException) {
            autoCancelRethrown = true
        }
        assertTrue("CancellationException must propagate from executeAutoSignIn", autoCancelRethrown)
    }

    @Test
    fun `signOut and deleteAccount always sign out of Firebase even when credential clear or delete fails`() = runTest {
        var firebaseSignedOut = false
        executeSignOut(
            clearCredentials = { throw IllegalStateException("credential clear boom") },
            firebaseSignOut = { firebaseSignedOut = true },
        )
        assertTrue("Firebase signOut must run even if clearCredentialState fails", firebaseSignedOut)

        // Case 1: no current user -> Deleted + signOut called
        var signOutCount = 0
        val noUserResult = executeDeleteAccountAndSignOut(
            hasCurrentUser = { false },
            deleteUser = { error("Should not delete when no user") },
            clearCredentials = {},
            firebaseSignOut = { signOutCount++ },
        )
        assertEquals(AccountDeleteResult.Deleted, noUserResult)
        assertEquals(1, signOutCount)

        // Case 2: recent login required -> DataDeletedSignOutRequired + signOut called
        val recentLoginResult = executeDeleteAccountAndSignOut(
            hasCurrentUser = { true },
            deleteUser = { throw FirebaseAuthRecentLoginRequiredException("ERROR_REQUIRES_RECENT_LOGIN", "reauth") },
            clearCredentials = { throw IllegalStateException("clear failed") },
            firebaseSignOut = { signOutCount++ },
        )
        assertEquals(AccountDeleteResult.DataDeletedSignOutRequired, recentLoginResult)
        assertEquals(2, signOutCount)

        // Case 3: generic delete failure -> Error + signOut still called
        val deleteError = executeDeleteAccountAndSignOut(
            hasCurrentUser = { true },
            deleteUser = { throw IllegalStateException("delete failed") },
            clearCredentials = {},
            firebaseSignOut = { signOutCount++ },
        )
        assertTrue(deleteError is AccountDeleteResult.Error)
        assertEquals("delete failed", (deleteError as AccountDeleteResult.Error).message)
        assertEquals(3, signOutCount)

        // Case 4: delete succeeds -> Deleted + signOut called
        var deletedMessage: String? = null
        val deletedOk = executeDeleteAccountAndSignOut(
            hasCurrentUser = { true },
            deleteUser = { deletedMessage = "deleted" },
            clearCredentials = {},
            firebaseSignOut = { signOutCount++ },
        )
        assertEquals(AccountDeleteResult.Deleted, deletedOk)
        assertEquals("deleted", deletedMessage)
        assertEquals(4, signOutCount)
    }
}
