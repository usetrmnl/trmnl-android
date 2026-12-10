package ink.trmnl.android.review

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.concurrent.TimeUnit

class InAppReviewEligibilityCheckerTest {
    private val checker = InAppReviewEligibilityChecker()

    private val baseTimeMs = 1_700_000_000_000L
    private val sevenDaysMs = TimeUnit.DAYS.toMillis(7)
    private val ninetyDaysMs = TimeUnit.DAYS.toMillis(90)

    @Test
    fun `ineligible when device has no valid config`() {
        val state =
            InAppReviewState(
                successfulRefreshCount = 10,
                firstSuccessfulRefreshEpochMs = baseTimeMs,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = false,
                currentVersionCode = 40,
                nowEpochMs = baseTimeMs + sevenDaysMs,
            )

        assertThat(eligible).isFalse()
    }

    @Test
    fun `ineligible when successful refresh count is below threshold`() {
        val state =
            InAppReviewState(
                successfulRefreshCount = InAppReviewEligibilityChecker.MIN_SUCCESSFUL_REFRESHES - 1,
                firstSuccessfulRefreshEpochMs = baseTimeMs,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = true,
                currentVersionCode = 40,
                nowEpochMs = baseTimeMs + sevenDaysMs,
            )

        assertThat(eligible).isFalse()
    }

    @Test
    fun `ineligible when first refresh timestamp is missing`() {
        val state =
            InAppReviewState(
                successfulRefreshCount = 5,
                firstSuccessfulRefreshEpochMs = 0L,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = true,
                currentVersionCode = 40,
                nowEpochMs = baseTimeMs + sevenDaysMs,
            )

        assertThat(eligible).isFalse()
    }

    @Test
    fun `ineligible when fewer than 7 days have elapsed since first refresh`() {
        val state =
            InAppReviewState(
                successfulRefreshCount = 5,
                firstSuccessfulRefreshEpochMs = baseTimeMs,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = true,
                currentVersionCode = 40,
                nowEpochMs = baseTimeMs + sevenDaysMs - 1L,
            )

        assertThat(eligible).isFalse()
    }

    @Test
    fun `eligible when all first-time thresholds are met`() {
        val state =
            InAppReviewState(
                successfulRefreshCount = InAppReviewEligibilityChecker.MIN_SUCCESSFUL_REFRESHES,
                firstSuccessfulRefreshEpochMs = baseTimeMs,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = true,
                currentVersionCode = 40,
                nowEpochMs = baseTimeMs + sevenDaysMs,
            )

        assertThat(eligible).isTrue()
    }

    @Test
    fun `ineligible when already prompted on current version even after cooldown`() {
        val firstPromptTime = baseTimeMs + sevenDaysMs
        val state =
            InAppReviewState(
                successfulRefreshCount = 20,
                firstSuccessfulRefreshEpochMs = baseTimeMs,
                lastReviewPromptEpochMs = firstPromptTime,
                lastReviewPromptVersionCode = 40,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = true,
                currentVersionCode = 40,
                nowEpochMs = firstPromptTime + ninetyDaysMs + TimeUnit.DAYS.toMillis(10),
            )

        assertThat(eligible).isFalse()
    }

    @Test
    fun `ineligible when prompted on older version within 90-day cooldown`() {
        val firstPromptTime = baseTimeMs + sevenDaysMs
        val state =
            InAppReviewState(
                successfulRefreshCount = 20,
                firstSuccessfulRefreshEpochMs = baseTimeMs,
                lastReviewPromptEpochMs = firstPromptTime,
                lastReviewPromptVersionCode = 39,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = true,
                currentVersionCode = 40,
                nowEpochMs = firstPromptTime + ninetyDaysMs - 1L,
            )

        assertThat(eligible).isFalse()
    }

    @Test
    fun `eligible when prompted on older version and 90-day cooldown has elapsed`() {
        val firstPromptTime = baseTimeMs + sevenDaysMs
        val state =
            InAppReviewState(
                successfulRefreshCount = 20,
                firstSuccessfulRefreshEpochMs = baseTimeMs,
                lastReviewPromptEpochMs = firstPromptTime,
                lastReviewPromptVersionCode = 39,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = true,
                currentVersionCode = 40,
                nowEpochMs = firstPromptTime + ninetyDaysMs,
            )

        assertThat(eligible).isTrue()
    }

    @Test
    fun `eligible when currentVersionCode is zero and never prompted`() {
        val state =
            InAppReviewState(
                successfulRefreshCount = InAppReviewEligibilityChecker.MIN_SUCCESSFUL_REFRESHES,
                firstSuccessfulRefreshEpochMs = baseTimeMs,
            )

        val eligible =
            checker.isEligible(
                state = state,
                hasValidConfig = true,
                currentVersionCode = 0,
                nowEpochMs = baseTimeMs + sevenDaysMs,
            )

        assertThat(eligible).isTrue()
    }
}
