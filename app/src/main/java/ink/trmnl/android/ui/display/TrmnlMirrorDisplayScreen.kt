package ink.trmnl.android.ui.display

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import coil3.compose.AsyncImage
import coil3.network.HttpException
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.ParcelableScreen
import com.slack.circuitx.adaptive.ExperimentalCircuitAdaptiveApi
import com.slack.circuitx.adaptive.LocalPaneState
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.Inject
import ink.trmnl.android.R
import ink.trmnl.android.data.AppConfig.AUTO_HIDE_APP_CONFIG_WINDOW_MS
import ink.trmnl.android.data.ImageMetadataStore
import ink.trmnl.android.data.TrmnlDeviceConfigDataStore
import ink.trmnl.android.di.AppScope
import ink.trmnl.android.model.shouldAdvancePlaylist
import ink.trmnl.android.network.RateLimitInterceptor
import ink.trmnl.android.review.InAppReviewManager
import ink.trmnl.android.ui.FullScreenMode
import ink.trmnl.android.ui.refreshlog.DisplayRefreshLogScreen
import ink.trmnl.android.ui.settings.AppSettingsScreen
import ink.trmnl.android.util.CoilRequestUtils
import ink.trmnl.android.util.HTTP_429
import ink.trmnl.android.util.ImageSaver
import ink.trmnl.android.util.isScheduledActive
import ink.trmnl.android.util.nextRunTime
import ink.trmnl.android.util.toDisplayString
import ink.trmnl.android.work.Sub15MinRefreshTicker
import ink.trmnl.android.work.TrmnlImageUpdateManager
import ink.trmnl.android.work.TrmnlWorkScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import timber.log.Timber

/**
 * This is the full screen view to show TRMNL's bitmap image for other e-ink display,
 * or any other devices like phone or tablet.
 */
@Parcelize
data object TrmnlMirrorDisplayScreen : ParcelableScreen {
    data class State(
        val imageUrl: String?,
        val overlayControlsVisible: Boolean,
        val nextImageRefreshIn: String,
        val isLoading: Boolean = false,
        val errorMessage: String? = null,
        val saveImageResult: SaveImageResult? = null,
        val rateLimitMessage: String? = null,
        val retryInfo: RetryInfo? = null,
        val configuredRefreshIntervalSec: Long? = null,
        val isPeriodicRefreshScheduled: Boolean = true,
        val canRunSpecialFunction: Boolean = false,
        val configuredSpecialFunction: String? = null,
        val showSpecialFunctionInfo: Boolean = false,
        val specialFunctionFeedback: SnackbarMessage? = null,
        val eventSink: (Event) -> Unit,
    ) : CircuitUiState

    /**
     * Information about an ongoing retry attempt.
     *
     * @param attempt Current retry attempt number (1-indexed)
     * @param maxRetries Maximum number of retries allowed
     * @param delaySeconds Delay in seconds before this retry
     * @param reason Human-readable reason for the retry
     */
    data class RetryInfo(
        val attempt: Int,
        val maxRetries: Int,
        val delaySeconds: Int,
        val reason: String,
    )

    sealed class SaveImageResult {
        data object Success : SaveImageResult()

        data class Error(
            val message: String,
        ) : SaveImageResult()
    }

    /**
     * One-shot snackbar feedback message. [id] lets repeated messages retrigger the snackbar.
     */
    data class SnackbarMessage(
        val id: Long,
        val message: String,
    )

    sealed class Event : CircuitUiEvent {
        data object RefreshCurrentPlaylistItemRequested : Event()

        data object LoadNextPlaylistItemImage : Event()

        data object SpecialFunctionRequested : Event()

        data object SpecialFunctionInfoRequested : Event()

        data object SpecialFunctionInfoDismissed : Event()

        data object ConfigureRequested : Event()

        data object ViewLogsRequested : Event()

        data object BackPressed : Event()

        data object ToggleOverlayControls : Event()

        data object SaveImageRequested : Event()

        data class ImageLoadingError(
            val message: String,
        ) : Event()
    }
}

