package com.android5.ai

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android5.ai.ui.theme.AIChatTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpressiveUiRegressionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun settingsRowRemainsInteractive() {
        val checked = mutableStateOf(false)
        compose.setContent {
            AIChatTheme("light") {
                SettingsSwitchRow("Test option", "Test description", Icons.Rounded.Settings,
                    checked.value, { checked.value = it })
            }
        }
        compose.onNodeWithText("Test option").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(true, checked.value) }
    }

    @Test fun crashRecoveryActionsAreReachable() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var copied = 0
        var restarted = 0
        compose.setContent {
            AIChatTheme("light") {
                CrashScreen("Fixture error", "Fixture stack trace", { copied++ }, { restarted++ })
            }
        }
        compose.onNodeWithText("Fixture error").assertIsDisplayed()
        compose.onNodeWithText(resources.getString(R.string.crash_restart)).performClick()
        compose.onNodeWithText(resources.getString(R.string.crash_copy)).performClick()
        compose.runOnIdle { assertEquals(1, copied); assertEquals(1, restarted) }
    }
}
