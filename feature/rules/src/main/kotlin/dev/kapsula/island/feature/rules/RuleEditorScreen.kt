package dev.kapsula.island.feature.rules

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.model.GestureType
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.Rule
import dev.kapsula.island.core.model.RuleCondition
import dev.kapsula.island.core.model.RuleConditionType
import dev.kapsula.island.core.model.RuleStateCatalog
import dev.kapsula.island.core.model.RuleTime
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.platform.ActionTitles
import dev.kapsula.island.core.platform.AppDirectory
import dev.kapsula.island.core.platform.RuleStateTitles
import dev.kapsula.island.core.platform.RuleTextRes
import dev.kapsula.island.core.ui.components.ActionWizard
import dev.kapsula.island.core.ui.components.AppPickerList
import dev.kapsula.island.core.ui.components.KapsulaCard
import dev.kapsula.island.core.ui.components.SectionHint
import dev.kapsula.island.core.ui.components.SubScreenScaffold
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens

/**
 * Редактор правила «если … → действие» (05 §4.1, P-8): название, условия (приложение,
 * время, состояние) и действие из общего мастера. Правки копятся в черновике и
 * записываются кнопкой «Сохранить», чтобы незаполненное правило не попадало в настройки.
 */
@Composable
fun RuleEditorScreen(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    ruleId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    gesture: GestureType? = null,
) {
    val context = LocalContext.current
    val existing = settings.rules.firstOrNull { it.id == ruleId }
    var draft by remember(ruleId, gesture) {
        mutableStateOf(existing ?: Rule(id = ruleId, action = ActionSpec(DEFAULT_ACTION), gesture = gesture))
    }
    var mode by remember { mutableStateOf(EditorMode.MAIN) }

    val appLabel: (String) -> String = { packageName -> AppDirectory.label(context, packageName) }
    val actionTitle: (String) -> String = { id -> ActionTitles.title(context, id) }
    val problem = draft.problem(context)

    SubScreenScaffold(
        title =
            if (existing == null) {
                stringResource(R.string.rules_editor_new_title)
            } else {
                stringResource(R.string.rules_editor_title)
            },
        subtitle = stringResource(R.string.rules_editor_subtitle),
        onBack = { if (mode == EditorMode.MAIN) onBack() else mode = EditorMode.MAIN },
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = LocalKapsulaDimens.current.pageMargin)) {
            when (mode) {
                EditorMode.PICK_APP -> AppPickerList(
                    apps = remember { AppDirectory.launchable(context) },
                    onPick = { app ->
                        draft = draft.withCondition(RuleCondition(RuleConditionType.APP, app.packageName))
                        mode = EditorMode.MAIN
                    },
                )

                EditorMode.PICK_STATE -> StateList { key ->
                    draft = draft.withCondition(RuleCondition(RuleConditionType.STATE, key))
                    mode = EditorMode.MAIN
                }

                EditorMode.PICK_TIME -> TimeFields(
                    value = draft.conditions.firstOrNull { it.type == RuleConditionType.TIME }?.value.orEmpty(),
                    onDone = { range ->
                        draft = draft.withCondition(RuleCondition(RuleConditionType.TIME, range))
                        mode = EditorMode.MAIN
                    },
                )

                EditorMode.PICK_ACTION -> ActionWizard(
                    current = draft.action,
                    allowRules = false,
                    onAction = { action ->
                        draft = draft.copy(action = action)
                        mode = EditorMode.MAIN
                    },
                )

                EditorMode.MAIN -> EditorBody(
                    draft = draft,
                    sentence = RuleTextRes.rule(context, draft, actionTitle, appLabel),
                    problem = problem,
                    onTitleChange = { draft = draft.copy(title = it) },
                    onConditionClick = { condition ->
                        mode =
                            when (condition.type) {
                                RuleConditionType.APP -> EditorMode.PICK_APP
                                RuleConditionType.TIME -> EditorMode.PICK_TIME
                                RuleConditionType.STATE -> EditorMode.PICK_STATE
                            }
                    },
                    onConditionRemove = { condition ->
                        draft = draft.copy(conditions = draft.conditions - condition)
                    },
                    onAddCondition = { mode = EditorMode.PICK_APP },
                    onAddStateCondition = { mode = EditorMode.PICK_STATE },
                    onAddTimeCondition = { mode = EditorMode.PICK_TIME },
                    onPickAction = { mode = EditorMode.PICK_ACTION },
                    onSave = {
                        updater.update { it.withRule(draft) }
                        onBack()
                    },
                    onDelete =
                        if (existing == null) {
                            null
                        } else {
                            {
                                updater.update { it.copy(rules = it.rules.filterNot { rule -> rule.id == draft.id }) }
                                onBack()
                            }
                        },
                )
            }
        }
    }
}