@AssistedInject
class TrmnlMirrorDisplayPresenter(
    @Assisted private val navigator: Navigator,
    private val trmnlDeviceConfigDataStore: TrmnlDeviceConfigDataStore,
    private val trmnlWorkScheduler: TrmnlWorkScheduler,
    private val imageMetadataStore: ImageMetadataStore,
    private val trmnlImageUpdateManager: TrmnlImageUpdateManager,
    private val rateLimitInterceptor: RateLimitInterceptor,
    private val sub15MinRefreshTicker: Sub15MinRefreshTicker,
    private val inAppReviewManager: InAppReviewManager,
) : Presenter<TrmnlMirrorDisplayScreen.State> {
    @Composable
    override fun present(): TrmnlMirrorDisplayScreen.State {
        var imageUrl by remember { mutableStateOf<String?>(null) }
        var overlayControlsVisible by remember { mutableStateOf(false) }
        var isLoading by remember { mutableStateOf(true) }
        var nextRefreshTime by remember { mutableStateOf("No scheduled work found. Please set API token.") }
        var error by remember { mutableStateOf<String?>(null) }
        var saveImageResult by remember { mutableStateOf<TrmnlMirrorDisplayScreen.SaveImageResult?>(null) }
        var rateLimitMessage by remember { mutableStateOf<String?>(null) }
        var retryInfo by remember { mutableStateOf<TrmnlMirrorDisplayScreen.RetryInfo?>(null) }
        var showSpecialFunctionInfo by remember { mutableStateOf(false) }
        var specialFunctionFeedback by remember { mutableStateOf<TrmnlMirrorDisplayScreen.SnackbarMessage?>(null) }
        val scope = rememberCoroutineScope()
        val context = LocalContext.current

        // Load configured refresh rate in seconds (updated from server or periodic work)
        val configuredRefreshInterval by produceState<Long?>(initialValue = null) {
            trmnlDeviceConfigDataStore.refreshRateSecondsFlow.collect { rate ->
                value = rate
            }
        }

        // Special functions are triggered via the `/api/display` endpoint, so only show the action
        // for device configs that poll it (BYOD master + BYOS).
        val canRunSpecialFunction by produceState(initialValue = false) {
            trmnlDeviceConfigDataStore.deviceConfigFlow.collect { config ->
                value = config.shouldAdvancePlaylist()
            }
        }

        // Last known configured special function reported by `/api/display` (e.g. "identify")
        val configuredSpecialFunction by produceState<String?>(initialValue = null) {
            trmnlDeviceConfigDataStore.specialFunctionFlow.collect { specialFunction ->
                value = specialFunction
            }
        }

        // Collect retry events from RateLimitInterceptor for UI feedback
        LaunchedEffect(Unit) {
            rateLimitInterceptor.retryEvents.collect { event ->
                val reasonText =
                    if (event.reason == ink.trmnl.android.network.RateLimitInterceptor.REASON_RETRY_AFTER_HEADER) {
                        "Server requested"
                    } else {
                        "Rate limited"
                    }
                retryInfo =
                    TrmnlMirrorDisplayScreen.RetryInfo(
                        attempt = event.attempt,
                        maxRetries = event.maxRetries,
                        delaySeconds = (event.delayMs / 1000).toInt(),
                        reason = reasonText,
                    )
                Timber.d("Retry info updated: attempt ${event.attempt}/${event.maxRetries}, delay ${event.delayMs}ms")
            }
        }

        // Monitor image metadata for rate limit status (HTTP 429)
        // Note: With the new RateLimitInterceptor, this flow may not receive HTTP 429
        // since retries are handled transparently at the network layer
        LaunchedEffect(Unit) {
            imageMetadataStore.imageMetadataFlow.collect { metadata ->
                if (metadata?.httpStatusCode == HTTP_429) {
                    rateLimitMessage = "Showing cached image - rate limited by API server. Retrying in background..."
                    Timber.d("Rate limit detected (HTTP 429), showing cached image with notification")
                } else {
                    rateLimitMessage = null
                }
            }
        }

        // Collect updates from the image update manager to get the latest image URL
        // Latest image URL is received from WorkManager work requests.
        LaunchedEffect(Unit) {
            trmnlImageUpdateManager.imageUpdateFlow.collect { imageMetadata ->
                Timber.d("Received new image URL from TRMNL Image Update Manager: $imageMetadata")
                if (imageMetadata != null && imageMetadata.errorMessage == null) {
                    imageUrl = imageMetadata.url
                    isLoading = false
                    error = null
                    retryInfo = null // Clear retry info on successful load
                } else {
                    Timber.w("Failed to get cached image URL from TRMNL Image Update Manager `imageUpdateFlow`")
                    // Keep showing loading state until we have a valid response from the server
                    // Only set error state if we have a non-null imageMetadata with an error
                    if (imageMetadata != null) {
                        isLoading = false
                        error = imageMetadata.errorMessage ?: "An unknown error occurred."
                    }
                }
            }
        }

        // Auto-hide timer for overlay controls (paused while special function info dialog is open)
        LaunchedEffect(overlayControlsVisible, showSpecialFunctionInfo) {
            if (overlayControlsVisible && !showSpecialFunctionInfo) {
                delay(AUTO_HIDE_APP_CONFIG_WINDOW_MS)
                overlayControlsVisible = false
            }
        }

        val isPeriodicRefreshScheduled by produceState(initialValue = false) {
            trmnlWorkScheduler.isImageRefreshWorkScheduled().collect { scheduled ->
                value = scheduled
            }
        }

        val activity = LocalActivity.current as? ComponentActivity
        LaunchedEffect(configuredRefreshInterval, isPeriodicRefreshScheduled) {
            val interval = configuredRefreshInterval
            if (interval != null && sub15MinRefreshTicker.shouldActivate(interval, isPeriodicRefreshScheduled)) {
                sub15MinRefreshTicker.runWhenResumed(
                    lifecycle = activity?.lifecycle,
                    intervalSeconds = interval,
                    isLoading = { isLoading },
                    onRefreshTriggered = {
                        // Keep displaying an existing cached image during automatic refreshes;
                        // only enter the full-screen loading spinner when there is no image to show.
                        if (imageUrl.isNullOrBlank()) {
                            isLoading = true
                        }
                    },
                    onNextRefreshTimeUpdate = { nextRefreshTime = it },
                )
            }
        }

        LaunchedEffect(overlayControlsVisible, configuredRefreshInterval, isPeriodicRefreshScheduled) {
            val interval = configuredRefreshInterval
            if (!sub15MinRefreshTicker.shouldActivate(interval, isPeriodicRefreshScheduled)) {
                trmnlWorkScheduler.getScheduledWorkInfo().collect { workInfo ->
                    nextRefreshTime =
                        when {
                            workInfo == null -> {
                                "No scheduled work found. Please set API token."
                            }

                            workInfo.state.isScheduledActive() -> {
                                workInfo.nextRunTime()?.timeUntilNextRefresh
                                    ?: "No scheduled work found. Please set API token."
                            }

                            workInfo.state == WorkInfo.State.CANCELLED -> {
                                "Cancelled"
                            }

                            else -> {
                                workInfo.state.toDisplayString()
                            }
                        }
                }
            }
        }

        // Initialize by checking token and starting one-time work if needed
        LaunchedEffect(Unit) {
            val token = trmnlDeviceConfigDataStore.accessTokenFlow.firstOrNull()
            if (token.isNullOrBlank()) {
                Timber.d("No access token found, navigating to configuration screen")
                navigator.goTo(AppSettingsScreen(returnToMirrorAfterSave = true))
                return@LaunchedEffect
            }

            // Check if we have a cached image
            val hasValidImage = imageMetadataStore.hasValidImageUrlFlow.firstOrNull() ?: false
            if (hasValidImage) {
                // Initial loading state will be updated when imageUpdateFlow emits
                Timber.d("Valid cached image URL exists in ImageMetadataStore")
                trmnlImageUpdateManager.initialize()
            } else {
                Timber.d("No valid cached image, starting one-time refresh work")
                // Always keep in loading state until we get a valid result
                isLoading = true
                error = null
                // No valid image, start a refresh work
                trmnlWorkScheduler.startOneTimeImageRefreshWork()
            }
        }

        return TrmnlMirrorDisplayScreen.State(
            imageUrl = imageUrl,
            overlayControlsVisible = overlayControlsVisible,
            nextImageRefreshIn = nextRefreshTime,
            isLoading = isLoading,
            errorMessage = error,
            saveImageResult = saveImageResult,
            rateLimitMessage = rateLimitMessage,
            retryInfo = retryInfo,
            configuredRefreshIntervalSec = configuredRefreshInterval,
            isPeriodicRefreshScheduled = isPeriodicRefreshScheduled,
            canRunSpecialFunction = canRunSpecialFunction,
            configuredSpecialFunction = configuredSpecialFunction,
            showSpecialFunctionInfo = showSpecialFunctionInfo,
            specialFunctionFeedback = specialFunctionFeedback,
            eventSink = { event ->
                when (event) {
                    TrmnlMirrorDisplayScreen.Event.RefreshCurrentPlaylistItemRequested -> {
                        overlayControlsVisible = false
                        // Simply trigger the worker for refresh
                        scope.launch {
                            // Clear the image URL so that when the image is refreshed
                            // with old image URL it will load the image.
                            imageUrl = null
                            isLoading = true
                            error = null

                            if (trmnlDeviceConfigDataStore.hasTokenSync()) {
                                Timber.d("Manually refreshing current image via WorkManager")
                                trmnlWorkScheduler.startOneTimeImageRefreshWork()
                            } else {
                                error = "No access token found"
                                isLoading = false
                                Timber.w("Refresh failed: No access token found")
                            }
                        }
                    }

                    TrmnlMirrorDisplayScreen.Event.ConfigureRequested -> {
                        navigator.goTo(AppSettingsScreen(returnToMirrorAfterSave = true))
                    }

                    TrmnlMirrorDisplayScreen.Event.BackPressed -> {
                        navigator.pop()
                    }

                    TrmnlMirrorDisplayScreen.Event.ViewLogsRequested -> {
                        navigator.goTo(DisplayRefreshLogScreen)
                    }

                    TrmnlMirrorDisplayScreen.Event.ToggleOverlayControls -> {
                        val openingOverlay = !overlayControlsVisible
                        overlayControlsVisible = openingOverlay
                        if (openingOverlay) {
                            activity?.let { currentActivity ->
                                scope.launch {
                                    inAppReviewManager.requestReviewIfEligible(currentActivity)
                                }
                            }
                        }
                    }

                    TrmnlMirrorDisplayScreen.Event.LoadNextPlaylistItemImage -> {
                        imageUrl = null
                        isLoading = true
                        error = null

                        if (trmnlDeviceConfigDataStore.hasTokenSync()) {
                            Timber.d("Manually refreshing next playlist item image via WorkManager")
                            trmnlWorkScheduler.startOneTimeImageRefreshWork(loadNextPlaylistImage = true)
                        } else {
                            error = "No access token found"
                            isLoading = false
                            Timber.w("Refresh failed: No access token found")
                        }
                    }

                    TrmnlMirrorDisplayScreen.Event.SpecialFunctionRequested -> {
                        overlayControlsVisible = false
                        error = null
                        // Keep the current screen visible while the trigger is in flight; only show
                        // the loading spinner if there is no image to display yet.
                        if (imageUrl.isNullOrBlank()) {
                            isLoading = true
                        }

                        if (trmnlDeviceConfigDataStore.hasTokenSync()) {
                            val label = specialFunctionLabel(configuredSpecialFunction)
                            specialFunctionFeedback =
                                TrmnlMirrorDisplayScreen.SnackbarMessage(
                                    id = System.nanoTime(),
                                    message =
                                        if (label != null) {
                                            "Running special function: $label…"
                                        } else {
                                            "Running special function…"
                                        },
                                )
                            Timber.d("Triggering configured special function via WorkManager")
                            trmnlWorkScheduler.startOneTimeImageRefreshWork(
                                loadNextPlaylistImage = true,
                                // "true" runs the special function configured for the device/button on the server
                                specialFunction = "true",
                            )
                        } else {
                            error = "No access token found"
                            isLoading = false
                            Timber.w("Special function failed: No access token found")
                        }
                    }

                    TrmnlMirrorDisplayScreen.Event.SpecialFunctionInfoRequested -> {
                        showSpecialFunctionInfo = true
                    }

                    TrmnlMirrorDisplayScreen.Event.SpecialFunctionInfoDismissed -> {
                        showSpecialFunctionInfo = false
                    }

                    is TrmnlMirrorDisplayScreen.Event.ImageLoadingError -> {
                        error = event.message
                        isLoading = false
                    }

                    TrmnlMirrorDisplayScreen.Event.SaveImageRequested -> {
                        scope.launch {
                            saveImageResult = null
                            val savedUri = ImageSaver.saveImageToDownloads(context, imageUrl)
                            saveImageResult =
                                if (savedUri != null) {
                                    Timber.d("Image saved successfully to: $savedUri")
                                    TrmnlMirrorDisplayScreen.SaveImageResult.Success
                                } else {
                                    Timber.w("Failed to save image")
                                    TrmnlMirrorDisplayScreen.SaveImageResult.Error("Failed to save image")
                                }
                        }
                    }
                }
            },
        )
    }

    @CircuitInject(TrmnlMirrorDisplayScreen::class, AppScope::class)
    @AssistedFactory
    fun interface Factory {
        fun create(navigator: Navigator): TrmnlMirrorDisplayPresenter
    }
}

