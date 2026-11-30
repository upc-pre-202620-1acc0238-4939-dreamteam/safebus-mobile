package com.dreamteam.safebus

import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class ConnectedLaunchTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun screenCaptureProtectionMatchesBuildType() {
        compose.runOnIdle {
            val secure = compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
            assertEquals(!BuildConfig.DEBUG && !BuildConfig.ALLOW_SCREEN_CAPTURE, secure)
        }
    }
    @Test fun publicContactNavigationReturnsToRealLogin() {
        compose.waitUntil(10000) { compose.onAllNodesWithTag("openContact").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        compose.onNodeWithTag("openContact").performScrollTo().performClick()
        compose.onNodeWithTag("contactCompany").assertExists()
        compose.onNodeWithTag("sendContact").assertIsNotEnabled()
        compose.onNodeWithTag("contactBack").performScrollTo().performClick()
        compose.onNodeWithTag("welcomeLogin").assertExists()
    }
    @Test fun productionLauncherOpensConnectedAccessWithoutPrototypeControls() {
        compose.waitUntil(10000) { compose.onAllNodesWithTag("welcomeLogin").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        compose.onNodeWithTag("welcomeLogin").performScrollTo().performClick()
        compose.onNodeWithTag("coreSignIn").assertIsNotEnabled()
        compose.onNodeWithTag("validQr").assertDoesNotExist()
        compose.onNodeWithTag("useSampleEvidence").assertDoesNotExist()
        compose.onNodeWithTag("nav:FLEET").assertDoesNotExist()
    }
}
