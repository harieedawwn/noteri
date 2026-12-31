package vn.noteri

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.data.settings.ThemeRepository
import vn.noteri.feature.settings.AppPrefs
import vn.noteri.feature.settings.ThemeMode
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.TextBox

/** v6 P40: the dock open and folded in the three tones, and typing on the page with the keyboard's place shown in grey. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class DockTypingScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val light = AppPrefs(theme = ThemeMode.Light); private val dim = AppPrefs(theme = ThemeMode.Dark, dim = true); private val dark = AppPrefs(theme = ThemeMode.Dark, dim = false)
    private val sticky = TextBox.sticky(5, 420f, 170f, 595f, "Hỏi cô Hường về đề cương", 0xFFB7DDFF.toInt(), 16f)
    private val formula = TextBox.placed(6, 60f, 120f, 595f, "Chu kỳ con lắc lò xo", 0xFF24389C.toInt(), 22f, true)

    private fun shot(name: String, prefs: AppPrefs, h: TypingHarness, act: () -> Unit) {
        h.activity = rule.activity
        val look = ThemeRepository.look(prefs, false)
        rule.setContent {
            val ui by h.state.collectAsState()
            NoteriTheme(dark = look.colors.isDark, look = look) {
                Box(Modifier.fillMaxSize()) {
                    h.Content(ui)
                    if (ui.textEdit != null) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(300.dp).background(NoteriTheme.colors.surface2))
                }
            }
        }
        rule.waitForIdle(); act(); repeat(3) { rule.waitForIdle(); Thread.sleep(60) }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/v6p40_$name.png")
    }

    private fun dock(name: String, prefs: AppPrefs, folded: Boolean, pos: DockPos = DockPos()) {
        val h = TypingHarness("pen", listOf(sticky, formula)) { it.copy(ink = it.ink.copy(dockPortrait = pos)) }
        shot(name, prefs, h) { if (folded) rule.onNodeWithContentDescription("Con trỏ").performClick() }
    }

    private fun typing(name: String, prefs: AppPrefs, tool: String, objects: List<PageObject>, start: TypingHarness.() -> Unit) {
        val h = TypingHarness(tool, objects)
        shot(name, prefs, h) { rule.runOnIdle { h.start() }; rule.waitForIdle(); rule.runOnIdle { h.keyboard(600) } }
    }

    @Test fun openLight() = dock("01_open_sang", light, false)
    @Test fun foldedLight() = dock("02_folded_sang", light, true)
    @Test fun openDim() = dock("03_open_diu", dim, false)
    @Test fun foldedDim() = dock("04_folded_diu", dim, true, DockPos(1, 0.4f))
    @Test fun openDark() = dock("05_open_toi", dark, false, DockPos(-1, 0.5f))
    @Test fun foldedDark() = dock("06_folded_toi", dark, true, DockPos(DockPos.TOP, 0.5f))
    @Test fun typingSticky() = typing("07_type_sticky", light, "sticky", listOf(formula, sticky)) { text.text(0, 5, Float.NaN, 0f); text.typed("Hỏi cô Hường về đề cương\nMang máy tính\nChép lại bài 12") }
    @Test fun typingNewSticky() = typing("08_new_sticky_low", dim, "sticky", listOf(formula, sticky)) { text.sticky(0, 200f, 720f) }
    @Test fun typingText() = typing("09_type_text", dark, "text", listOf(sticky)) { text.text(0, 0L, 60f, 300f); text.typed("Gia tốc cực đại khi vật ở biên, vận tốc cực đại ở vị trí cân bằng") }
    @Test fun typingNewText() = typing("10_new_text", light, "text", listOf(sticky)) { text.text(0, 0L, 60f, 300f) }
    @Test fun typingNode() {
        val root = MindNode.create(1, 130f, 300f, "Dao động cơ", 0xFFFFD6A5.toInt(), 0L)
        typing("11_type_node", light, "mind", listOf(root, MindNode.create(2, 330f, 300f, "Con lắc lò xo", 0xFFB5F0D2.toInt(), 1L))) { text.mind(0, 1L, 0f, 0f); text.typed("Con lắc đơn và biên độ góc nhỏ") }
    }
}
