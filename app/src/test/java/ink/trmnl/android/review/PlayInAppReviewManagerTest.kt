package ink.trmnl.android.review

import android.app.Activity
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import ink.trmnl.android.data.TrmnlDeviceConfigDataStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class PlayInAppReviewManagerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val activity: Activity = mockk(relaxed = true)
    private val eligibilityChecker = InAppReviewEligibilityChecker()
    private val baseTimeMs = 1_700_000_000_000L
    private val eligibleTimeMs = baseTimeMs + TimeUnit.DAYS.toMillis(8)

    private fun createPreferences(scope: TestScope): InAppReviewPreferences {
        val dataStore =
            PreferenceDataStoreFactory.create(
                scope = scope.backgroundScope,
                produceFile = { File(tempFolder.newFolder(), "manager_in_app_review.preferences_pb") },
            )
        return InAppReviewPreferences(dataStore)
    }

    private fun mockConfigStore(token: String?): TrmnlDeviceConfigDataStore =
        mockk {
            every { accessTokenFlow } returns flowOf(token)
        }

    @Test
    fun `does not launch review flow when user has no valid token`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefs = createPreferences(this)
            repeat(5) { prefs.recordSuccessfulRefresh(baseTimeMs) }
            var launchCount = 0

            val manager =
                PlayInAppReviewManager(
                    reviewPreferences = prefs,
                    deviceConfigDataStore = mockConfigStore(token = null),
                    eligibilityChecker = eligibilityChecker,
                    reviewFlowLauncher = { launchCount++ },
                    currentVersionCodeProvider = { 40 },
                    clock = { eligibleTimeMs },
                )

            val launched = manager.requestReviewIfEligible(activity)

            assertThat(launched).isFalse()
            assertThat(launchCount).isEqualTo(0)
            assertThat(prefs.getState().lastReviewPromptEpochMs).isEqualTo(0L)
        }

    @Test
    fun `launches review flow once when eligible and records prompt`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefs = createPreferences(this)
            repeat(5) { prefs.recordSuccessfulRefresh(baseTimeMs) }
            var launchCount = 0

            val manager =
                PlayInAppReviewManager(
                    reviewPreferences = prefs,
                    deviceConfigDataStore = mockConfigStore(token = "valid-token"),
                    eligibilityChecker = eligibilityChecker,
                    reviewFlowLauncher = { launchCount++ },
                    currentVersionCodeProvider = { 40 },
                    clock = { eligibleTimeMs },
                )

            val firstResult = manager.requestReviewIfEligible(activity)
            val secondResult = manager.requestReviewIfEligible(activity)

            assertThat(firstResult).isTrue()
            assertThat(secondResult).isFalse()
            assertThat(launchCount).isEqualTo(1)
            assertThat(prefs.getState().lastReviewPromptVersionCode).isEqualTo(40)
            assertThat(prefs.getState().lastReviewPromptEpochMs).isEqualTo(eligibleTimeMs)
        }

    @Test
    fun `fails gracefully without crashing on non-Play devices`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefs = createPreferences(this)
            repeat(5) { prefs.recordSuccessfulRefresh(baseTimeMs) }

            val manager =
                PlayInAppReviewManager(
                    reviewPreferences = prefs,
                    deviceConfigDataStore = mockConfigStore(token = "valid-token"),
                    eligibilityChecker = eligibilityChecker,
                    reviewFlowLauncher = { throw IllegalStateException("Google Play Services unavailable") },
                    currentVersionCodeProvider = { 40 },
                    clock = { eligibleTimeMs },
                )

            val launched = manager.requestReviewIfEligible(activity)

            assertThat(launched).isFalse()
            assertThat(prefs.getState().lastReviewPromptEpochMs).isEqualTo(0L)
        }
}
