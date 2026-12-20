package com.aistudio.birthdayautopilot

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.aistudio.birthdayautopilot.data.findActivity
import com.aistudio.birthdayautopilot.data.formatAuthError
import com.aistudio.birthdayautopilot.ui.screens.AuthScreenContent
import com.aistudio.birthdayautopilot.ui.theme.BirthdayAutopilotTheme
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuthException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthDiagnosticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `formatAuthError returns actionable guidance for credential and Firebase exceptions`() {
        assertTrue(formatAuthError(NoCredentialException("none")).contains("No Google account"))
        assertTrue(
            formatAuthError(GetCredentialProviderConfigurationException("missing"))
                .contains("Credential Manager is missing or misconfigured"),
        )
        assertTrue(
            formatAuthError(GetCredentialUnsupportedException("unsupported"))
                .contains("not supported"),
        )
        assertTrue(
            formatAuthError(GoogleIdTokenParsingException(IllegalArgumentException("bad jwt")))
                .contains("Google ID token"),
        )
        val unknown = GetCredentialUnknownException("DEVELOPER_ERROR: SHA mismatch")
        val unknownMsg = formatAuthError(unknown)
        assertTrue(unknownMsg.contains(unknown.type))
        assertTrue(unknownMsg.contains("DEVELOPER_ERROR: SHA mismatch"))

        val custom = GetCredentialCustomException("com.example.CUSTOM", "custom detail")
        val customMsg = formatAuthError(custom)
        assertTrue(customMsg.contains("com.example.CUSTOM"))
        assertTrue(customMsg.contains("custom detail"))

        assertTrue(
            formatAuthError(FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "disabled"))
                .contains("ERROR_OPERATION_NOT_ALLOWED"),
        )
        assertTrue(
            formatAuthError(FirebaseAuthException("ERROR_NETWORK_REQUEST_FAILED", "offline"))
                .contains("Network error"),
        )
        assertTrue(
            formatAuthError(FirebaseAuthException("ERROR_USER_DISABLED", "disabled"))
                .contains("ERROR_USER_DISABLED"),
        )
        assertTrue(
            formatAuthError(FirebaseAuthException("ERROR_INVALID_CREDENTIAL", "expired"))
                .contains("ERROR_INVALID_CREDENTIAL"),
        )
        assertEquals(
            "Custom boom",
            formatAuthError(IllegalStateException("Custom boom")),
        )
    }

    @Test
    fun `findActivity returns null for application context and unwraps nested ContextWrapper`() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        assertNull(appContext.findActivity())
        assertNull((null as Context?).findActivity())

        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertSame(activity, wrapped.findActivity())
    }

    @Test
    fun `AuthScreenContent shows button, loading state, and error banner`() {
        var clicks = 0
        composeRule.setContent {
            BirthdayAutopilotTheme {
                AuthScreenContent(
                    isLoading = false,
                    errorMessage = null,
                    onSignInClick = { clicks++ },
                )
            }
        }
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        assertEquals(1, clicks)
        composeRule.onNodeWithTag("auth_error_banner").assertDoesNotExist()
    }

    @Test
    fun `AuthScreenContent disables sign in button while loading and displays error text`() {
        composeRule.setContent {
            BirthdayAutopilotTheme {
                AuthScreenContent(
                    isLoading = true,
                    errorMessage = "Google Sign-In failed: network timeout",
                    onSignInClick = {},
                )
            }
        }
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("auth_error_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Google Sign-In failed: network timeout").assertIsDisplayed()
    }
}
