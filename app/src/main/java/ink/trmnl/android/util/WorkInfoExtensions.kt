package ink.trmnl.android.util

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.work.WorkInfo
import ink.trmnl.android.ui.icons.Icons
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Represents the display information for the next image refresh.
 * @see [WorkInfo.nextRunTime]
 */
data class NextImageRefreshDisplayInfo(
    val workerState: WorkInfo.State,
    val timeUntilNextRefresh: String,
    val nextRefreshOnDateTime: String,
    val nextRefreshTimeMillis: Long,
)

/**
 * Returns `true` when periodic work is in an active/scheduled state
 * ([WorkInfo.State.ENQUEUED], [WorkInfo.State.RUNNING], or [WorkInfo.State.BLOCKED]).
 */
fun WorkInfo.State?.isScheduledActive(): Boolean =
    this == WorkInfo.State.ENQUEUED ||
        this == WorkInfo.State.RUNNING ||
        this == WorkInfo.State.BLOCKED

fun WorkInfo.State?.toDisplayString(): String =
    when (this) {
        WorkInfo.State.ENQUEUED -> "Scheduled"
        WorkInfo.State.RUNNING -> "Running now"
        WorkInfo.State.SUCCEEDED -> "Completed successfully"
        WorkInfo.State.FAILED -> "Failed"
        WorkInfo.State.BLOCKED -> "Waiting for conditions"
        WorkInfo.State.CANCELLED -> "Cancelled\nValidate and continue to reschedule"
        null -> "Unknown"
    }

@Composable
fun WorkInfo.State?.toColor(): Color =
    when (this) {
        WorkInfo.State.ENQUEUED -> MaterialTheme.colorScheme.primary
        WorkInfo.State.RUNNING -> MaterialTheme.colorScheme.tertiary
        WorkInfo.State.SUCCEEDED -> MaterialTheme.colorScheme.primary
        WorkInfo.State.FAILED -> MaterialTheme.colorScheme.error
        WorkInfo.State.BLOCKED -> MaterialTheme.colorScheme.secondary
        WorkInfo.State.CANCELLED -> MaterialTheme.colorScheme.error
        null -> MaterialTheme.colorScheme.onSurface
    }

@Composable
fun WorkInfo.State?.toIcon(): ImageVector =
    when (this) {
        WorkInfo.State.ENQUEUED -> Icons.Default.Refresh
        WorkInfo.State.RUNNING -> Icons.Default.PlayArrow
        WorkInfo.State.SUCCEEDED -> Icons.Default.CheckCircle
        WorkInfo.State.FAILED -> Icons.Default.Warning
        WorkInfo.State.BLOCKED -> Icons.Default.Clear
        WorkInfo.State.CANCELLED -> Icons.Default.Clear
        null -> Icons.Default.Refresh
    }

/**
 * Maps a [WorkInfo] into display-ready countdown and next-schedule details.
 *
 * Positive durations under 1 second (`< 1000ms`) and elapsed times format as `"any moment now"`,
 * while longer durations format with singular/plural seconds, minutes, or hours.
 *
 * @param nowEpochMilli Reference epoch timestamp in milliseconds used to compute remaining time
 *                      (defaults to current wall-clock time; injectable for deterministic testing).
 */
fun WorkInfo?.nextRunTime(nowEpochMilli: Long = Instant.now().toEpochMilli()): NextImageRefreshDisplayInfo? {
    if (this == null) {
        return null
    }

    val formatter = DateTimeFormatter.ofPattern("MMM dd 'at' hh:mm:ss a")
    val nextRunTime: String =
        Instant
            .ofEpochMilli(nextScheduleTimeMillis)
            .atZone(ZoneId.systemDefault())
            .format(formatter)

    val timeUntil = nextScheduleTimeMillis - nowEpochMilli
    val timeUntilText =
        when {
            timeUntil < 1000 -> {
                "any moment now"
            }

            timeUntil < 60000 -> {
                val seconds = timeUntil / 1000
                "in $seconds ${if (seconds == 1L) "second" else "seconds"}"
            }

            timeUntil < 3600000 -> {
                val minutes = timeUntil / 60000
                "in $minutes ${if (minutes == 1L) "minute" else "minutes"}"
            }

            else -> {
                val hours = timeUntil / 3600000
                "in $hours ${if (hours == 1L) "hour" else "hours"}"
            }
        }
    return NextImageRefreshDisplayInfo(
        workerState = state,
        timeUntilNextRefresh = timeUntilText,
        nextRefreshOnDateTime = nextRunTime,
        nextRefreshTimeMillis = nextScheduleTimeMillis,
    )
}
