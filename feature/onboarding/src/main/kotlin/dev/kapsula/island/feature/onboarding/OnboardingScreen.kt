package dev.kapsula.island.feature.onboarding

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.kapsula.island.core.platform.PermissionIntents
import dev.kapsula.island.core.platform.PermissionStatus
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.OemBackgroundHelp
import dev.kapsula.island.core.ui.components.RestrictedSettingsHelp
import dev.kapsula.island.core.ui.components.rememberAccessibilityConsent
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/** Шаги онбординга в порядке из 07 §5. */
private enum class Step(
    @StringRes val title: Int,
    @StringRes val description: Int,
) {
    WELCOME(R.string.onboarding_welcome_title, R.string.onboarding_welcome_description),
    ACCESSIBILITY(R.string.onboarding_accessibility_title, R.string.onboarding_accessibility_description),
    LISTENER(R.string.onboarding_listener_title, R.string.onboarding_listener_description),
    NOTIFICATIONS(R.string.onboarding_notifications_title, R.string.onboarding_notifications_description),
    BATTERY(R.string.onboarding_battery_title, R.string.onboarding_battery_description),
    DONE(R.string.onboarding_done_title, R.string.onboarding_done_description),
}

/** Код запроса POST_NOTIFICATIONS: результат читает `PermissionStatus`, а не колбэк. */
private const val NOTIFICATIONS_REQUEST_CODE = 74

/**
 * Доступ одного шага: заголовок карточки, подпись действия и цель перехода.
 * `target == null` — доступ выдаётся системным диалогом, а не экраном настроек.
 */
private data class PermissionState(
    val granted: Boolean,
    @StringRes val grantLabel: Int,
    val target: Intent?,
    @StringRes val hint: Int? = null,
)

/**
 * Онбординг разрешений (07 §5): доступы запрашиваются по одному, с объяснением
 * «зачем» и без стены диалогов. Любой шаг можно отклонить — тогда соответствующий
 * пункт настроек покажет «нужно разрешение» и кнопку включения.
 */
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = LocalKapsulaDimens.current
    val steps = Step.entries
    var step by rememberSaveable { mutableStateOf(Step.WELCOME) }
    var refresh by remember { mutableStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .safeDrawingPadding()
                .padding(horizontal = dimens.pageMargin, vertical = 24.dp),
    ) {
        StepHeader(step = step)
        Spacer(Modifier.height(20.dp))
        // Прокрутка только внутри содержимого шага: наружу экран не растёт.
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
        ) {
            StepBody(
                step = step,
                refresh = refresh,
                onRefresh = { refresh++ },
                onStart = { step = Step.ACCESSIBILITY },
            )
        }
        Spacer(Modifier.height(16.dp))
        BottomActions(
            isLast = step == Step.DONE,
            onSkip = onFinish,
            onNext = {
                if (step == Step.DONE) {
                    onFinish()
                } else {
                    step = steps[(step.ordinal + 1).coerceAtMost(steps.lastIndex)]
                }
            },
        )
    }
}

