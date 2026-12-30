// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.notifications.RestrictedSettingsHint
import me.ax4w.tessera.notifications.rememberMayHaveRestrictedSettings
import me.ax4w.tessera.photos.PhotoAccess
import me.ax4w.tessera.photos.rememberPhotoAccessRequest
import me.ax4w.tessera.settings.settingsViewModel
import me.ax4w.tessera.ui.AddAppsDialog
import me.ax4w.tessera.ui.SystemBarIconsEffect
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.ui.startActivitySafely
import me.ax4w.tessera.weather.WeatherLocation
import me.ax4w.tessera.weather.hasCoarseLocationPermission
import me.ax4w.tessera.weather.rememberLocationAccessRequest

/** The steps of the first-run setup, in order. */
private enum class OnboardingStep { Home, Extras }

/** Fraction (1/n) of the width a step travels while sliding in and out. */
private const val SLIDE_DIVISOR = 4

/** Side of the cookie behind the first step's icon. */
private val HERO_SIZE = 144.dp

/** Side of the round badge behind a card's icon. */
private val BADGE_SIZE = 48.dp

/** Space between a card's icon badge and its text. */
private val BADGE_GAP = 16.dp

/**
 * The first-run setup, shown instead of the start screen until it is finished: first making
 * Tessera the home app, then the optional permissions that switch on live tile features. Back from
 * the second step returns to the first (when there is a first step to return to).
 *
 * @param onFinish called when the user is done; the start screen follows.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var homeRoleHeld by remember { mutableStateOf(context.isHomeRoleHeld()) }
    var step by rememberSaveable { mutableStateOf(if (homeRoleHeld) OnboardingStep.Extras else OnboardingStep.Home) }
    LifecycleResumeEffect(Unit) {
        homeRoleHeld = context.isHomeRoleHeld()
        onPauseOrDispose {}
    }
    // Being the home app (just granted, or granted behind our back) makes the first step pointless.
    LaunchedEffect(homeRoleHeld) { if (homeRoleHeld) step = OnboardingStep.Extras }
    // The first step has nowhere to go back to; consume back so the home activity never closes.
    BackHandler(enabled = step == OnboardingStep.Home || !homeRoleHeld) {
        if (step == OnboardingStep.Extras) step = OnboardingStep.Home
    }
    SystemBarIconsEffect(darkIcons = !isSystemInDarkTheme())

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val direction = if (targetState == OnboardingStep.Extras) 1 else -1
                (slideInHorizontally { direction * it / SLIDE_DIVISOR } + fadeIn()) togetherWith
                    (slideOutHorizontally { -direction * it / SLIDE_DIVISOR } + fadeOut())
            },
            label = "onboarding-step",
        ) { current ->
            when (current) {
                OnboardingStep.Home -> HomeStep(onNext = { step = OnboardingStep.Extras })
                OnboardingStep.Extras -> ExtrasStep(onDone = onFinish)
            }
        }
    }
}

/**
 * Step 1: asks to become the home app. Granting (or "Not now") moves on; the system dialog may also
 * be answered "no", which counts as "not now".
 *
 * @param onNext moves to the second step.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeStep(onNext: () -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onNext() }
    StepFrame(
        actions = {
            Button(onClick = { launcher.launch(context.homeRoleRequestIntent()) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.onboarding_home_button), textAlign = TextAlign.Center)
            }
            TextButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.onboarding_not_now), textAlign = TextAlign.Center)
            }
        },
    ) {
        Spacer(Modifier.height(32.dp))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(HERO_SIZE)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_onboarding_home),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(HERO_SIZE / 2),
            )
        }
        Spacer(Modifier.height(32.dp))
        Text(
            text = stringResource(R.string.onboarding_home_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.onboarding_home_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Step 2: one card per optional permission. Cards show a check once their permission is held,
 * which is re-read whenever the screen comes back (the notification access page is a separate screen).
 *
 * @param onDone finishes the setup.
 */
