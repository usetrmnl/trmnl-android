package ink.trmnl.android.di

import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import ink.trmnl.android.data.TrmnlDeviceConfigDataStore
import ink.trmnl.android.review.InAppReviewEligibilityChecker
import ink.trmnl.android.review.InAppReviewManager
import ink.trmnl.android.review.InAppReviewPreferences
import ink.trmnl.android.review.PlayInAppReviewManager

@ContributesTo(AppScope::class)
interface InAppReviewModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideInAppReviewManager(
        reviewPreferences: InAppReviewPreferences,
        deviceConfigDataStore: TrmnlDeviceConfigDataStore,
        eligibilityChecker: InAppReviewEligibilityChecker,
    ): InAppReviewManager =
        PlayInAppReviewManager(
            reviewPreferences = reviewPreferences,
            deviceConfigDataStore = deviceConfigDataStore,
            eligibilityChecker = eligibilityChecker,
        )
}
