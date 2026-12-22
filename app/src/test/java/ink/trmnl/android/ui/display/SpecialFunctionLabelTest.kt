package ink.trmnl.android.ui.display

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SpecialFunctionLabelTest {
    @Test
    fun `specialFunctionLabel maps known special functions to friendly labels`() {
        assertThat(specialFunctionLabel("identify")).isEqualTo("Identify")
        assertThat(specialFunctionLabel("sleep")).isEqualTo("Sleep")
        assertThat(specialFunctionLabel("add_wifi")).isEqualTo("Add Wi-Fi")
        assertThat(specialFunctionLabel("restart_playlist")).isEqualTo("Restart Playlist")
        assertThat(specialFunctionLabel("rewind")).isEqualTo("Rewind")
        assertThat(specialFunctionLabel("send_to_me")).isEqualTo("Send to Me")
        assertThat(specialFunctionLabel("guest_mode")).isEqualTo("Guest Mode")
        assertThat(specialFunctionLabel("refresh")).isEqualTo("Refresh")
        assertThat(specialFunctionLabel("toggle_hold")).isEqualTo("Toggle Repeat Screen")
    }

    @Test
    fun `specialFunctionLabel handles case and surrounding whitespace`() {
        assertThat(specialFunctionLabel("  Identify  ")).isEqualTo("Identify")
        assertThat(specialFunctionLabel("RESTART_PLAYLIST")).isEqualTo("Restart Playlist")
    }

    @Test
    fun `specialFunctionLabel returns null for none, blank, null, or unknown values`() {
        assertThat(specialFunctionLabel(null)).isNull()
        assertThat(specialFunctionLabel("")).isNull()
        assertThat(specialFunctionLabel("   ")).isNull()
        assertThat(specialFunctionLabel("none")).isNull()
        assertThat(specialFunctionLabel("unknown_action")).isNull()
    }
}