@OptIn(ExperimentalCircuitAdaptiveApi::class)
@CircuitInject(TrmnlMirrorDisplayScreen::class, AppScope::class)
@Inject
@Composable
fun TrmnlMirrorDisplayContent(
    state: TrmnlMirrorDisplayScreen.State,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Use for UI preview in Android Studio
    // https://developer.android.com/develop/ui/compose/tooling/previews#localinspectionmode
    val isPreviewMode = LocalInspectionMode.current

    // Show snackbar when save result changes
    LaunchedEffect(state.saveImageResult) {
        state.saveImageResult?.let { result ->
            when (result) {
                is TrmnlMirrorDisplayScreen.SaveImageResult.Success -> {
                    snackbarHostState.showSnackbar(
                        message = "Image saved to Pictures/TRMNL",
                        duration = SnackbarDuration.Short,
                    )
                }

                is TrmnlMirrorDisplayScreen.SaveImageResult.Error -> {
                    snackbarHostState.showSnackbar(
                        message = result.message,
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    // Show snackbar when rate limit message is present
    LaunchedEffect(state.rateLimitMessage) {
        state.rateLimitMessage?.let { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Long,
            )
        }
    }

    // Show snackbar feedback when a special function trigger is started
    LaunchedEffect(state.specialFunctionFeedback) {
        state.specialFunctionFeedback?.let { feedback ->
            snackbarHostState.showSnackbar(
                message = feedback.message,
                duration = SnackbarDuration.Short,
            )
        }
    }

    // Apply fullscreen mode and keep screen on. In a split-pane layout, keep system bars visible
    // so the settings/logs pane is usable beside the display.
    val isSplitPane = LocalPaneState.current.isSplit
    FullScreenMode(enabled = !isSplitPane, keepScreenOn = true)

    Surface {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null, // No visual indication when clicked
                    ) {
                        state.eventSink(TrmnlMirrorDisplayScreen.Event.ToggleOverlayControls)
                    },
            contentAlignment = Alignment.Center,
        ) {
            if (state.isLoading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp),
                ) {
                    CircularProgressIndicator()

                    // Show retry information if available
                    state.retryInfo?.let { retry ->
                        Text(
                            text = "${retry.reason} - Retrying in ${retry.delaySeconds}s",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                        Text(
                            text = "Attempt ${retry.attempt} of ${retry.maxRetries}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            } else if (state.errorMessage != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.trmnl_logo_plain),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier =
                            Modifier
                                .size(64.dp)
                                .padding(bottom = 8.dp),
                    )
                    Text(
                        text = "Error: ${state.errorMessage}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            } else {
                // Use a regular Image in preview mode, AsyncImage in runtime
                if (isPreviewMode) {
                    // In preview mode, use static Image with drawable resource
                    // https://developer.android.com/develop/ui/compose/tooling/previews#localinspectionmode
                    Image(
                        painter = painterResource(R.drawable.trmnl_device_white),
                        contentDescription = "Terminal Display Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    // In real app, use AsyncImage with network URL
                    AsyncImage(
                        model = CoilRequestUtils.createCachedImageRequest(context, state.imageUrl),
                        contentDescription = "Terminal Display",
                        contentScale = ContentScale.Fit,
                        placeholder = painterResource(R.drawable.trmnl_logo_semi_transparent),
                        error = painterResource(R.drawable.trmnl_logo_semi_transparent),
                        onError = { error ->
                            val throwable = error.result.throwable
                            Timber.e("Image loading failed: $throwable")

                            // Check if this is an HTTP 403 error (expired URL)
                            if (throwable is HttpException && throwable.response.code == 403) {
                                Timber.w("Image URL expired (HTTP 403), triggering refresh to get fresh URL")
                                // Trigger refresh to get a fresh image URL from the server
                                state.eventSink(TrmnlMirrorDisplayScreen.Event.RefreshCurrentPlaylistItemRequested)
                            } else {
                                // For other errors, show the error message
                                state.eventSink(
                                    TrmnlMirrorDisplayScreen.Event.ImageLoadingError(
                                        "Failed to load image: ${throwable.message ?: "Unknown error"}",
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Floating action buttons that appear when controls are visible
            AnimatedVisibility(
                visible = state.overlayControlsVisible,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
            ) {
                OverlaySettingsView(state)
            }

            // Snackbar host for showing save results
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            if (state.showSpecialFunctionInfo) {
                SpecialFunctionInfoDialog(
                    configuredSpecialFunction = state.configuredSpecialFunction,
                    onDismiss = {
                        state.eventSink(TrmnlMirrorDisplayScreen.Event.SpecialFunctionInfoDismissed)
                    },
                )
            }
        }
    }
}

@Preview(name = "TRMNL Display Image Preview")
@PreviewScreenSizes
@Composable
fun PreviewTrmnlMirrorDisplayImageContent() {
    Surface {
        TrmnlMirrorDisplayContent(
            state =
                TrmnlMirrorDisplayScreen.State(
                    imageUrl = "placeholder_url", // Not used in preview mode
                    overlayControlsVisible = false,
                    nextImageRefreshIn = "5 minutes",
                    isLoading = false,
                    errorMessage = null,
                    saveImageResult = null,
                    retryInfo = null,
                    eventSink = {},
                ),
        )
    }
}

@Preview(name = "TRMNL Display With Controls")
@PreviewScreenSizes
@Composable
fun PreviewTrmnlMirrorDisplayWithControls() {
    Surface {
        TrmnlMirrorDisplayContent(
            state =
                TrmnlMirrorDisplayScreen.State(
                    imageUrl = "placeholder_url", // Not used in preview mode
                    overlayControlsVisible = true,
                    nextImageRefreshIn = "5 minutes",
                    isLoading = false,
                    errorMessage = null,
                    saveImageResult = null,
                    retryInfo = null,
                    eventSink = {},
                ),
        )
    }
}

@Preview(name = "TRMNL Display Error Content Preview")
@Composable
fun PreviewTrmnlMirrorDisplayErrorContent() {
    Surface {
        TrmnlMirrorDisplayContent(
            state =
                TrmnlMirrorDisplayScreen.State(
                    imageUrl = null, // Don't need URL for error state
                    overlayControlsVisible = false,
                    nextImageRefreshIn = "5 minutes",
                    isLoading = false,
                    errorMessage = "Sample Error Message",
                    saveImageResult = null,
                    retryInfo = null,
                    eventSink = {},
                ),
        )
    }
}

@Preview(name = "TRMNL Display Retrying Preview")
@Composable
fun PreviewTrmnlMirrorDisplayRetryingContent() {
    Surface {
        TrmnlMirrorDisplayContent(
            state =
                TrmnlMirrorDisplayScreen.State(
                    imageUrl = null,
                    overlayControlsVisible = false,
                    nextImageRefreshIn = "5 minutes",
                    isLoading = true,
                    errorMessage = null,
                    saveImageResult = null,
                    retryInfo =
                        TrmnlMirrorDisplayScreen.RetryInfo(
                            attempt = 2,
                            maxRetries = 5,
                            delaySeconds = 6,
                            reason = "Rate limited",
                        ),
                    eventSink = {},
                ),
        )
    }
}
