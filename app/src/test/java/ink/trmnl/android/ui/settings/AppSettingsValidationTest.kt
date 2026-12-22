package ink.trmnl.android.ui.settings

import com.google.common.truth.Truth.assertThat
import ink.trmnl.android.data.AppConfig.DEFAULT_REFRESH_INTERVAL_SEC
import ink.trmnl.android.data.TrmnlDeviceConfigDataStore
import ink.trmnl.android.data.TrmnlDisplayInfo
import ink.trmnl.android.model.TrmnlDeviceConfig
import ink.trmnl.android.model.TrmnlDeviceType
import ink.trmnl.android.ui.settings.AppSettingsScreen.ValidationResult.Success
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AppSettingsValidationTest {
    private val testConfig =
        TrmnlDeviceConfig(
            type = TrmnlDeviceType.BYOD,
            apiBaseUrl = "https://trmnl.com/",
            apiAccessToken = "test-token",
            refreshRateSecs = 300L,
            isMasterDevice = true,
        )

    @Test
    fun `validationSuccessFromDisplayInfo preserves response details and special function`() {
        val response =
            TrmnlDisplayInfo(
                status = 200,
                trmnlDeviceType = TrmnlDeviceType.BYOD,
                imageUrl = "https://trmnl.com/image.png",
                imageFileName = "image.png",
                refreshIntervalSeconds = 300L,
                specialFunction = "identify",
            )

        val result = validationSuccessFromDisplayInfo(response)

        assertThat(result.imageUrl).isEqualTo("https://trmnl.com/image.png")
        assertThat(result.refreshRateSecs).isEqualTo(300L)
        assertThat(result.specialFunction).isEqualTo("identify")
    }

    @Test
    fun `validationSuccessFromDisplayInfo falls back to default refresh interval and null special function`() {
        val response =
            TrmnlDisplayInfo(
                status = 200,
                trmnlDeviceType = TrmnlDeviceType.TRMNL,
                imageUrl = "https://trmnl.com/image.png",
                imageFileName = "image.png",
                refreshIntervalSeconds = null,
                specialFunction = null,
            )

        val result = validationSuccessFromDisplayInfo(response)

        assertThat(result.refreshRateSecs).isEqualTo(DEFAULT_REFRESH_INTERVAL_SEC)
        assertThat(result.specialFunction).isNull()
    }

    @Test
    fun `saveValidatedConfig saves special function after device config`() =
        runTest {
            val store = mockk<TrmnlDeviceConfigDataStore>(relaxed = true)
            val validation = Success(imageUrl = "https://trmnl.com/image.png", refreshRateSecs = 300L, specialFunction = "identify")

            store.saveValidatedConfig(config = testConfig, validation = validation)

            coVerifyOrder {
                store.saveDeviceConfig(testConfig)
                store.saveSpecialFunction("identify")
            }
        }

    @Test
    fun `saveValidatedConfig does not save special function when validation has none`() =
        runTest {
            val store = mockk<TrmnlDeviceConfigDataStore>(relaxed = true)
            val validation = Success(imageUrl = "https://trmnl.com/image.png", refreshRateSecs = 300L, specialFunction = null)

            store.saveValidatedConfig(config = testConfig, validation = validation)

            coVerify { store.saveDeviceConfig(testConfig) }
            coVerify(exactly = 0) { store.saveSpecialFunction(any()) }
        }
}
