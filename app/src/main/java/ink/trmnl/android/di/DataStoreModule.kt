package ink.trmnl.android.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.Qualifier
import dev.zacsweers.metro.SingleIn
import ink.trmnl.android.data.log.TrmnlRefreshLogSerializer
import ink.trmnl.android.data.log.TrmnlRefreshLogs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Qualifier for the Preferences [DataStore] backing in-app review tracking.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class InAppReviewDataStore

@ContributesTo(AppScope::class)
@BindingContainer
interface DataStoreModule {
    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun provideActivityLogDataStore(
            @ApplicationContext context: Context,
        ): DataStore<TrmnlRefreshLogs> =
            DataStoreFactory.create(
                serializer = TrmnlRefreshLogSerializer,
                produceFile = { context.dataStoreFile("trmnl_activity_logs.json") },
                corruptionHandler = null,
                scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            )

        @Provides
        @SingleIn(AppScope::class)
        @InAppReviewDataStore
        fun provideInAppReviewDataStore(
            @ApplicationContext context: Context,
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                produceFile = { context.preferencesDataStoreFile("trmnl_in_app_review_store") },
            )
    }
}
