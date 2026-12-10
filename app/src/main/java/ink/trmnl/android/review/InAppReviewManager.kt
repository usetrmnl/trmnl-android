package ink.trmnl.android.review

import android.app.Activity
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import ink.trmnl.android.BuildConfig
import ink.trmnl.android.data.TrmnlDeviceConfigDataStore
import ink.trmnl.android.di.AppScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Coordinates eligibility checks and launching the Google Play In-App Review flow.
 */
interface InAppReviewManager {
    /**
     * Checks whether the user is eligible for an in-app review and, if so, requests and launches
     * the Google Play review sheet.
     *
     * Always fails gracefully (never crashes) on devices without Google Play Services or when
     * sideloaded.
     *
     * @return `true` if the review flow was requested and launched, `false` otherwise.
     */
    suspend fun requestReviewIfEligible(activity: Activity): Boolean
}

/**
 * Default [InAppReviewManager] backed by Google Play Core's In-App Review API.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class PlayInAppReviewManager internal constructor(
    private val reviewPreferences: InAppReviewPreferences,
    private val deviceConfigDataStore: TrmnlDeviceConfigDataStore,
    private val eligibilityChecker: InAppReviewEligibilityChecker,
    private val reviewFlowLauncher: suspend (Activity) -> Unit = ::launchGooglePlayReviewFlow,
    private val currentVersionCodeProvider: () -> Int = { BuildConfig.VERSION_CODE },
    private val clock: () -> Long = { System.currentTimeMillis() },
) : InAppReviewManager {
    @Inject
    constructor(
        reviewPreferences: InAppReviewPreferences,
        deviceConfigDataStore: TrmnlDeviceConfigDataStore,
        eligibilityChecker: InAppReviewEligibilityChecker,
    ) : this(
        reviewPreferences = reviewPreferences,
        deviceConfigDataStore = deviceConfigDataStore,
        eligibilityChecker = eligibilityChecker,
        reviewFlowLauncher = ::launchGooglePlayReviewFlow,
    )

    private val isRequestInFlight = AtomicBoolean(false)

    override suspend fun requestReviewIfEligible(activity: Activity): Boolean {
        if (!isRequestInFlight.compareAndSet(false, true)) {
            return false
        }

        return try {
            val now = clock()
            val versionCode = currentVersionCodeProvider()
            val hasValidConfig = !deviceConfigDataStore.accessTokenFlow.firstOrNull().isNullOrBlank()
            val state = reviewPreferences.getState()

            if (!eligibilityChecker.isEligible(
                    state = state,
                    hasValidConfig = hasValidConfig,
                    currentVersionCode = versionCode,
                    nowEpochMs = now,
                )
            ) {
                return false
            }

            Timber.d("User is eligible for in-app review; launching Play review flow")
            reviewFlowLauncher(activity)
            reviewPreferences.recordReviewPrompted(versionCode = versionCode, nowEpochMs = now)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "In-app review flow unavailable or failed (e.g., non-Play device)")
            false
        } finally {
            isRequestInFlight.set(false)
        }
    }

    companion object {
        private suspend fun launchGooglePlayReviewFlow(activity: Activity) {
            val reviewManager = ReviewManagerFactory.create(activity)
            val reviewInfo = reviewManager.requestReview()
            reviewManager.launchReview(activity, reviewInfo)
        }
    }
}
