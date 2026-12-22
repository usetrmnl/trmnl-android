package ink.trmnl.android.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.zacsweers.metro.Inject
import ink.trmnl.android.MainActivity
import ink.trmnl.android.data.EMPTY_STATE_IMAGE_FILENAME
import ink.trmnl.android.data.ImageMetadataStore
import ink.trmnl.android.data.TrmnlDeviceConfigDataStore
import ink.trmnl.android.data.TrmnlDisplayInfo
import ink.trmnl.android.data.TrmnlDisplayRepository
import ink.trmnl.android.data.log.TrmnlRefreshLogManager
import ink.trmnl.android.di.WorkerModule
import ink.trmnl.android.model.TrmnlDeviceConfig
import ink.trmnl.android.model.shouldAdvancePlaylist
import ink.trmnl.android.review.InAppReviewPreferences
import ink.trmnl.android.ui.display.TrmnlMirrorDisplayScreen
import ink.trmnl.android.util.isHttpError
import ink.trmnl.android.util.isHttpOk
import ink.trmnl.android.util.isRateLimitError
import ink.trmnl.android.work.RefreshWorkResult.FAILURE
import ink.trmnl.android.work.RefreshWorkResult.SUCCESS
import ink.trmnl.android.work.TrmnlWorkScheduler.Companion.IMAGE_REFRESH_PERIODIC_WORK_TAG
import ink.trmnl.android.work.TrmnlWorkScheduler.Companion.WORK_MANAGER_MINIMUM_INTERVAL_SECONDS
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/**
 * Worker to refresh the image displayed on the TRMNL display.
 *
 * The worker result is observed in [MainActivity] and then updated via the [TrmnlImageUpdateManager].
 * Whenever the image is updated, the [TrmnlImageUpdateManager] will notify the observers.
 * In this case the [TrmnlMirrorDisplayScreen] will recompose and update the image.
 *
 * 📚 See following sequence diagram for flow:
 * - https://github.com/usetrmnl/trmnl-android/blob/main/CONTRIBUTING.md#trmnl-app-image-loading-flow
 *
 * @see TrmnlImageUpdateManager
 * @see TrmnlMirrorDisplayScreen
 */
class TrmnlImageRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
    private val displayRepository: TrmnlDisplayRepository,
    private val trmnlDeviceConfigDataStore: TrmnlDeviceConfigDataStore,
    private val refreshLogManager: TrmnlRefreshLogManager,
    private val trmnlWorkScheduler: TrmnlWorkScheduler,
    private val trmnlImageUpdateManager: TrmnlImageUpdateManager,
    private val imageMetadataStore: ImageMetadataStore,
    private val inAppReviewPreferences: InAppReviewPreferences? = null,
) : CoroutineWorker(appContext, params) {
    companion object {
        private const val TAG = "TrmnlWorker"

        /**
         * Shared mutex to serialize device config lookups, sub-15m freshness checks, network
         * fetches, and result/cache updates (including HTTP 429 handling) across concurrent
         * periodic and one-time worker instances.
         */
        private val refreshMutex = Mutex()

        /** Output data key for [RefreshWorkResult] status (`SUCCESS` / `FAILURE`). */
        const val KEY_REFRESH_RESULT = "refresh_result"

        /** Output data key for the fetched image URL on success. */
        const val KEY_NEW_IMAGE_URL = "new_image_url"

        /** Output data key for the human-readable error message on failure. */
        const val KEY_ERROR_MESSAGE = "error_message"

        /** Output data key for [RefreshWorkType] on failure, used to preserve cached images on periodic errors. */
        const val KEY_REFRESH_WORK_TYPE = "refresh_work_type"

        /** Input data key specifying [RefreshWorkType] (`ONE_TIME` or `PERIODIC`). */
        const val PARAM_REFRESH_WORK_TYPE = "refresh_work_type"

        /** Input data key indicating whether to advance the playlist (`/api/display`) or mirror (`/api/current_screen`). */
        const val PARAM_LOAD_NEXT_PLAYLIST_DISPLAY_IMAGE = "load_next_playlist_image"

        /** Input data key for an optional special function trigger sent on `/api/display` via `Special-Function` header. */
        const val PARAM_SPECIAL_FUNCTION = "special_function"
    }

    override suspend fun doWork(): Result {
        Timber.tag(TAG).d("Starting image refresh work ($tags)")

        // Get the work type from the input data
        val workTypeValue = inputData.getString(PARAM_REFRESH_WORK_TYPE) ?: RefreshWorkType.ONE_TIME.name
        val loadNextPluginImage = inputData.getBoolean(PARAM_LOAD_NEXT_PLAYLIST_DISPLAY_IMAGE, false)
        val specialFunction = inputData.getString(PARAM_SPECIAL_FUNCTION)

        Timber.tag(TAG).d(
            "Work type: $workTypeValue, loadNextPluginImage: $loadNextPluginImage, specialFunction: $specialFunction",
        )

        // Serialize device config lookup, sub-15m freshness check, API fetch, and result/cache handling
        // across worker instances so concurrent periodic + one-time workers see updated refresh rates,
        // cannot double-advance playlists, and cannot clobber fresh metadata with a late HTTP 429 cache update.
        return refreshMutex.withLock {
            // Get device config inside the lock so a waiting worker sees any refresh-rate/config update
            // persisted by an immediately preceding worker run.
            val deviceConfig: TrmnlDeviceConfig? = trmnlDeviceConfigDataStore.deviceConfigFlow.firstOrNull()

            if (deviceConfig == null) {
                Timber.tag(TAG).w("Device config and token is not set, skipping image refresh")
                refreshLogManager.addFailureLog("No device config with API token found")
                return@withLock Result.failure(
                    workDataOf(
                        KEY_REFRESH_RESULT to FAILURE.name,
                        KEY_ERROR_MESSAGE to "No device config with API token found",
                        KEY_REFRESH_WORK_TYPE to workTypeValue,
                    ),
                )
            }

            // Guard against stale special-function work (e.g. queued/retrying trigger) whose device
            // configuration has since changed to a mode that must not call `/api/display`
            // (TRMNL mirror or BYOD slave). No-op success so the new config's screen is untouched.
            if (specialFunction != null && !deviceConfig.shouldAdvancePlaylist()) {
                Timber.tag(TAG).w(
                    "Skipping special function trigger ($specialFunction): device config no longer " +
                        "uses /api/display (type=${deviceConfig.type}, isMasterDevice=${deviceConfig.isMasterDevice})",
                )
                return@withLock Result.success(
                    workDataOf(KEY_REFRESH_RESULT to SUCCESS.name),
                )
            }

            val intervalSec = deviceConfig.refreshRateSecs
            if (workTypeValue == RefreshWorkType.PERIODIC.name &&
                intervalSec in 1 until WORK_MANAGER_MINIMUM_INTERVAL_SECONDS
            ) {
                val cachedMetadata = imageMetadataStore.imageMetadataFlow.firstOrNull()
                if (cachedMetadata != null && cachedMetadata.url.isNotBlank()) {
                    val isLastFetchSuccess = cachedMetadata.httpStatusCode == null || cachedMetadata.httpStatusCode.isHttpOk()
                    if (isLastFetchSuccess) {
                        val ageMs = System.currentTimeMillis() - cachedMetadata.timestamp
                        val jitterBufferMs = minOf(30_000L, (intervalSec * 1000L) / 4)
                        val minIntervalMs = (intervalSec * 1000L) - jitterBufferMs
                        if (ageMs < minIntervalMs) {
                            Timber.tag(TAG).i(
                                "Skipping duplicate sub-15m periodic refresh: last update was ${ageMs / 1000}s ago " +
                                    "(interval=${intervalSec}s, threshold=${minIntervalMs / 1000}s).",
                            )
                            return@withLock Result.success(
                                workDataOf(
                                    KEY_REFRESH_RESULT to SUCCESS.name,
                                    KEY_NEW_IMAGE_URL to cachedMetadata.url,
                                ),
                            )
                        }
                    }
                }
            }

            // Fetch TRMNL display image - current or next from playlist based on request type
            // The `loadNextPluginImage` parameter is set by TrmnlWorkScheduler based on:
            // - BYOS devices: always true (auto-advance playlist)
            // - BYOD devices: based on isMasterDevice setting (true=master/auto-advance, false=slave/mirror)
            // - TRMNL devices: always false (mirror current display)
            // A special function trigger always uses `/api/display` since the `Special-Function`
            // header is only supported on that endpoint.
            // See https://github.com/usetrmnl/trmnl-android/issues/190
            // See https://discord.com/channels/1281055965508141100/1331360842809348106/1382865608236077086
            val trmnlDisplayInfo: TrmnlDisplayInfo =
                if (loadNextPluginImage || specialFunction != null) {
                    displayRepository.getNextDisplayData(deviceConfig, specialFunction)
                } else {
                    displayRepository.getCurrentDisplayData(deviceConfig)
                }

            // Check for rate limit errors (HTTP 429) - should retry with exponential backoff
            if (trmnlDisplayInfo.status.isRateLimitError()) {
                // NOTE: This usually happens for current display API. See details below:
                // - https://discord.com/channels/1281055965508141100/1336424981495676978/1429827943902744618
                Timber.tag(TAG).w("Rate limit exceeded (HTTP 429), will retry with exponential backoff")
                refreshLogManager.addFailureLog(
                    error = "Rate limit exceeded (HTTP 429) - Too many requests. Will retry automatically.",
                    httpResponseMetadata = trmnlDisplayInfo.httpResponseMetadata,
                )

                // Show cached image during retry to improve UX
                // Instead of showing a loading spinner for 30+ seconds, display the last successful image
                // See https://github.com/usetrmnl/trmnl-android/issues/195
                val cachedMetadata = imageMetadataStore.imageMetadataFlow.firstOrNull()
                if (cachedMetadata != null && cachedMetadata.url.isNotBlank()) {
                    Timber.tag(TAG).i("Showing cached image during rate limit retry: ${cachedMetadata.url}")

                    // Update cache with 429 status to signal rate limit to UI
                    imageMetadataStore.saveImageMetadata(
                        imageUrl = cachedMetadata.url,
                        refreshIntervalSec = cachedMetadata.refreshIntervalSecs,
                        httpStatusCode = 429,
                    )

                    trmnlImageUpdateManager.updateImage(
                        imageUrl = cachedMetadata.url,
                        refreshIntervalSecs = cachedMetadata.refreshIntervalSecs,
                        errorMessage = null,
                    )
                } else {
                    Timber.tag(TAG).w("No cached image available to show during rate limit retry")
                }

                // Return retry() to let WorkManager handle exponential backoff
                return@withLock Result.retry()
            }

            // Check for other errors
            if (trmnlDisplayInfo.status.isHttpError()) {
                Timber.tag(TAG).w("Failed to fetch display data: ${trmnlDisplayInfo.error}")
                refreshLogManager.addFailureLog(
                    error = trmnlDisplayInfo.error ?: "Unknown server error",
                    httpResponseMetadata = trmnlDisplayInfo.httpResponseMetadata,
                )
                return@withLock Result.failure(
                    workDataOf(
                        KEY_REFRESH_RESULT to FAILURE.name,
                        KEY_ERROR_MESSAGE to (trmnlDisplayInfo.error ?: "Unknown server error"),
                        KEY_REFRESH_WORK_TYPE to workTypeValue,
                    ),
                )
            }

            val isSpecialFunctionTrigger = specialFunction != null
            val isSuccessfulResponse = trmnlDisplayInfo.status.isHttpOk()
            // A special-function trigger can return:
            // - an `empty_state` placeholder before the rendered screen is ready (e.g. identify), or
            // - no image at all for action-only responses (e.g. send_to_me, sleep, add_wifi).
            // Both are successful trigger acknowledgements that must keep the current screen visible.
            val isSpecialFunctionPlaceholder =
                isSpecialFunctionTrigger &&
                    isSuccessfulResponse &&
                    trmnlDisplayInfo.imageFileName.equals(EMPTY_STATE_IMAGE_FILENAME, ignoreCase = true)
            val isImageFreeSpecialFunctionResponse =
                isSpecialFunctionTrigger &&
                    isSuccessfulResponse &&
                    trmnlDisplayInfo.imageUrl.isEmpty()
            val isAcceptedSpecialFunctionResponse = isSpecialFunctionPlaceholder || isImageFreeSpecialFunctionResponse

            // Check if image URL is valid for regular refresh responses
            if (!isAcceptedSpecialFunctionResponse &&
                (trmnlDisplayInfo.imageUrl.isEmpty() || !isSuccessfulResponse)
            ) {
                Timber.tag(TAG).w("No image URL provided in response. ${trmnlDisplayInfo.error}")
                refreshLogManager.addFailureLog(
                    error = "No image URL provided in response. ${trmnlDisplayInfo.error}",
                    httpResponseMetadata = trmnlDisplayInfo.httpResponseMetadata,
                )
                return@withLock Result.failure(
                    workDataOf(
                        KEY_REFRESH_RESULT to FAILURE.name,
                        KEY_ERROR_MESSAGE to "No image URL provided in response. ${trmnlDisplayInfo.error}",
                        KEY_REFRESH_WORK_TYPE to workTypeValue,
                    ),
                )
            }

            // Persist the configured special function reported by the server so the overlay can show it.
            // Only the response's `special_function` field represents the device's configured setting;
            // `action` describes what the server executed for this request and must not be stored as the
            // configured value. When `special_function` is absent (trigger or `/api/current_screen`
            // responses), leave the last known configured value unchanged.
            trmnlDisplayInfo.specialFunction?.let { configuredSpecialFunction ->
                trmnlDeviceConfigDataStore.saveSpecialFunction(configuredSpecialFunction)
            }

            // Apply refresh-rate changes for all successful responses, including accepted special-function
            // triggers (e.g. `refresh` may ask for a shorter follow-up interval, `sleep` for a longer one).
            adaptRefreshRateIfNeeded(trmnlDisplayInfo.refreshIntervalSeconds)

            // ✅ Log success (also for accepted special-function trigger acknowledgements)
            refreshLogManager.addSuccessLog(
                trmnlDeviceType = deviceConfig.type,
                imageUrl = trmnlDisplayInfo.imageUrl,
                imageName = trmnlDisplayInfo.imageFileName,
                refreshIntervalSeconds = trmnlDisplayInfo.refreshIntervalSeconds,
                imageRefreshWorkType = workTypeValue,
                httpResponseMetadata = trmnlDisplayInfo.httpResponseMetadata,
            )

            if (isAcceptedSpecialFunctionResponse) {
                Timber.tag(TAG).i(
                    if (isSpecialFunctionPlaceholder) {
                        "Special function trigger accepted with placeholder screen " +
                            "(${trmnlDisplayInfo.imageFileName}); keeping current image"
                    } else {
                        "Special function trigger accepted without replacement image; keeping current image"
                    },
                )
                return@withLock Result.success(
                    workDataOf(KEY_REFRESH_RESULT to SUCCESS.name),
                )
            }

            runCatching {
                inAppReviewPreferences?.recordSuccessfulRefresh()
            }.onFailure { e ->
                Timber.tag(TAG).w(e, "Failed to record successful refresh for in-app review tracking")
            }

            // NOTE: Image metadata caching is handled automatically by `TrmnlDisplayRepository`
            // when the API call succeeds, so we don't need to save it again here.
            // See https://github.com/usetrmnl/trmnl-android/issues/195

            // Workaround for periodic work not updating correctly (might be because of 🐛 bug in library)
            conditionallyUpdateImageForPeriodicWork(tags, trmnlDisplayInfo.imageUrl, trmnlDisplayInfo.refreshIntervalSeconds)

            Timber.tag(TAG).i("Image refresh successful for work($tags), got new URL: ${trmnlDisplayInfo.imageUrl}")
            Result.success(
                workDataOf(
                    KEY_REFRESH_RESULT to SUCCESS.name,
                    KEY_NEW_IMAGE_URL to trmnlDisplayInfo.imageUrl,
                ),
            )
        }
    }

    /**
     * Persists a server-provided refresh rate and reschedules periodic work when it changes.
     */
    private suspend fun adaptRefreshRateIfNeeded(refreshRate: Long?) {
        refreshRate?.let { newRefreshRateSec ->
            if (trmnlDeviceConfigDataStore.shouldUpdateRefreshRate(newRefreshRateSec)) {
                Timber.tag(TAG).d("Refresh rate changed, updating periodic work and saving new rate")
                trmnlDeviceConfigDataStore.saveRefreshRateSeconds(newRefreshRateSec)
                trmnlWorkScheduler.scheduleImageRefreshWork(newRefreshRateSec)
            } else {
                Timber.tag(TAG).d("Refresh rate is unchanged, not updating")
            }
        }
    }

    /**
     * There is potentially a bug where periodic work is not updated correctly.
     * This function will check if the image URL is different from the one in the store.
     *
     * https://stackoverflow.com/questions/51476480/workstatus-observer-always-in-enqueued-state
     */
    private fun conditionallyUpdateImageForPeriodicWork(
        tags: Set<String>,
        imageUrl: String,
        refreshIntervalSecs: Long?,
    ) {
        if (tags.contains(IMAGE_REFRESH_PERIODIC_WORK_TAG)) {
            Timber.tag(TAG).d("Periodic work detected, updating image URL from result")
            trmnlImageUpdateManager.updateImage(imageUrl, refreshIntervalSecs)
        }
    }

    /**
     * Factory class for creating instances of [TrmnlImageRefreshWorker] with additional dependency using DI.
     *
     * @see TrmnlWorkerFactory
     * @see WorkerModule
     */
    @Inject
    class Factory(
        private val displayRepository: TrmnlDisplayRepository,
        private val trmnlDeviceConfigDataStore: TrmnlDeviceConfigDataStore,
        private val refreshLogManager: TrmnlRefreshLogManager,
        private val trmnlWorkScheduler: TrmnlWorkScheduler,
        private val trmnlImageUpdateManager: TrmnlImageUpdateManager,
        private val imageMetadataStore: ImageMetadataStore,
        private val inAppReviewPreferences: InAppReviewPreferences,
    ) {
        fun create(
            appContext: Context,
            params: WorkerParameters,
        ): TrmnlImageRefreshWorker =
            TrmnlImageRefreshWorker(
                appContext = appContext,
                params = params,
                displayRepository = displayRepository,
                trmnlDeviceConfigDataStore = trmnlDeviceConfigDataStore,
                refreshLogManager = refreshLogManager,
                trmnlWorkScheduler = trmnlWorkScheduler,
                trmnlImageUpdateManager = trmnlImageUpdateManager,
                imageMetadataStore = imageMetadataStore,
                inAppReviewPreferences = inAppReviewPreferences,
            )
    }
}
