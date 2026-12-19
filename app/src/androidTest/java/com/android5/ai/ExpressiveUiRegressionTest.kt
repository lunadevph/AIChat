package com.android5.ai

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import com.android5.ai.ui.theme.ThemeSearchField
import com.android5.ai.ui.theme.ThemeActionButton
import androidx.compose.material3.Text
import org.junit.Assert.assertTrue
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.G2RoundedCornerShape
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

    @Test fun compactModelSelectorKeepsBalancedVisualAndTouchHeights() {
        val theme = mutableStateOf("light")
        var clicks = 0
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                AIChatTheme(theme.value) {
                    CompactModelSelector("preview-assistant", "Custom", "Change model",
                        onClick = { clicks++ })
                }
            }
        }
        for (mode in listOf("light", "miuix_light", "miuix_dark")) {
            compose.runOnIdle { theme.value = mode }
            compose.onNodeWithTag("model-selector").assertIsDisplayed().assertHeightIsEqualTo(48.dp).performClick()
            compose.onNodeWithTag("model-selector-pill", useUnmergedTree = true).assertHeightIsEqualTo(32.dp)
        }
        compose.runOnIdle { assertEquals(3, clicks) }
    }

    @Test fun legacyChatCornersMatchVersion118WithoutChangingMiuix() {
        val theme = mutableStateOf("light")
        var matches = false
        var native = false
        compose.setContent {
            AIChatTheme(theme.value, legacyChatShapes = true) {
                matches = MaterialTheme.shapes.extraLarge == RoundedCornerShape(36.dp) &&
                    MaterialTheme.shapes.small == RoundedCornerShape(12.dp) &&
                    bubbleVisuals("tonal", true).shape == RoundedCornerShape(28.dp, 28.dp, 8.dp, 28.dp) &&
                    bubbleVisuals("tonal", false).shape == RoundedCornerShape(28.dp, 28.dp, 28.dp, 8.dp)
                native = MaterialTheme.shapes.extraLarge is G2RoundedCornerShape
            }
        }
        compose.runOnIdle {
            assertTrue(matches)
            theme.value = "miuix_light"
        }
        compose.runOnIdle { assertTrue(native) }
    }

    @Test fun nativeMiuixControlsAreInteractiveAndThemeChangesKeepState() {
        val theme = mutableStateOf("miuix_light")
        val checked = mutableStateOf(false)
        val input = mutableStateOf("")
        var pressed = 0
        var nativeShape = false
        var colorMatches = false
        compose.setContent {
            AIChatTheme(theme.value) {
                nativeShape = MaterialTheme.shapes.medium is G2RoundedCornerShape
                colorMatches = MaterialTheme.colorScheme.background == MiuixTheme.colorScheme.background
                Column {
                    SettingsSwitchRow("Test option", "Test description", Icons.Rounded.Settings,
                        checked.value, { checked.value = it })
                    ThemeSearchField(input.value, { input.value = it }, "Search",
                        modifier = Modifier.testTag("theme-search"))
                    ThemeActionButton(onClick = { pressed++ }) { Text("Test action") }
                }
            }
        }
        compose.runOnIdle {
            assertTrue(nativeShape)
            assertTrue(colorMatches)
        }
        compose.onNodeWithText("Test option").assertIsDisplayed().performClick()
        compose.onNodeWithTag("theme-search").performTextInput("Saved query")
        compose.onNodeWithText("Test action").performClick()
        compose.runOnIdle {
            assertTrue(checked.value)
            assertEquals(1, pressed)
            assertEquals("Saved query", input.value)
            theme.value = "miuix_dark"
        }
        compose.onNodeWithTag("theme-search").assertTextContains("Saved query")
        compose.runOnIdle {
            assertTrue(nativeShape)
            assertTrue(colorMatches)
            theme.value = "light"
        }
        compose.onNodeWithTag("theme-search").assertTextContains("Saved query")
        compose.runOnIdle { assertEquals(false, nativeShape) }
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