/** Основной вид редактора: условия, действие и кнопки. */
@Composable
@Suppress("LongParameterList")
private fun EditorBody(
    draft: Rule,
    sentence: String,
    problem: String?,
    onTitleChange: (String) -> Unit,
    onConditionClick: (RuleCondition) -> Unit,
    onConditionRemove: (RuleCondition) -> Unit,
    onAddCondition: () -> Unit,
    onAddStateCondition: () -> Unit,
    onAddTimeCondition: () -> Unit,
    onPickAction: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    val appLabel: (String) -> String = { packageName -> AppDirectory.label(context, packageName) }

    OutlinedTextField(
        value = draft.title,
        onValueChange = onTitleChange,
        singleLine = true,
        label = { Text(stringResource(R.string.rules_editor_name_label)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    SectionHint(sentence)
    SectionHint(stringResource(R.string.rules_editor_conditions_hint))
    KapsulaCard {
        Column {
            draft.conditions.forEach { condition ->
                ConditionRow(
                    text = RuleTextRes.condition(context, condition, appLabel),
                    onClick = { onConditionClick(condition) },
                    onRemove = { onConditionRemove(condition) },
                )
            }
            AddConditionRow(
                onPickApp = onAddCondition,
                onPickTime = onAddTimeCondition,
                onPickState = onAddStateCondition,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    KapsulaCard {
        ConditionRow(
            text =
                if (draft.action.id.isEmpty()) {
                    stringResource(R.string.rules_editor_action_choose)
                } else {
                    stringResource(R.string.rules_editor_action, actionSentence(context, draft))
                },
            onClick = onPickAction,
            onRemove = null,
        )
    }
    if (problem != null) {
        SectionHint(problem)
    }
    Spacer(Modifier.height(12.dp))
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = onSave, enabled = problem == null, modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.rules_editor_save))
        }
        if (onDelete != null) {
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.rules_editor_delete),
                )
            }
        }
    }
    Spacer(Modifier.height(24.dp))
}

/** Строка условия: нажатие меняет значение, корзина удаляет. */
@Composable
private fun ConditionRow(
    text: String,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.rules_editor_remove_condition),
                )
            }
        }
    }
}

/** Три кнопки добавления условия: приложение, время, состояние. */
@Composable
private fun AddConditionRow(
    onPickApp: () -> Unit,
    onPickTime: () -> Unit,
    onPickState: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        TextButton(onClick = onPickApp) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = null)
            Text(text = stringResource(R.string.rules_editor_add_app))
        }
        TextButton(onClick = onPickTime) { Text(text = stringResource(R.string.rules_editor_add_time)) }
        TextButton(onClick = onPickState) { Text(text = stringResource(R.string.rules_editor_add_state)) }
    }
}

/** Список состояний устройства как условие правила. */
@Composable
private fun StateList(onPick: (String) -> Unit) {
    val context = LocalContext.current
    KapsulaCard {
        Column {
            RuleStateCatalog.ALL.forEach { option ->
                val title = RuleStateTitles.title(context, option.key)
                val subtitle = RuleStateTitles.subtitle(context, option.key)
                ConditionRow(
                    text = "$title — $subtitle",
                    onClick = { onPick(option.key) },
                    onRemove = null,
                )
            }
        }
    }
}

/** Диапазон времени «HH:mm-HH:mm» для условия правила. */
@Composable
private fun TimeFields(
    value: String,
    onDone: (String) -> Unit,
) {
    val parts = value.split('-')
    var start by remember { mutableStateOf(parts.getOrNull(0)?.trim().orEmpty().ifEmpty { DEFAULT_START }) }
    var end by remember { mutableStateOf(parts.getOrNull(1)?.trim().orEmpty().ifEmpty { DEFAULT_END }) }
    val valid = RuleTime.isRange("$start-$end")

    SectionHint(stringResource(R.string.rules_editor_time_hint))
    OutlinedTextField(
        value = start,
        onValueChange = { start = it },
        singleLine = true,
        label = { Text(stringResource(R.string.rules_editor_time_start)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = end,
        onValueChange = { end = it },
        singleLine = true,
        label = { Text(stringResource(R.string.rules_editor_time_end)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    Button(onClick = { onDone("$start-$end") }, enabled = valid, modifier = Modifier.fillMaxWidth()) {
        Text(text = stringResource(R.string.rules_editor_done))
    }
}

/** Описание действия правила для строки в редакторе. */
private fun actionSentence(
    context: Context,
    draft: Rule,
): String = ActionTitles.title(context, draft.action.id)

/** Что мешает сохранить правило: нет действия или заполнены не все условия. */
private fun Rule.problem(context: Context): String? = when {
    action.id.isEmpty() || action.id == "rules" -> context.getString(R.string.rules_error_no_action)
    gesture != null && conditions.isEmpty() -> context.getString(R.string.rules_error_need_condition)
    else -> conditions.firstNotNullOfOrNull { condition -> condition.problem(context) }
}

/** Проверка одного условия: пустое значение не даёт сохранить правило. */
private fun RuleCondition.problem(context: Context): String? =
    when (type) {
        RuleConditionType.APP ->
            if (value.isEmpty()) context.getString(R.string.rules_error_no_app) else null

        RuleConditionType.TIME ->
            if (RuleTime.isRange(value)) null else context.getString(R.string.rules_error_bad_time)

        RuleConditionType.STATE ->
            if (RuleStateCatalog.find(value) == null) context.getString(R.string.rules_error_no_state) else null
    }

/** Условие заменяет прежнее условие того же типа: их в правиле не больше одного. */
private fun Rule.withCondition(condition: RuleCondition): Rule =
    copy(conditions = conditions.filterNot { it.type == condition.type } + condition)

/** Режимы редактора: основной вид и шаги выбора значений. */
private enum class EditorMode { MAIN, PICK_APP, PICK_TIME, PICK_STATE, PICK_ACTION }

private const val DEFAULT_ACTION = "island_expand"

/** Значения полей времени по умолчанию: рабочий день, если правило только создаётся. */
private const val DEFAULT_START = "09:00"
private const val DEFAULT_END = "18:00"
