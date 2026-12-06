package dev.kapsula.island.feature.behavior

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.model.WidgetSettings
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.service.widget.WidgetBinder
import dev.kapsula.island.service.widget.WidgetHost
import dev.kapsula.island.service.widget.WidgetProvider

/**
 * Экран «Виджет на острове» (05 §4.1, P-4; критерий F-14): выбор виджета,
 * который действие «Виджеты» показывает на раскрытой карточке.
 *
 * Привязка идёт только системным диалогом: он выдаёт разрешение на конкретный
 * id виджета, без него `bindAppWidgetIdIfAllowed` возвращает `false`.
 * Результат диалога приходит в Activity (см. MainActivity), экран просто читает
 * сохранённый id из настроек — поэтому перерисовывается сам после записи.
 */
@Composable
fun WidgetScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val activity = context.findActivity()
    // Единственное место, где создаётся хост для привязки: start() в DisposableEffect,
    // stop() в onDispose — иначе приёмник обновлений держал бы экран в памяти.
    val host = remember { WidgetHost(context) }
    var providers by remember { mutableStateOf<List<WidgetProvider>>(emptyList()) }
    DisposableEffect(host) {
        host.start()
        providers = host.providers()
        onDispose { host.stop() }
    }

    val currentId = settings.widget.appWidgetId
    val currentLabel = widgetLabel(context, host, currentId)

    SubScreenScaffold(
        title = stringResource(R.string.behavior_widget_title),
        subtitle = stringResource(R.string.behavior_widget_screen_subtitle),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin)) {
            SectionHint(stringResource(R.string.behavior_widget_screen_hint))
            Spacer(Modifier.height(8.dp))
            KapsulaCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.behavior_widget_current),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = currentLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    TextButton(
                        onClick = {
                            // Освобождаем id в системе: иначе он остался бы выделенным за хостом.
                            if (currentId != WidgetSettings.NO_WIDGET) {
                                runCatching { host.deleteAppWidgetId(currentId) }
                            }
                            updater.update { current -> current.copy(widget = WidgetSettings()) }
                        },
                        enabled = currentId != WidgetSettings.NO_WIDGET,
                    ) {
                        Text(
                            text = stringResource(R.string.behavior_widget_remove),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (providers.isEmpty()) {
                SectionHint(stringResource(R.string.behavior_widget_providers_empty))
            } else {
                SectionHint(stringResource(R.string.behavior_widget_providers_hint))
                KapsulaCard {
                    Column {
                        providers.forEachIndexed { index, provider ->
                            NavRow(
                                purrIndex = index,
                                title = provider.label,
                                subtitle = providerPackage(provider.key),
                                icon = Icons.Filled.Widgets,
                                onClick = {
                                    // startActivityForResult требует Activity: из сервиса диалог не открыть.
                                    activity?.let { owner ->
                                        WidgetBinder.requestBind(owner, host, provider.key)
                                    }
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Подпись текущего выбора: имя провайдера, «Виджет недоступен» или «Не выбран». */
private fun widgetLabel(context: Context, host: WidgetHost, appWidgetId: Int): String {
    if (appWidgetId == WidgetSettings.NO_WIDGET) return context.getString(R.string.behavior_widget_none)
    // Провайдер мог исчезнуть (приложение удалили) — честно говорим об этом.
    return host.provider(appWidgetId)?.label ?: context.getString(R.string.behavior_widget_unavailable)
}

/** Пакет провайдера для подписи строки: по нему видно, из какого приложения виджет. */
private fun providerPackage(providerKey: String): String =
    ComponentName.unflattenFromString(providerKey)?.packageName ?: providerKey

/**
 * Activity из контекста Compose: `LocalContext` может быть обёрткой темы,
 * а `startActivityForResult` есть только у Activity.
 */
private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
