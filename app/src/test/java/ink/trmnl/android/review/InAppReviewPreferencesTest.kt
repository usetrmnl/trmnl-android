package ink.trmnl.android.review

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class InAppReviewPreferencesTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createPreferences(scope: TestScope): InAppReviewPreferences {
        val dataStore =
            PreferenceDataStoreFactory.create(
                scope = scope.backgroundScope,
                produceFile = { File(tempFolder.newFolder(), "test_in_app_review.preferences_pb") },
            )
        return InAppReviewPreferences(dataStore)
    }

    @Test
    fun `default state is zeroed`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefs = createPreferences(this)

            val state = prefs.getState()

            assertThat(state).isEqualTo(InAppReviewState())
        }

    @Test
    fun `recordSuccessfulRefresh increments count and preserves first timestamp`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefs = createPreferences(this)

            prefs.recordSuccessfulRefresh(nowEpochMs = 1_000L)
            prefs.recordSuccessfulRefresh(nowEpochMs = 2_000L)
            prefs.recordSuccessfulRefresh(nowEpochMs = 3_000L)

            val state = prefs.getState()

            assertThat(state.successfulRefreshCount).isEqualTo(3)
            assertThat(state.firstSuccessfulRefreshEpochMs).isEqualTo(1_000L)
        }

    @Test
    fun `recordReviewPrompted persists prompt metadata without altering refresh count`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefs = createPreferences(this)
            prefs.recordSuccessfulRefresh(nowEpochMs = 1_000L)

            prefs.recordReviewPrompted(versionCode = 40, nowEpochMs = 9_000L)

            val state = prefs.getState()

            assertThat(state.successfulRefreshCount).isEqualTo(1)
            assertThat(state.firstSuccessfulRefreshEpochMs).isEqualTo(1_000L)
            assertThat(state.lastReviewPromptVersionCode).isEqualTo(40)
            assertThat(state.lastReviewPromptEpochMs).isEqualTo(9_000L)
        }

    @Test
    fun `recordSuccessfulRefresh and recordReviewPrompted work with default timestamps`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefs = createPreferences(this)

            prefs.recordSuccessfulRefresh()
            prefs.recordReviewPrompted(versionCode = 41)

            val state = prefs.getState()

            assertThat(state.successfulRefreshCount).isEqualTo(1)
            assertThat(state.firstSuccessfulRefreshEpochMs).isGreaterThan(0L)
            assertThat(state.lastReviewPromptVersionCode).isEqualTo(41)
            assertThat(state.lastReviewPromptEpochMs).isGreaterThan(0L)
        }

    @Test
    fun `stateFlow emits default state on IOException`() =
        runTest(UnconfinedTestDispatcher()) {
            val failingDataStore =
                mockk<DataStore<Preferences>> {
                    every { data } returns flow { throw IOException("disk read error") }
                }
            val prefs = InAppReviewPreferences(failingDataStore)

            val state = prefs.getState()

            assertThat(state).isEqualTo(InAppReviewState())
        }

    @Test(expected = IllegalStateException::class)
    fun `stateFlow rethrows non-IOException errors`() =
        runTest(UnconfinedTestDispatcher()) {
            val failingDataStore =
                mockk<DataStore<Preferences>> {
                    every { data } returns flow { throw IllegalStateException("unexpected error") }
                }
            val prefs = InAppReviewPreferences(failingDataStore)

            prefs.getState()
        }
}
