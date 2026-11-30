package ink.trmnl.android.work

import com.google.common.truth.Truth.assertThat
import ink.trmnl.android.data.ImageMetadata
import ink.trmnl.android.data.ImageMetadataStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Sub15MinRefreshTickerTest {
    private lateinit var imageMetadataStore: ImageMetadataStore
    private lateinit var trmnlWorkScheduler: TrmnlWorkScheduler
    private lateinit var ticker: Sub15MinRefreshTicker

    @Before
    fun setUp() {
        imageMetadataStore = mockk(relaxed = true)
        trmnlWorkScheduler = mockk(relaxed = true)
        coEvery { trmnlWorkScheduler.isImageRefreshWorkRunning() } returns false
        ticker = Sub15MinRefreshTicker(imageMetadataStore, trmnlWorkScheduler)
    }

    @Test
    fun `isSub15MinInterval returns true only for positive intervals under 900 seconds`() {
        assertThat(ticker.isSub15MinInterval(1L)).isTrue()
        assertThat(ticker.isSub15MinInterval(60L)).isTrue()
        assertThat(ticker.isSub15MinInterval(300L)).isTrue()
        assertThat(ticker.isSub15MinInterval(899L)).isTrue()

        // 15 minutes (900s) and above must be false (deactivated)
        assertThat(ticker.isSub15MinInterval(900L)).isFalse()
        assertThat(ticker.isSub15MinInterval(1800L)).isFalse()
        assertThat(ticker.isSub15MinInterval(3600L)).isFalse()

        // Invalid / null intervals must be false
        assertThat(ticker.isSub15MinInterval(0L)).isFalse()
        assertThat(ticker.isSub15MinInterval(-60L)).isFalse()
        assertThat(ticker.isSub15MinInterval(null)).isFalse()
    }

    @Test
    fun `shouldActivate requires both sub-15m interval and scheduled periodic work`() {
        // Scheduled periodic work with sub-15m interval -> active
        assertThat(ticker.shouldActivate(intervalSeconds = 300L, isPeriodicWorkScheduled = true)).isTrue()
        assertThat(ticker.shouldActivate(intervalSeconds = 60L, isPeriodicWorkScheduled = true)).isTrue()

        // Cancelled / unscheduled periodic work -> inactive even with sub-15m interval
        assertThat(ticker.shouldActivate(intervalSeconds = 300L, isPeriodicWorkScheduled = false)).isFalse()
        assertThat(ticker.shouldActivate(intervalSeconds = 60L, isPeriodicWorkScheduled = false)).isFalse()

        // >= 15m interval or null -> inactive even when scheduled
        assertThat(ticker.shouldActivate(intervalSeconds = 900L, isPeriodicWorkScheduled = true)).isFalse()
        assertThat(ticker.shouldActivate(intervalSeconds = null, isPeriodicWorkScheduled = true)).isFalse()
    }

    @Test
    fun `observeTicks stays deactivated and emits nothing when interval is 15 minutes or above`() =
        runTest {
            var refreshTriggered = false
            val emissions =
                ticker
                    .observeTicks(
                        intervalSeconds = 900L,
                        isLoading = { false },
                        onRefreshTriggered = { refreshTriggered = true },
                    ).toList()

            assertThat(emissions).isEmpty()
            assertThat(refreshTriggered).isFalse()
            coVerify(exactly = 0) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks triggers immediate refresh when cached image is stale`() =
        runTest {
            val now = 1_000_000L
            val staleMetadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 300L,
                    timestamp = now - 350_000L, // 350s old (> 300s interval)
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(staleMetadata)

            var refreshTriggered = false
            val firstEmission =
                ticker
                    .observeTicks(
                        intervalSeconds = 300L,
                        isLoading = { false },
                        onRefreshTriggered = { refreshTriggered = true },
                        clock = { now },
                    ).first()

            assertThat(firstEmission).isEqualTo("any moment now")
            assertThat(refreshTriggered).isTrue()
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks skips refresh trigger when WorkManager refresh work is already running`() =
        runTest {
            val now = 1_000_000L
            val staleMetadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 300L,
                    timestamp = now - 350_000L,
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(staleMetadata)
            coEvery { trmnlWorkScheduler.isImageRefreshWorkRunning() } returns true

            var refreshTriggered = false
            val firstEmission =
                ticker
                    .observeTicks(
                        intervalSeconds = 300L,
                        isLoading = { false },
                        onRefreshTriggered = { refreshTriggered = true },
                        clock = { now },
                    ).first()

            assertThat(firstEmission).isEqualTo("any moment now")
            assertThat(refreshTriggered).isFalse()
            coVerify(exactly = 0) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks skips refresh trigger when UI isLoading is already true`() =
        runTest {
            val now = 1_000_000L
            val staleMetadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 300L,
                    timestamp = now - 350_000L,
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(staleMetadata)

            var refreshTriggered = false
            val firstEmission =
                ticker
                    .observeTicks(
                        intervalSeconds = 300L,
                        isLoading = { true },
                        onRefreshTriggered = { refreshTriggered = true },
                        clock = { now },
                    ).first()

            assertThat(firstEmission).isEqualTo("any moment now")
            assertThat(refreshTriggered).isFalse()
            coVerify(exactly = 0) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks counts down and triggers refresh when interval elapses`() =
        runTest {
            var currentTime = 1_000_000L
            // 2 seconds remaining on a 60s interval
            val metadataFlow =
                MutableStateFlow<ImageMetadata?>(
                    ImageMetadata(
                        url = "https://trmnl.com/image.png",
                        refreshIntervalSecs = 60L,
                        timestamp = currentTime - 58_000L,
                    ),
                )
            every { imageMetadataStore.imageMetadataFlow } returns metadataFlow

            var isLoading = false
            val emissions = mutableListOf<String>()

            val job =
                launch {
                    ticker
                        .observeTicks(
                            intervalSeconds = 60L,
                            isLoading = { isLoading },
                            onRefreshTriggered = { isLoading = true },
                            clock = { currentTime },
                        ).take(3)
                        .collect { emissions.add(it) }
                }

            // Step 1: initial tick at t=0 (2s remaining)
            advanceTimeBy(100L)
            assertThat(emissions).containsExactly("in 2 seconds")

            // Step 2: advance 1s (1s remaining)
            currentTime += 1_000L
            advanceTimeBy(1_000L)
            assertThat(emissions).containsExactly("in 2 seconds", "in 1 second")

            // Step 3: advance 1s (0s remaining -> triggers refresh)
            currentTime += 1_000L
            advanceTimeBy(1_000L)
            job.join()

            assertThat(emissions).containsExactly("in 2 seconds", "in 1 second", "any moment now").inOrder()
            assertThat(isLoading).isTrue()
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks counts down using stable fallback timestamp when metadata store is initially empty`() =
        runTest {
            var currentTime = 1_000_000L
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(null)

            val emissions = mutableListOf<String>()
            val job =
                launch {
                    ticker
                        .observeTicks(
                            intervalSeconds = 2L,
                            isLoading = { false },
                            onRefreshTriggered = {},
                            clock = { currentTime },
                        ).take(3)
                        .collect { emissions.add(it) }
                }

            // Step 1: t=0, fallback timestamp captured at 1_000_000L -> 2s remaining
            advanceTimeBy(100L)
            assertThat(emissions).containsExactly("in 2 seconds")

            // Step 2: t=1s -> 1s remaining (proving fallback timestamp was NOT reset to new `now`)
            currentTime += 1_000L
            advanceTimeBy(1_000L)
            assertThat(emissions).containsExactly("in 2 seconds", "in 1 second")

            // Step 3: t=2s -> 0s remaining -> triggers refresh
            currentTime += 1_000L
            advanceTimeBy(1_000L)
            job.join()

            assertThat(emissions).containsExactly("in 2 seconds", "in 1 second", "any moment now").inOrder()
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks advances reference timestamp on trigger to prevent rapid 5s retries after failure`() =
        runTest {
            var currentTime = 1_000_000L
            // Cached image is stale (350s old on 300s interval), and subsequent fetch fails (metadata stays unchanged)
            val staleMetadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 300L,
                    timestamp = currentTime - 350_000L,
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(staleMetadata)

            val emissions = mutableListOf<String>()
            val job =
                launch {
                    ticker
                        .observeTicks(
                            intervalSeconds = 300L,
                            isLoading = { false },
                            onRefreshTriggered = {},
                            clock = { currentTime },
                        ).take(2)
                        .collect { emissions.add(it) }
                }

            // First tick: stale -> triggers refresh and sets reference timestamp to `currentTime`
            advanceTimeBy(100L)
            assertThat(emissions).containsExactly("any moment now")
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }

            // 5 seconds later: fetch failed so metadata store did NOT update, and `isLoading` is false.
            // Because reference timestamp was advanced to `currentTime`, remaining time is 295s ("in 4 minutes")
            // instead of re-triggering another refresh 5 seconds later!
            currentTime += 5_000L
            advanceTimeBy(5_000L)
            job.join()

            assertThat(emissions).containsExactly("any moment now", "in 4 minutes").inOrder()
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks resets countdown when background WorkManager updates ImageMetadataStore`() =
        runTest {
            var currentTime = 1_000_000L
            // 10 seconds remaining on a 300s (5m) interval
            val metadataFlow =
                MutableStateFlow<ImageMetadata?>(
                    ImageMetadata(
                        url = "https://trmnl.com/image1.png",
                        refreshIntervalSecs = 300L,
                        timestamp = currentTime - 290_000L,
                    ),
                )
            every { imageMetadataStore.imageMetadataFlow } returns metadataFlow

            val emissions = mutableListOf<String>()
            val job =
                launch {
                    ticker
                        .observeTicks(
                            intervalSeconds = 300L,
                            isLoading = { false },
                            onRefreshTriggered = {},
                            clock = { currentTime },
                        ).take(2)
                        .collect { emissions.add(it) }
                }

            advanceTimeBy(100L)
            assertThat(emissions).containsExactly("in 10 seconds")

            // Background periodic WorkManager finishes and updates metadata store with fresh timestamp
            currentTime += 1_000L
            metadataFlow.value =
                ImageMetadata(
                    url = "https://trmnl.com/image2.png",
                    refreshIntervalSecs = 300L,
                    timestamp = currentTime,
                )

            advanceTimeBy(1_000L)
            job.join()

            assertThat(emissions).containsExactly("in 10 seconds", "in 5 minutes").inOrder()
            coVerify(exactly = 0) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks preserves failure backoff deadline across collector restarts`() =
        runTest {
            var currentTime = 1_000_000L
            val staleMetadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 300L,
                    timestamp = currentTime - 350_000L,
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(staleMetadata)

            // First collector triggers refresh and sets reference timestamp to `currentTime`
            val firstEmission =
                ticker
                    .observeTicks(
                        intervalSeconds = 300L,
                        isLoading = { false },
                        onRefreshTriggered = {},
                        clock = { currentTime },
                    ).first()
            assertThat(firstEmission).isEqualTo("any moment now")
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }

            // 5 seconds later, collector is recreated (e.g. lifecycle pause/resume) while metadata is still stale
            currentTime += 5_000L
            val secondEmission =
                ticker
                    .observeTicks(
                        intervalSeconds = 300L,
                        isLoading = { false },
                        onRefreshTriggered = {},
                        clock = { currentTime },
                    ).first()

            // Must continue counting down from the previous trigger's backoff deadline rather than re-triggering
            assertThat(secondEmission).isEqualTo("in 4 minutes")
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks bounds post-trigger delay for sub-5-second intervals`() =
        runTest {
            var currentTime = 1_000_000L
            val staleMetadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 2L,
                    timestamp = currentTime - 5_000L,
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(staleMetadata)

            val emissions = mutableListOf<String>()
            val job =
                launch {
                    ticker
                        .observeTicks(
                            intervalSeconds = 2L,
                            isLoading = { false },
                            onRefreshTriggered = {},
                            clock = { currentTime },
                        ).take(2)
                        .collect { emissions.add(it) }
                }

            // First trigger at t=0
            advanceTimeBy(100L)
            assertThat(emissions).containsExactly("any moment now")
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }

            // Advance 2 seconds (matching 2s interval, < 5s default delay) -> triggers second time at t=2s
            currentTime += 2_000L
            advanceTimeBy(2_000L)
            job.join()

            assertThat(emissions).containsExactly("any moment now", "any moment now").inOrder()
            coVerify(exactly = 2) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `formatCountdown uses singular and plural units appropriately`() {
        assertThat(ticker.formatCountdown(0L)).isEqualTo("any moment now")
        assertThat(ticker.formatCountdown(-1_000L)).isEqualTo("any moment now")
        assertThat(ticker.formatCountdown(1L)).isEqualTo("any moment now")
        assertThat(ticker.formatCountdown(500L)).isEqualTo("any moment now")
        assertThat(ticker.formatCountdown(999L)).isEqualTo("any moment now")
        assertThat(ticker.formatCountdown(1_000L)).isEqualTo("in 1 second")
        assertThat(ticker.formatCountdown(2_000L)).isEqualTo("in 2 seconds")
        assertThat(ticker.formatCountdown(59_000L)).isEqualTo("in 59 seconds")
        assertThat(ticker.formatCountdown(60_000L)).isEqualTo("in 1 minute")
        assertThat(ticker.formatCountdown(120_000L)).isEqualTo("in 2 minutes")
        assertThat(ticker.formatCountdown(3_600_000L)).isEqualTo("in 1 hour")
        assertThat(ticker.formatCountdown(7_200_000L)).isEqualTo("in 2 hours")
    }

    @Test
    fun `observeNextRefreshSchedule emits null when interval is 15 minutes or above`() =
        runTest {
            assertThat(ticker.observeNextRefreshSchedule(900L).first()).isNull()
            assertThat(ticker.observeNextRefreshSchedule(null).first()).isNull()
        }

    @Test
    fun `observeNextRefreshSchedule emits read-only active schedule without triggering refresh`() =
        runTest {
            val now = 1_000_000L
            val metadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 291L,
                    timestamp = now - 50_000L, // 241s remaining (~4 minutes)
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(metadata)

            val schedule = ticker.observeNextRefreshSchedule(intervalSeconds = 291L, clock = { now }).first()

            assertThat(schedule).isNotNull()
            assertThat(schedule?.timeUntilNextRefresh).isEqualTo("in 4 minutes")
            assertThat(schedule?.nextRefreshTimeMillis).isEqualTo(now + 241_000L)
            assertThat(schedule?.nextRefreshOnDateTime).isNotEmpty()
            coVerify(exactly = 0) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks emits any moment now for positive sub-second remaining time`() =
        runTest {
            val now = 1_000_000L
            // 500ms remaining on a 60s interval
            val metadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 60L,
                    timestamp = now - 59_500L,
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(metadata)

            val firstEmission =
                ticker
                    .observeTicks(
                        intervalSeconds = 60L,
                        isLoading = { false },
                        onRefreshTriggered = {},
                        clock = { now },
                    ).first()

            assertThat(firstEmission).isEqualTo("any moment now")
            coVerify(exactly = 0) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeNextRefreshSchedule polls every second during sub-second remaining window`() =
        runTest {
            var currentTime = 1_000_000L
            // 500ms remaining on a 60s interval
            val metadataFlow =
                MutableStateFlow<ImageMetadata?>(
                    ImageMetadata(
                        url = "https://trmnl.com/image.png",
                        refreshIntervalSecs = 60L,
                        timestamp = currentTime - 59_500L,
                    ),
                )
            every { imageMetadataStore.imageMetadataFlow } returns metadataFlow

            val emissions = mutableListOf<ActiveDisplayRefreshSchedule?>()
            val job =
                launch {
                    ticker
                        .observeNextRefreshSchedule(
                            intervalSeconds = 60L,
                            clock = { currentTime },
                        ).take(2)
                        .collect { emissions.add(it) }
                }

            // First emission at t=0: 500ms remaining -> "any moment now"
            advanceTimeBy(100L)
            assertThat(emissions).hasSize(1)
            assertThat(emissions[0]?.timeUntilNextRefresh).isEqualTo("any moment now")

            // Simulate refresh completing and updating metadata; should be observed after 1s (not 5s)
            currentTime += 1_000L
            metadataFlow.value =
                ImageMetadata(
                    url = "https://trmnl.com/image-new.png",
                    refreshIntervalSecs = 60L,
                    timestamp = currentTime,
                )
            advanceTimeBy(1_000L)
            job.join()

            assertThat(emissions).hasSize(2)
            assertThat(emissions[1]?.timeUntilNextRefresh).isEqualTo("in 1 minute")
        }

    @Test
    fun `observeTicks catches up once transient startup isLoading clears instead of deferring full interval`() =
        runTest {
            var currentTime = 1_000_000L
            // Stale image (350s old on 300s interval)
            val staleMetadata =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 300L,
                    timestamp = currentTime - 350_000L,
                )
            every { imageMetadataStore.imageMetadataFlow } returns MutableStateFlow(staleMetadata)

            // Simulate TrmnlMirrorDisplayPresenter startup where `isLoading` initializes to `true`
            // briefly before `imageUpdateFlow` emits the cached image.
            var isLoading = true
            val emissions = mutableListOf<String>()
            val job =
                launch {
                    ticker
                        .observeTicks(
                            intervalSeconds = 300L,
                            isLoading = { isLoading },
                            onRefreshTriggered = {},
                            clock = { currentTime },
                        ).take(2)
                        .collect { emissions.add(it) }
                }

            // First tick at t=0: skipped because isLoading is true; must NOT advance reference timestamp
            advanceTimeBy(100L)
            assertThat(emissions).containsExactly("any moment now")
            coVerify(exactly = 0) { trmnlWorkScheduler.triggerScheduledRefresh() }

            // Cached image finishes initializing -> isLoading becomes false
            isLoading = false
            currentTime += 1_000L
            advanceTimeBy(1_000L)
            job.join()

            // Next tick 1s later triggers overdue catch-up immediately (instead of waiting 300s)
            assertThat(emissions).containsExactly("any moment now", "any moment now").inOrder()
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeNextRefreshSchedule does not mutate shared ticker state when metadata store is empty`() =
        runTest {
            val now = 1_000_000L
            val metadataFlow = MutableStateFlow<ImageMetadata?>(null)
            every { imageMetadataStore.imageMetadataFlow } returns metadataFlow

            // Opening Settings while metadata store is empty must remain strictly read-only
            val schedule = ticker.observeNextRefreshSchedule(intervalSeconds = 300L, clock = { now }).first()
            assertThat(schedule).isNotNull()

            // Later returning to display screen with stale cached metadata must still catch up immediately
            metadataFlow.value =
                ImageMetadata(
                    url = "https://trmnl.com/image.png",
                    refreshIntervalSecs = 300L,
                    timestamp = now - 350_000L,
                )

            val firstEmission =
                ticker
                    .observeTicks(
                        intervalSeconds = 300L,
                        isLoading = { false },
                        onRefreshTriggered = {},
                        clock = { now },
                    ).first()

            assertThat(firstEmission).isEqualTo("any moment now")
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }
        }

    @Test
    fun `observeTicks recovers from backwards wall-clock jump instead of freezing countdown`() =
        runTest {
            var currentTime = 5_000_000L
            val metadataFlow =
                MutableStateFlow<ImageMetadata?>(
                    ImageMetadata(
                        url = "https://trmnl.com/image.png",
                        refreshIntervalSecs = 300L,
                        timestamp = currentTime - 60_000L, // 4 minutes remaining
                    ),
                )
            every { imageMetadataStore.imageMetadataFlow } returns metadataFlow

            val emissions = mutableListOf<String>()
            val job =
                launch {
                    ticker
                        .observeTicks(
                            intervalSeconds = 300L,
                            isLoading = { false },
                            onRefreshTriggered = {},
                            clock = { currentTime },
                        ).take(2)
                        .collect { emissions.add(it) }
                }

            // First tick at t=5_000_000L -> 4 minutes remaining
            advanceTimeBy(100L)
            assertThat(emissions).containsExactly("in 4 minutes")

            // Device wall clock jumps backwards by 1 hour (e.g. NTP sync after wake)
            currentTime -= 3_600_000L
            advanceTimeBy(5_000L)
            job.join()

            // Ticker resets reference timestamp to corrected `now` (5m remaining) instead of freezing for 1h+
            assertThat(emissions).containsExactly("in 4 minutes", "in 5 minutes").inOrder()
        }

    @Test
    fun `observeTicks accepts corrected metadata timestamp after backwards wall-clock jump`() =
        runTest {
            var currentTime = 5_000_000L
            val metadataFlow =
                MutableStateFlow<ImageMetadata?>(
                    ImageMetadata(
                        url = "https://trmnl.com/image.png",
                        refreshIntervalSecs = 300L,
                        timestamp = currentTime - 350_000L, // stale
                    ),
                )
            every { imageMetadataStore.imageMetadataFlow } returns metadataFlow

            // First collector triggers refresh and records lastTimestampRef = 5_000_000L
            ticker
                .observeTicks(
                    intervalSeconds = 300L,
                    isLoading = { false },
                    onRefreshTriggered = {},
                    clock = { currentTime },
                ).first()
            coVerify(exactly = 1) { trmnlWorkScheduler.triggerScheduledRefresh() }

            // Wall clock jumps backwards by 1 hour, and a manual refresh stores corrected timestamp (2 minutes ago)
            currentTime -= 3_600_000L
            metadataFlow.value =
                ImageMetadata(
                    url = "https://trmnl.com/image-fresh.png",
                    refreshIntervalSecs = 300L,
                    timestamp = currentTime - 120_000L, // 3 minutes remaining
                )

            val emissionAfterRestart =
                ticker
                    .observeTicks(
                        intervalSeconds = 300L,
                        isLoading = { false },
                        onRefreshTriggered = {},
                        clock = { currentTime },
                    ).first()

            assertThat(emissionAfterRestart).isEqualTo("in 3 minutes")
        }
}
