package ink.trmnl.android.review

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import ink.trmnl.android.di.AppScope
import java.util.concurrent.TimeUnit

/**
 * Pure, deterministic eligibility rules for deciding when to request a Google Play in-app review.
 *
 * A user is eligible only when ALL of the following hold:
 * 1. The device has a valid TRMNL/BYOD/BYOS configuration.
 * 2. At least [MIN_SUCCESSFUL_REFRESHES] successful display refreshes have completed.
 * 3. At least [MIN_DAYS_SINCE_FIRST_REFRESH] days have elapsed since the first successful refresh.
 * 4. The user has not already been prompted on [currentVersionCode].
 * 5. Either the user has never been prompted, or at least [PROMPT_COOLDOWN_DAYS] days have elapsed
 *    since the last review prompt.
 */
@Inject
@SingleIn(AppScope::class)
class InAppReviewEligibilityChecker {
    companion object {
        const val MIN_SUCCESSFUL_REFRESHES = 5
        const val MIN_DAYS_SINCE_FIRST_REFRESH = 7L
        const val PROMPT_COOLDOWN_DAYS = 90L

        val MIN_MS_SINCE_FIRST_REFRESH = TimeUnit.DAYS.toMillis(MIN_DAYS_SINCE_FIRST_REFRESH)
        val PROMPT_COOLDOWN_MS = TimeUnit.DAYS.toMillis(PROMPT_COOLDOWN_DAYS)
    }

    fun isEligible(
        state: InAppReviewState,
        hasValidConfig: Boolean,
        currentVersionCode: Int,
        nowEpochMs: Long,
    ): Boolean {
        if (!hasValidConfig) return false
        if (state.successfulRefreshCount < MIN_SUCCESSFUL_REFRESHES) return false
        if (state.firstSuccessfulRefreshEpochMs <= 0L) return false

        val elapsedSinceFirstRefresh = nowEpochMs - state.firstSuccessfulRefreshEpochMs
        if (elapsedSinceFirstRefresh < MIN_MS_SINCE_FIRST_REFRESH) return false

        if (state.lastReviewPromptVersionCode == currentVersionCode && currentVersionCode > 0) {
            return false
        }

        if (state.lastReviewPromptEpochMs > 0L) {
            val elapsedSinceLastPrompt = nowEpochMs - state.lastReviewPromptEpochMs
            if (elapsedSinceLastPrompt < PROMPT_COOLDOWN_MS) return false
        }

        return true
    }
}