/** Верх экрана: точки прогресса, заголовок шага и пояснение. */
@Composable
private fun StepHeader(
    step: Step,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        StepDots(current = step.ordinal, total = Step.entries.size)
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(step.title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(step.description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Точки прогресса: пройденные и текущая — акцентные, остальные — фон поверхности. */
@Composable
private fun StepDots(
    current: Int,
    total: Int,
) {
    val progress = stringResource(R.string.onboarding_progress, current + 1, total)
    Row(
        modifier = Modifier.semantics { contentDescription = progress },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(total) { index ->
            Box(
                modifier =
                    Modifier
                        .size(if (index == current) 10.dp else 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (index <= current) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ),
            )
        }
    }
}

/** Содержимое текущего шага: карточка доступа, приветствие или финал. */
@Composable
private fun StepBody(
    step: Step,
    refresh: Int,
    onRefresh: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val permission = remember(step, refresh) { permissionState(step, context) }
    val requestAccessibility = rememberAccessibilityConsent()
    if (permission != null) {
        val showRestrictedGuide = !permission.granted && (step == Step.ACCESSIBILITY || step == Step.LISTENER)
        if (showRestrictedGuide) {
            RestrictedSettingsHelp(
                needsAccessibility = step == Step.ACCESSIBILITY,
                needsListener = step == Step.LISTENER,
                showInitialAction = true,
            )
        }
        PermissionCard(
            title = step.title,
            state = permission,
            essential = step == Step.ACCESSIBILITY,
            onGrant = if (showRestrictedGuide) null else {
                {
                    if (step == Step.ACCESSIBILITY && !permission.granted) requestAccessibility()
                    else grant(permission, context)
                }
            },
            onRefresh = onRefresh,
            modifier = modifier,
        )
        if (step == Step.BATTERY) OemBackgroundHelp()
    } else if (step == Step.WELCOME) {
        InfoCard(
            text = stringResource(R.string.onboarding_permissions_optional),
            buttonLabel = stringResource(R.string.onboarding_start),
            onButton = onStart,
            modifier = modifier,
        )
    } else {
        InfoCard(
            text = stringResource(R.string.onboarding_permissions_location),
            modifier = modifier,
        )
    }
}

/** Карточка доступа: статус, выдача и обновление статуса после возврата из настроек. */
@Composable
private fun PermissionCard(
    @StringRes title: Int,
    state: PermissionState,
    essential: Boolean,
    onGrant: (() -> Unit)?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hint = state.hint
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val statusColor = when {
        state.granted -> if (dark) Color(0xFF76DFA9) else Color(0xFF176A43)
        essential -> MaterialTheme.colorScheme.error
        else -> if (dark) Color(0xFFFFC477) else Color(0xFF805000)
    }
    KapsulaCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    when {
                        state.granted -> R.string.onboarding_granted
                        essential -> R.string.onboarding_required
                        else -> R.string.onboarding_recommended_access
                    },
                ),
                style = MaterialTheme.typography.labelMedium,
                color = statusColor,
            )
            if (hint != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (onGrant != null) {
                Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(state.grantLabel))
                }
            }
            TextButton(onClick = onRefresh) {
                Text(text = stringResource(R.string.onboarding_refresh), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Простая карточка шага: пояснение и необязательное действие (например, «Начать»). */
@Composable
private fun InfoCard(
    text: String,
    modifier: Modifier = Modifier,
    buttonLabel: String? = null,
    onButton: () -> Unit = {},
) {
    KapsulaCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (buttonLabel != null) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onButton, modifier = Modifier.fillMaxWidth()) {
                    Text(text = buttonLabel)
                }
            }
        }
    }
}

/** Низ экрана: «Пропустить» доступно всегда, «Далее» ведёт на следующий шаг. */
@Composable
private fun BottomActions(
    isLast: Boolean,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onSkip) {
            Text(
                text = stringResource(R.string.onboarding_skip),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(onClick = onNext) {
            Text(text = stringResource(if (isLast) R.string.onboarding_finish else R.string.onboarding_next))
        }
    }
}

/**
 * Доступ текущего шага (07 §5): `null` — шаг не про доступ.
 * Статус читается из `PermissionStatus`, поэтому пересчитывается по `refresh`.
 */
private fun permissionState(
    step: Step,
    context: Context,
): PermissionState? =
    when (step) {
        Step.ACCESSIBILITY -> {
            PermissionState(
                granted = PermissionStatus.accessibilityEnabled(context),
                grantLabel = R.string.onboarding_open_accessibility,
                target = PermissionIntents.accessibilitySettings(),
                hint = R.string.onboarding_accessibility_hint,
            )
        }

        Step.LISTENER -> {
            PermissionState(
                granted = PermissionStatus.notificationListenerEnabled(context),
                grantLabel = R.string.onboarding_open_listener,
                target = PermissionIntents.notificationListenerSettings(),
            )
        }

        Step.NOTIFICATIONS -> {
            PermissionState(
                granted = PermissionStatus.notificationsGranted(context),
                grantLabel = R.string.onboarding_allow_notifications,
                target = null,
            )
        }

        Step.BATTERY -> {
            PermissionState(
                granted = PermissionStatus.batteryOptimizationIgnored(context),
                grantLabel = R.string.onboarding_open_battery,
                target = PermissionIntents.batteryOptimizationSettings(),
            )
        }

        Step.WELCOME, Step.DONE -> {
            null
        }
    }

/**
 * Выполняет действие доступа: открывает системный экран либо просит
 * POST_NOTIFICATIONS штатным API платформы (модуль не тянет activity-compose).
 */
private fun grant(
    state: PermissionState,
    context: Context,
) {
    val target = state.target
    if (target != null) {
        context.startActivity(target)
        return
    }
    val activity = context.findActivity() ?: return
    activity.requestPermissions(
        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
        NOTIFICATIONS_REQUEST_CODE,
    )
}

/** Activity из контекста Compose: нужна для рантайм-запроса разрешения. */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
