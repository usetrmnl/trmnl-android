package ink.trmnl.android.ui.display

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_EXPANDED_LOWER_BOUND
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_MEDIUM_LOWER_BOUND
import ink.trmnl.android.R
import ink.trmnl.android.data.AppConfig.TRMNL_DEVICE_CONTROLS_URL
import ink.trmnl.android.data.AppConfig.TRMNL_SPECIAL_FUNCTIONS_HELP_URL
import ink.trmnl.android.ui.icons.Icons
import ink.trmnl.android.ui.theme.TrmnlDisplayAppTheme
import ink.trmnl.android.util.formatRefreshInterval
import ink.trmnl.android.work.TrmnlWorkScheduler

/**
 * Displays a set of configuration and control actions for the TRMNL display.
 *
 * This overlay provides quick access to common display controls such as:
 * - Manual refresh functionality
 * - Loading next playlist image
 * - Viewing refresh history logs
 * - Accessing app settings
 *
 * @param state The current state of the TRMNL mirror display, including refresh info and event sink.
 * @param modifier Modifier applied to the outer container.
 * @param windowSizeClass The current window size class, used to adapt the UI for different screen sizes.
 */
@Composable
internal fun OverlaySettingsView(
    state: TrmnlMirrorDisplayScreen.State,
    modifier: Modifier = Modifier,
    windowSizeClass: WindowSizeClass = currentWindowAdaptiveInfo().windowSizeClass,
) {
    val isExpandedWidth =
        windowSizeClass.isWidthAtLeastBreakpoint(WIDTH_DP_EXPANDED_LOWER_BOUND) ||
            windowSizeClass.isWidthAtLeastBreakpoint(WIDTH_DP_MEDIUM_LOWER_BOUND)

    val buttonHeight = if (isExpandedWidth) 52.dp else 48.dp
    val iconSize = if (isExpandedWidth) 22.dp else 20.dp

    OutlinedCard(
        modifier =
            modifier
                .padding(16.dp)
                .widthIn(max = 480.dp),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors =
            CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier =
                Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header
            Text(
                text = "Display Controls",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )

            // Status chip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Next refresh: ${state.nextImageRefreshIn}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            val configuredInterval = state.configuredRefreshIntervalSec
            if (state.isPeriodicRefreshScheduled &&
                configuredInterval != null &&
                configuredInterval > 0 &&
                configuredInterval < TrmnlWorkScheduler.WORK_MANAGER_MINIMUM_INTERVAL_SECONDS
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Refreshes every ${formatRefreshInterval(configuredInterval)} while active on screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Refresh rate notice",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text =
                                "Background refresh is every " +
                                    "${TrmnlWorkScheduler.WORK_MANAGER_MINIMUM_INTERVAL_MINUTES} min " +
                                    "when app is closed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Action 1: Configure TRMNL (Top action)
            OutlinedButton(
                onClick = {
                    state.eventSink(TrmnlMirrorDisplayScreen.Event.ConfigureRequested)
                },
                modifier = Modifier.fillMaxWidth().height(buttonHeight),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Configure TRMNL",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Action 2: Load Next Playlist Image (Primary action)
            Button(
                onClick = {
                    state.eventSink(TrmnlMirrorDisplayScreen.Event.LoadNextPlaylistItemImage)
                },
                modifier = Modifier.fillMaxWidth().height(buttonHeight),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Load Next Playlist Image",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Action 2b: Trigger configured special function (only for `/api/display` modes: BYOD master + BYOS)
            if (state.canRunSpecialFunction) {
                val configuredSpecialFunctionLabel = specialFunctionLabel(state.configuredSpecialFunction)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            state.eventSink(TrmnlMirrorDisplayScreen.Event.SpecialFunctionRequested)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = buttonHeight),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 44.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.bolt_24dp),
                            contentDescription = null,
                            modifier = Modifier.size(iconSize),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "Run Special Function",
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (configuredSpecialFunctionLabel != null) {
                                Text(
                                    text = configuredSpecialFunctionLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Layered over the button's trailing edge so the outline matches other full-width buttons
                    // while keeping the info icon a separate, accessible click target.
                    IconButton(
                        onClick = {
                            state.eventSink(TrmnlMirrorDisplayScreen.Event.SpecialFunctionInfoRequested)
                        },
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "About special function",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                }
            }

            // Action 3: Reload Image & Save Image
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        state.eventSink(TrmnlMirrorDisplayScreen.Event.RefreshCurrentPlaylistItemRequested)
                    },
                    modifier = Modifier.weight(1f).height(buttonHeight),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(iconSize),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reload Image",
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                FilledTonalButton(
                    onClick = {
                        state.eventSink(TrmnlMirrorDisplayScreen.Event.SaveImageRequested)
                    },
                    modifier = Modifier.height(buttonHeight),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.download_photo),
                        contentDescription = "Save Image",
                        modifier = Modifier.size(iconSize),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Action 4: View Image Refresh Logs
            OutlinedButton(
                onClick = {
                    state.eventSink(TrmnlMirrorDisplayScreen.Event.ViewLogsRequested)
                },
                modifier = Modifier.fillMaxWidth().height(buttonHeight),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.List,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "View Refresh Logs",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/**
 * Maps the server-reported `special_function` value to a human-readable label.
 * Returns null for unset/unknown/none values so no subtitle is shown.
 */
internal fun specialFunctionLabel(specialFunction: String?): String? =
    when (specialFunction?.trim()?.lowercase()) {
        "identify" -> "Identify"
        "sleep" -> "Sleep"
        "add_wifi" -> "Add Wi-Fi"
        "restart_playlist" -> "Restart Playlist"
        "rewind" -> "Rewind"
        "send_to_me" -> "Send to Me"
        "guest_mode" -> "Guest Mode"
        "refresh" -> "Refresh"
        "toggle_hold" -> "Toggle Repeat Screen"
        else -> null
    }

/**
 * Describes what a configured special function does, based on the official TRMNL documentation:
 * https://help.trmnl.com/en/articles/9672080-special-functions
 */
internal fun specialFunctionDescription(specialFunction: String?): String? =
    when (specialFunction?.trim()?.lowercase()) {
        "identify" -> {
            "Shows an identification screen with this device's friendly ID - helpful when you have " +
                "multiple devices."
        }

        "sleep" -> {
            "Puts the device to sleep for 8 hours."
        }

        "add_wifi" -> {
            "Opens the TRMNL Wi-Fi setup portal so you can connect to a new network without resetting " +
                "existing credentials."
        }

        "restart_playlist" -> {
            "Starts your playlist again from the first item - skipping multiple screens at once."
        }

        "rewind" -> {
            "Goes back to the previously viewed screen."
        }

        "send_to_me" -> {
            "Emails you the screen currently shown on the device."
        }

        "guest_mode" -> {
            "Switches the screen to a chosen guest playlist item for a set duration - handy when " +
                "guests are around."
        }

        "refresh" -> {
            "Fetches fresh data and re-renders the screen you're currently viewing. Your device shows " +
                "a \"Refreshing\" screen and updates about 30 seconds later."
        }

        "toggle_hold" -> {
            "Turns Repeat screen on or off: shows the current screen again when turned on, or moves " +
                "to the next screen right away when turned off."
        }

        else -> {
            null
        }
    }

/**
 * Functions handled by TRMNL hardware firmware; informational note for Android/BYOD users.
 */
internal fun isFirmwareOnlySpecialFunction(specialFunction: String?): Boolean =
    when (specialFunction?.trim()?.lowercase()) {
        "sleep", "add_wifi" -> true
        else -> false
    }

/**
 * Explains the currently configured special function and links to TRMNL's device controls and
 * official help article.
 */
@Composable
internal fun SpecialFunctionInfoDialog(
    configuredSpecialFunction: String?,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                painter = painterResource(R.drawable.bolt_24dp),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Special Function") },
        text = {
            SpecialFunctionInfoDialogContent(
                configuredSpecialFunction = configuredSpecialFunction,
                onOpenControls = { uriHandler.openUri(TRMNL_DEVICE_CONTROLS_URL) },
                onOpenHelp = { uriHandler.openUri(TRMNL_SPECIAL_FUNCTIONS_HELP_URL) },
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

/**
 * Shared dialog body used by [SpecialFunctionInfoDialog] and its Compose previews.
 */
@Composable
private fun SpecialFunctionInfoDialogContent(
    configuredSpecialFunction: String?,
    onOpenControls: () -> Unit,
    onOpenHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = specialFunctionLabel(configuredSpecialFunction)
    val description = specialFunctionDescription(configuredSpecialFunction)

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                text = if (label != null) "Currently set: $label" else "Not configured",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }

        if (label != null && description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Text(
                text = "No special function is currently configured for this device.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        if (isFirmwareOnlySpecialFunction(configuredSpecialFunction)) {
            Text(
                text = "This action is intended for TRMNL firmware devices and may not apply to this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = "Special functions are configured in TRMNL under Device Settings → Controls.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))

        Column(verticalArrangement = Arrangement.Top) {
            SpecialFunctionDialogLinkButton(
                text = "Open TRMNL device controls",
                onClick = onOpenControls,
            )
            SpecialFunctionDialogLinkButton(
                text = "Learn more about special functions",
                onClick = onOpenHelp,
            )
        }
    }
}

@Composable
private fun SpecialFunctionDialogLinkButton(
    text: String,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Link,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Preview(name = "Overlay Settings Preview")
@Composable
fun PreviewOverlaySettingsView() {
    TrmnlDisplayAppTheme {
        Surface {
            OverlaySettingsView(
                state =
                    TrmnlMirrorDisplayScreen.State(
                        imageUrl = null,
                        overlayControlsVisible = true,
                        nextImageRefreshIn = "5 minutes",
                        isLoading = false,
                        errorMessage = null,
                        saveImageResult = null,
                        eventSink = {},
                    ),
            )
        }
    }
}

@Preview(name = "Overlay Settings Preview - Clamped")
@Composable
fun PreviewOverlaySettingsViewClamped() {
    TrmnlDisplayAppTheme {
        Surface {
            OverlaySettingsView(
                state =
                    TrmnlMirrorDisplayScreen.State(
                        imageUrl = null,
                        overlayControlsVisible = true,
                        nextImageRefreshIn = "in 14 minutes",
                        isLoading = false,
                        errorMessage = null,
                        saveImageResult = null,
                        configuredRefreshIntervalSec = 240L,
                        eventSink = {},
                    ),
            )
        }
    }
}

/**
 * Previews render the dialog body inside a Surface instead of calling [AlertDialog] directly,
 * because Compose's `Dialog` window is not rendered by Android Studio's Layoutlib preview.
 */
@Composable
private fun SpecialFunctionInfoDialogPreviewContent(configuredSpecialFunction: String?) {
    TrmnlDisplayAppTheme {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.bolt_24dp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Special Function",
                    style = MaterialTheme.typography.headlineSmall,
                )
                SpecialFunctionInfoDialogContent(
                    configuredSpecialFunction = configuredSpecialFunction,
                    onOpenControls = {},
                    onOpenHelp = {},
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = {}) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Preview(name = "Special Function Info Dialog - Configured", showBackground = true)
@Composable
fun PreviewSpecialFunctionInfoDialogConfigured() {
    SpecialFunctionInfoDialogPreviewContent(configuredSpecialFunction = "identify")
}

@Preview(name = "Special Function Info Dialog - Not Configured", showBackground = true)
@Composable
fun PreviewSpecialFunctionInfoDialogNotConfigured() {
    SpecialFunctionInfoDialogPreviewContent(configuredSpecialFunction = null)
}

@Preview(name = "Special Function Info Dialog - Firmware Only", showBackground = true)
@Composable
fun PreviewSpecialFunctionInfoDialogFirmwareOnly() {
    SpecialFunctionInfoDialogPreviewContent(configuredSpecialFunction = "sleep")
}

@Preview(name = "Overlay Settings Preview - Special Function")
@Composable
fun PreviewOverlaySettingsViewWithSpecialFunction() {
    TrmnlDisplayAppTheme {
        Surface {
            OverlaySettingsView(
                state =
                    TrmnlMirrorDisplayScreen.State(
                        imageUrl = null,
                        overlayControlsVisible = true,
                        nextImageRefreshIn = "in 9 minutes",
                        isLoading = false,
                        errorMessage = null,
                        saveImageResult = null,
                        canRunSpecialFunction = true,
                        configuredSpecialFunction = "identify",
                        eventSink = {},
                    ),
            )
        }
    }
}
