package dev.kapsula.island.feature.rules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.Rule
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.platform.ActionTitles
import dev.kapsula.island.core.platform.AppDirectory
import dev.kapsula.island.core.platform.RuleTextRes
import dev.kapsula.island.core.ui.components.ActionWizard
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.NavRow
import dev.kapsula.island.core.ui.components.SectionLabel
import dev.kapsula.island.core.ui.components.KapsulaSwitch
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/** Идентификатор нового правила: редактор создаёт его по этому значению. */
const val NEW_RULE_ID: String = "new"

/** Уникальный идентификатор правила: время в 36-ричной записи, порядок в списке задаёт пользователь. */
private const val RADIX_36 = 36


fun newRuleId(): String = "rule-" + System.currentTimeMillis().toString(RADIX_36)

/** Existing shared rules and separate rule sets for each gesture. */
@Composable
fun RulesScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onOpenRule: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    gesture: GestureType? = null,
    gestureTitle: String? = null,
) {
    val context = LocalContext.current
    val dimens = LocalKapsulaDimens.current
    val appLabel: (String) -> String = { packageName -> AppDirectory.label(context, packageName) }
    val actionTitle: (String) -> String = { id -> ActionTitles.title(context, id) }
    val visibleRules = settings.rules.filter { it.gesture == gesture }
    val fallback = if (gesture == null) null else visibleRules.firstOrNull { it.conditions.isEmpty() }
    val conditionalRules = if (gesture == null) visibleRules else visibleRules.filter { it.conditions.isNotEmpty() }
    var pickingFallback by remember(gesture) { mutableStateOf(false) }

    SubScreenScaffold(
        title = gestureTitle ?: stringResource(R.string.rules_screen_title),
        subtitle = stringResource(R.string.rules_screen_subtitle),
        onBack = { if (pickingFallback) pickingFallback = false else onBack() },
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = dimens.pageMargin)) {
            if (pickingFallback && gesture != null) {
                ActionWizard(
                    current = fallback?.action,
                    allowRules = false,
                    onAction = { action ->
                        updater.update { current ->
                            val next = Rule(
                                id = fallback?.id ?: "fallback-${gesture.name}",
                                action = action,
                                gesture = gesture,
                            )
                            current.copy(rules = current.rules.filterNot {
                                it.gesture == gesture && it.conditions.isEmpty()
                            } + next)
                        }
                        pickingFallback = false
                    },
                )
            } else {
                SectionHint(stringResource(R.string.rules_screen_hint))
                if (conditionalRules.isEmpty()) {
                    SectionHint(stringResource(R.string.rules_empty))
                } else {
                    KapsulaCard {
                        Column {
                            conditionalRules.forEach { rule ->
                                RuleRow(
                                    title = RuleTextRes.title(context, rule, actionTitle, appLabel),
                                    enabled = rule.enabled,
                                    onEnabledChange = { enabled ->
                                        updater.update { it.withRule(rule.copy(enabled = enabled)) }
                                    },
                                    onClick = { onOpenRule(rule.id) },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onOpenRule(newRuleId()) }, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.rules_add))
                }
                if (gesture != null) {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel(stringResource(R.string.rules_otherwise))
                    SectionHint(stringResource(R.string.rules_otherwise_hint))
                    KapsulaCard {
                        Column {
                            NavRow(
                                title = fallback?.action?.let { actionTitle(it.id) }
                                    ?: stringResource(R.string.rules_use_shared),
                                subtitle = fallback?.action?.params?.get("package")?.let(appLabel)
                                    ?: stringResource(R.string.rules_otherwise_hint),
                                onClick = { pickingFallback = true },
                            )
                            if (fallback != null) {
                                TextButton(onClick = {
                                    updater.update { current ->
                                        current.copy(rules = current.rules.filterNot {
                                            it.gesture == gesture && it.conditions.isEmpty()
                                        })
                                    }
                                }) { Text(stringResource(R.string.rules_use_shared)) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Строка правила: описание, переключатель и переход в редактор. */
@Composable
private fun RuleRow(
    title: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        KapsulaSwitch(checked = enabled, onCheckedChange = onEnabledChange)
    }
}

/** Замена правила с тем же идентификатором на месте (порядок списка = приоритет). */
fun KapsulaSettings.withRule(rule: Rule): KapsulaSettings {
    val index = rules.indexOfFirst { it.id == rule.id }
    val updated =
        if (index >= 0) {
            rules.toMutableList().apply { this[index] = rule }
        } else {
            rules + rule
        }
    return copy(rules = updated)
}
