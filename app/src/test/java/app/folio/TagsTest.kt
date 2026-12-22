package app.folio

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.folio.domain.Lang
import app.folio.ui.FolioTheme
import app.folio.ui.TagsLine
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h720dp-xhdpi")
class TagsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private var tags by mutableStateOf(listOf<String>())

    @Before fun init() {
        Lang.ru = true
        rule.setContent {
            FolioTheme {
                Column {
                    TagsLine(tags) { tags = it }
                    BasicText("сельдь", Modifier.clickable { tags = tags + "сельдь" })
                    BasicText("выбросить", Modifier.clickable { tags = emptyList() })
                }
            }
        }
    }

    private val field get() = rule.onNode(hasSetTextAction())
    private fun type(text: String) = text.forEach { field.performTextInput(it.toString()); rule.waitForIdle() }

    @Test fun commasTypedOneByOneSeparateTheWords() {
        type("печень,рыбий жир, лук,")
        field.assertTextEquals("печень,рыбий жир, лук,")
        assertEquals(listOf("печень", "рыбий жир", "лук"), tags)
    }

    @Test fun aSuggestionJoinsWhatIsTypedAndTypingGoesOn() {
        type("печень, ")
        rule.onNodeWithText("сельдь").performClick()
        field.assertTextEquals("печень, сельдь")
        type(", лук")
        assertEquals(listOf("печень", "сельдь", "лук"), tags)
    }

    @Test fun aDraftThrownAwayEmptiesTheField() {
        type("печень, лук, ")
        rule.onNodeWithText("выбросить").performClick()
        rule.waitForIdle()
        assertEquals(emptyList<String>(), tags)
        type("чай")
        assertEquals(listOf("чай"), tags)
    }
}
