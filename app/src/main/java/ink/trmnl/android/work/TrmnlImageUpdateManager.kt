package ink.trmnl.android.work

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import ink.trmnl.android.data.ImageMetadata
import ink.trmnl.android.data.ImageMetadataStore
import ink.trmnl.android.di.AppScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import timber.log.Timber

/**
 * Manages the image update process for the TRMNL display.
 *
 * This manager handles communication between the background image refresh workers
 * and the UI components that display the TRMNL images. It maintains a flow of
 * image metadata that UI components can observe to update their content.
 *
 * 📚 See following sequence diagram for flow:
 * - https://github.com/usetrmnl/trmnl-android/blob/main/CONTRIBUTING.md#trmnl-app-image-loading-flow
 */
@Inject
@SingleIn(AppScope::class)
class TrmnlImageUpdateManager(
    private val imageMetadataStore: ImageMetadataStore,
) {
    private val _imageUpdateFlow = MutableStateFlow<ImageMetadata?>(null)
    val imageUpdateFlow: StateFlow<ImageMetadata?> = _imageUpdateFlow.asStateFlow()

    /**
     * Updates the image URL and notifies observers through the flow.
     * Only accepts updates with newer timestamps than the current image.
     */
    fun updateImage(
        imageUrl: String,
        refreshIntervalSecs: Long? = null,
        errorMessage: String? = null,
    ) {
        val imageMetadata =
            ImageMetadata(
                url = imageUrl,
                refreshIntervalSecs = refreshIntervalSecs,
                errorMessage = errorMessage,
            )

        Timber.d("Updating image URL from TrmnlImageUpdateManager: $imageMetadata")

        _imageUpdateFlow.value = imageMetadata
    }

    /**
     * Reports an image refresh failure to UI observers.
     *
     * When [preserveCachedImage] is `true` (used for automatic periodic refreshes such as
     * [Sub15MinRefreshTicker]), an existing valid image in memory or in [ImageMetadataStore]
     * is kept on screen instead of being replaced by a full-screen error state. If no valid
     * cached image exists (or when [preserveCachedImage] is `false` for manual refreshes),
     * the error is emitted normally so the UI exits loading state and displays the error.
     */
    suspend fun reportRefreshFailure(
        errorMessage: String?,
        preserveCachedImage: Boolean = false,
    ) {
        if (!preserveCachedImage) {
            updateImage(imageUrl = "", errorMessage = errorMessage)
            return
        }

        val currentImage = _imageUpdateFlow.value
        if (currentImage.hasValidDisplayedImage()) {
            Timber.w(
                "Preserving currently displayed cached image (${currentImage?.url}) after transient periodic refresh failure: $errorMessage",
            )
            return
        }

        if (currentImage == null) {
            val cachedMetadata = imageMetadataStore.imageMetadataFlow.firstOrNull()
            // Re-check in case a valid image update arrived while reading from DataStore
            if (_imageUpdateFlow.value.hasValidDisplayedImage()) {
                Timber.w(
                    "Preserving newly updated image (${_imageUpdateFlow.value?.url}) after transient periodic refresh failure: $errorMessage",
                )
                return
            }
            if (cachedMetadata != null && cachedMetadata.url.isNotBlank()) {
                Timber.w(
                    "Preserving cached image from store (${cachedMetadata.url}) after transient periodic refresh failure: $errorMessage",
                )
                if (_imageUpdateFlow.value == null) {
                    _imageUpdateFlow.value = cachedMetadata
                }
                return
            }
        }

        updateImage(imageUrl = "", errorMessage = errorMessage)
    }

    private fun ImageMetadata?.hasValidDisplayedImage(): Boolean = this != null && url.isNotBlank() && errorMessage == null

    /**
     * Initialize the manager with the last cached image URL if available
     */
    suspend fun initialize() {
        imageMetadataStore.imageMetadataFlow.collect { metadata ->
            if (metadata != null && _imageUpdateFlow.value == null) {
                Timber.d("Initializing image URL from ImageMetadataStore cache: ${metadata.url}")
                _imageUpdateFlow.value = metadata
            }
        }
    }
}
