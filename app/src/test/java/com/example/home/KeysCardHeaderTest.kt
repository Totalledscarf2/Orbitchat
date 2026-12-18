package com.example.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KeysCardHeaderTest {
    @get:Rule val compose = createComposeRule()

    @Test fun longStatusSitsBelowReadableTitleAtCompactWidthAndLargeFont() {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1.5f)) {
                MaterialTheme {
                    Box(Modifier.width(228.dp)) {
                        OrbitKeyCardHeader(
                            title = "Gemini API Key (Google AI Studio)",
                            status = "Opcional · Firebase activo",
                            icon = Icons.Default.VpnKey,
                            titleColor = Color.Black,
                            statusColor = Color.Blue,
                            testTagPrefix = "test-key"
                        )
                    }
                }
            }
        }
        val title = compose.onNodeWithTag("test-key-title", useUnmergedTree = true)
        val status = compose.onNodeWithTag("test-key-status", useUnmergedTree = true)
        val textLayouts = mutableListOf<TextLayoutResult>()
        title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(textLayouts) }
        assertTrue(textLayouts.single().lineCount <= 4)
        assertTrue(title.fetchSemanticsNode().boundsInRoot.bottom <= status.fetchSemanticsNode().boundsInRoot.top)
    }
}
