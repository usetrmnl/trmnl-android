package ink.trmnl.android.review

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import ink.trmnl.android.di.AppScope
import ink.trmnl.android.di.InAppReviewDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.io.IOException

/**
 * DataStore-backed persistence for tracking in-app review eligibility metrics.
 */
@Inject
@SingleIn(AppScope::class)
class InAppReviewPreferences(
    @InAppReviewDataStore private val dataStore: DataStore<Preferences>,
) {
    companion object {
        private val SUCCESSFUL_REFRESH_COUNT_KEY = intPreferencesKey("successful_refresh_count")
        private val FIRST_SUCCESSFUL_REFRESH_EPOCH_MS_KEY = longPreferencesKey("first_successful_refresh_epoch_ms")
        private val LAST_REVIEW_PROMPT_EPOCH_MS_KEY = longPreferencesKey("last_review_prompt_epoch_ms")
        private val LAST_REVIEW_PROMPT_VERSION_CODE_KEY = intPreferencesKey("last_review_prompt_version_code")
    }

    val stateFlow: Flow<InAppReviewState> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    Timber.w(exception, "Failed to read in-app review preferences; using defaults")
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }.map { prefs ->
                InAppReviewState(
                    successfulRefreshCount = prefs[SUCCESSFUL_REFRESH_COUNT_KEY] ?: 0,
                    firstSuccessfulRefreshEpochMs = prefs[FIRST_SUCCESSFUL_REFRESH_EPOCH_MS_KEY] ?: 0L,
                    lastReviewPromptEpochMs = prefs[LAST_REVIEW_PROMPT_EPOCH_MS_KEY] ?: 0L,
                    lastReviewPromptVersionCode = prefs[LAST_REVIEW_PROMPT_VERSION_CODE_KEY] ?: 0,
                )
            }

    /**
     * Reads the current [InAppReviewState] snapshot.
     */
    suspend fun getState(): InAppReviewState = stateFlow.first()

    /**
     * Records a successful display image refresh, incrementing the counter and capturing
     * the first-refresh timestamp if not yet recorded.
     */
    suspend fun recordSuccessfulRefresh(nowEpochMs: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            val currentCount = prefs[SUCCESSFUL_REFRESH_COUNT_KEY] ?: 0
            prefs[SUCCESSFUL_REFRESH_COUNT_KEY] = currentCount + 1
            if ((prefs[FIRST_SUCCESSFUL_REFRESH_EPOCH_MS_KEY] ?: 0L) == 0L) {
                prefs[FIRST_SUCCESSFUL_REFRESH_EPOCH_MS_KEY] = nowEpochMs
            }
        }
    }

    /**
     * Records that an in-app review prompt was launched for the given [versionCode].
     */
    suspend fun recordReviewPrompted(
        versionCode: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        dataStore.edit { prefs ->
            prefs[LAST_REVIEW_PROMPT_EPOCH_MS_KEY] = nowEpochMs
            prefs[LAST_REVIEW_PROMPT_VERSION_CODE_KEY] = versionCode
        }
    }
}