@Composable
private fun ExtrasStep(onDone: () -> Unit) {
    val context = LocalContext.current
    val container = appContainer()
    val settings = settingsViewModel()
    val notificationsGranted by settings.notificationAccessGranted.collectAsStateWithLifecycle()
    val photoAccess by container.photoRepository.access.collectAsStateWithLifecycle()
    var locationGranted by remember { mutableStateOf(context.hasCoarseLocationPermission()) }
    LifecycleResumeEffect(Unit) {
        settings.refreshNotificationAccess()
        container.photoRepository.refreshAccess()
        locationGranted = context.hasCoarseLocationPermission()
        onPauseOrDispose {}
    }
    val requestLocation = rememberLocationAccessRequest(blockedText = R.string.onboarding_location_blocked_text) {
        settings.setWeatherLocation(WeatherLocation.Automatic)
        locationGranted = true
    }
    val requestPhotos = rememberPhotoAccessRequest()
    var addingApps by rememberSaveable { mutableStateOf(false) }
    val mayHaveRestrictedSettings = rememberMayHaveRestrictedSettings()

    StepFrame(
        actions = {
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.onboarding_done), textAlign = TextAlign.Center)
            }
        },
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.onboarding_extras_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.fillMaxWidth().semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_extras_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExtraCard(
                icon = R.drawable.ic_onboarding_notifications,
                title = R.string.onboarding_notifications_title,
                reason = R.string.onboarding_notifications_reason,
                granted = notificationsGranted,
                buttonLabel = R.string.onboarding_notifications_button,
                onRequest = { context.startActivitySafely(settings.notificationAccessIntent()) },
            ) {
                if (mayHaveRestrictedSettings) RestrictedSettingsHint()
            }
            ExtraCard(
                icon = R.drawable.ic_weather_my_location,
                title = R.string.onboarding_location_title,
                reason = R.string.onboarding_location_reason,
                granted = locationGranted,
                buttonLabel = R.string.onboarding_allow,
                onRequest = requestLocation,
            )
            ExtraCard(
                icon = R.drawable.ic_tile_photos,
                title = R.string.onboarding_photos_title,
                reason = R.string.onboarding_photos_reason,
                granted = photoAccess != PhotoAccess.None,
                buttonLabel = R.string.onboarding_allow,
                onRequest = requestPhotos,
            )
        }
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(onClick = { addingApps = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_apps_title), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(16.dp))
    }
    if (addingApps) AddAppsDialog(onAdd = settings::addApps, onDismiss = { addingApps = false })
}

/**
 * The frame of a step: scrollable [content] (so large fonts never push anything off screen) above
 * pinned [actions], inside the system bars.
 */
@Composable
private fun StepFrame(
    actions: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            content = content,
        )
        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            actions()
        }
    }
}

/**
 * One optional permission: an icon, its name, a line on what it is for, and either the button that
 * asks for it or a check once it is held. Announced as one item with its state.
 *
 * @param granted whether the permission is held.
 * @param buttonLabel text of the button that asks for it.
 * @param onRequest asks for the permission.
 * @param extra optional content under the reason, e.g. a hint; aligned with the text, not the icon.
 */
@Composable
private fun ExtraCard(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes reason: Int,
    granted: Boolean,
    @StringRes buttonLabel: Int,
    onRequest: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val state = stringResource(if (granted) R.string.onboarding_state_granted else R.string.onboarding_state_not_granted)
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { stateDescription = state },
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(BADGE_GAP)) {
                Box(
                    Modifier.size(BADGE_SIZE).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(reason),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(Modifier.padding(start = BADGE_SIZE + BADGE_GAP)) { extra() }
            Spacer(Modifier.height(8.dp))
            if (granted) {
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_tile_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.onboarding_state_granted), color = MaterialTheme.colorScheme.primary)
                }
            } else {
                FilledTonalButton(onClick = onRequest, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(buttonLabel))
                }
            }
        }
    }
}
