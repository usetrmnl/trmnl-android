package ink.trmnl.android.ui.settings

import com.google.common.truth.Truth.assertThat
import com.slack.circuitx.adaptive.ExperimentalCircuitAdaptiveApi
import com.slack.circuitx.adaptive.PaneStyle
import org.junit.Test

@OptIn(ExperimentalCircuitAdaptiveApi::class)
class AppSettingsAdaptiveTest {
    @Test
    fun `app settings screen uses supporting pane style`() {
        assertThat(AppSettingsScreen().paneStyle).isEqualTo(PaneStyle.Supporting)
    }
}
