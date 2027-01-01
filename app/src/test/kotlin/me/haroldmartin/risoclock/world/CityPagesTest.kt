package me.haroldmartin.risoclock.world

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import me.haroldmartin.risoclock.look.ClockTheme
import me.haroldmartin.risoclock.page
import me.haroldmartin.risoclock.sampleState
import me.haroldmartin.risoclock.settings.ThemeChoice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CityPagesTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun clearingSearchRestoresTheListAndKeepsTheSelection() {
        val paris = City("paris", "Paris", "Europe/Paris", null)
        val tokyo = City("tokyo", "Tokyo", "Asia/Tokyo", null)
        val cities = Cities(listOf(paris, tokyo), emptyMap(), Locale.ENGLISH)
        var chosen by mutableStateOf(emptyList<String>())
        ui.setContent {
            ClockTheme(ThemeChoice.Paper) {
                AddCitiesPage(
                    cities = cities,
                    chosen = chosen,
                    page = sampleState.page,
                    onToggle = { id, selected -> chosen = if (selected) chosen + id else chosen - id },
                    onBack = {},
                )
            }
        }
        ui.onNode(hasSetTextAction()).performTextInput("Tok")
        ui.onNodeWithText("Paris").assertDoesNotExist()
        ui.onNodeWithText("Tokyo").performClick()
        ui.onNodeWithContentDescription("Clear search").performClick()
        ui.onNodeWithText("Paris").assertIsDisplayed()
        ui.onNodeWithText("Tokyo").assertIsOn()
    }
}
