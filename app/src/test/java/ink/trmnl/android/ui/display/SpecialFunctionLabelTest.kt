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

    @Test
    fun `specialFunctionDescription returns official descriptions for all known functions`() {
        val knownFunctions =
            listOf(
                "identify",
                "sleep",
                "add_wifi",
                "restart_playlist",
                "rewind",
                "send_to_me",
                "guest_mode",
                "refresh",
                "toggle_hold",
            )
        knownFunctions.forEach { function ->
            assertThat(specialFunctionDescription(function)).isNotNull()
        }

        assertThat(specialFunctionDescription("identify")).contains("identification screen")
        assertThat(specialFunctionDescription("send_to_me")).contains("Emails")
        assertThat(specialFunctionDescription("guest_mode")).contains("guest")
        assertThat(specialFunctionDescription("refresh")).contains("re-renders")
        assertThat(specialFunctionDescription("  IDENTIFY  ")).contains("identification screen")
    }

    @Test
    fun `specialFunctionDescription returns null for none, blank, null, or unknown values`() {
        assertThat(specialFunctionDescription(null)).isNull()
        assertThat(specialFunctionDescription("")).isNull()
        assertThat(specialFunctionDescription("none")).isNull()
        assertThat(specialFunctionDescription("unknown_action")).isNull()
    }

    @Test
    fun `isFirmwareOnlySpecialFunction is true only for sleep and add_wifi`() {
        assertThat(isFirmwareOnlySpecialFunction("sleep")).isTrue()
        assertThat(isFirmwareOnlySpecialFunction("add_wifi")).isTrue()
        assertThat(isFirmwareOnlySpecialFunction("  ADD_WIFI  ")).isTrue()
        assertThat(isFirmwareOnlySpecialFunction("identify")).isFalse()
        assertThat(isFirmwareOnlySpecialFunction("refresh")).isFalse()
        assertThat(isFirmwareOnlySpecialFunction(null)).isFalse()
    }
}
