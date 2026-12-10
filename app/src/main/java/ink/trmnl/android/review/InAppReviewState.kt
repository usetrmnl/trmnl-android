package ink.trmnl.android.review

/**
 * Persisted state used to determine whether the user is eligible for an in-app review prompt.
 *
 * @property successfulRefreshCount Total number of successful display refreshes completed.
 * @property firstSuccessfulRefreshEpochMs Epoch millis of the first successful refresh (`0L` if none yet).
 * @property lastReviewPromptEpochMs Epoch millis of the most recent review prompt (`0L` if never prompted).
 * @property lastReviewPromptVersionCode App `versionCode` when the user was last prompted (`0` if never prompted).
 */
data class InAppReviewState(
    val successfulRefreshCount: Int = 0,
    val firstSuccessfulRefreshEpochMs: Long = 0L,
    val lastReviewPromptEpochMs: Long = 0L,
    val lastReviewPromptVersionCode: Int = 0,
)
