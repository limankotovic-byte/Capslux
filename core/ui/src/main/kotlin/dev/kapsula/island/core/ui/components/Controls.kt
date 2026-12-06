package dev.kapsula.island.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kapsula.island.core.ui.R
import dev.kapsula.island.core.ui.theme.LocalKapsulaDimens
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import kotlinx.coroutines.delay
import dev.kapsula.island.core.ui.theme.isQuantumTheme

/** Единый стеклянный переключатель: действие остаётся у всей строки настроек. */
@Composable
fun KapsulaSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlassSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
    )
}

/**
 * Строка-переключатель: заголовок, пояснение, свитч (02 §3).
 *
 * Переключается вся строка: тач-таргет больше, а TalkBack читает заголовок,
 * пояснение и состояние как один элемент (02 §10). Свитч справа — только индикатор.
 */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .rainContact()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        KapsulaSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun SegmentedPair(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .selectableGroup()
                .clip(RoundedCornerShape(14.dp))
                .then(
                    if (LocalKapsulaGlass.current) {
                        Modifier.opticalGlassSurface(MaterialTheme.colorScheme.surfaceContainerHigh, 14.dp)
                    } else if (LocalKapsulaNeon.current
                        || LocalKapsulaCoral.current
                        || LocalDualToneTheme.current != null) {
                        Modifier.neonGlassOrb(RoundedCornerShape(14.dp))
                    } else {
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    },
                )
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val segment = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
                .then(
                    if (LocalDualToneTheme.current?.studio?.livingScene == true) {
                        Modifier.neonGlassSurface(RoundedCornerShape(10.dp), active = selected)
                    } else if (selected && LocalKapsulaGlass.current) {
                        Modifier.opticalGlassSurface(MaterialTheme.colorScheme.primaryContainer, 10.dp, active = true)
                    } else if (selected && isQuantumTheme()) {
                        Modifier.neonGlassSurface(RoundedCornerShape(10.dp), active = true)
                    } else {
                        Modifier.background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        )
                    },
                )
            Box(
                modifier = segment.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

/**
 * Ползунок с подписью и значением (08 §5: `SliderRow`), плюс кнопки «−»/«+»
 * для точной подстройки, как в оригинале.
 */
@Composable
fun SliderRow(
    label: String,
    value: Float,
    valueText: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    step: Float = 1f,
    steps: Int = 0,
    onDecrement: (() -> Unit)? = null,
    onIncrement: (() -> Unit)? = null,
) {
    val decreaseLabel = stringResource(R.string.core_action_decrease)
    val increaseLabel = stringResource(R.string.core_action_increase)
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onDecrement != null) {
                StepButton(Icons.Filled.Remove, AccessibilityText.stepAction(decreaseLabel, label), onDecrement)
            }
            GlassSlider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .semantics {
                            // Ползунок без подписи читается как «50 процентов» — добавляем
                            // название настройки и отформатированное значение (02 §10).
                            contentDescription = label
                            stateDescription = valueText
                        },
            )
            if (onIncrement != null) {
                StepButton(Icons.Filled.Add, AccessibilityText.stepAction(increaseLabel, label), onIncrement)
            }
        }
        if (step > 0f) Spacer(Modifier.height(2.dp))
    }
}

@Composable
fun StepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val decreaseLabel = stringResource(R.string.core_action_decrease)
    val increaseLabel = stringResource(R.string.core_action_increase)
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        StepButton(Icons.Filled.Remove, AccessibilityText.stepAction(decreaseLabel, label), onDecrement)
        Text(
            text = valueText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            // Ширина — минимум, чтобы значение не обрезалось при крупном системном шрифте.
            modifier = Modifier.widthIn(min = 84.dp),
        )
        StepButton(Icons.Filled.Add, AccessibilityText.stepAction(increaseLabel, label), onIncrement)
    }
}

/**
 * Кнопка «−»/«+» с повтором при удержании (02 §4.1: «Удерживайте для непрерывного сдвига»).
 *
 * Тап-обработчик свой (нужен автоповтор), поэтому клик для TalkBack объявлен
 * семантикой: роль кнопки, описание и действие `onClick` (02 §10).
 */
@Composable
fun StepButton(
    icon: ImageVector,
    contentDescription: String,
    onStep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var held by remember { mutableStateOf(false) }
    val currentStep by rememberUpdatedState(onStep)
    val description = contentDescription
    LaunchedEffect(held) {
        if (held) {
            delay(LONG_PRESS_DELAY_MS)
            while (true) {
                currentStep()
                delay(REPEAT_DELAY_MS)
            }
        }
    }
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clip(CircleShape)
                .then(
                    if (LocalKapsulaGlass.current) {
                        Modifier.opticalGlassSurface(MaterialTheme.colorScheme.surfaceContainerHigh, active = true)
                    } else if (LocalKapsulaNeon.current
                        || LocalKapsulaCoral.current
                        || LocalDualToneTheme.current != null) {
                        Modifier.neonGlassOrb(CircleShape, active = true)
                    } else {
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    },
                )
                .semantics {
                    // Параметр функции называется так же, как свойство семантики,
                    // поэтому присваиваем явно через receiver.
                    this.role = Role.Button
                    this.contentDescription = description
                    onClick(label = description) {
                        currentStep()
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            onStep()
                            held = true
                            tryAwaitRelease()
                            held = false
                        },
                    )
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            // Описание уже на самой кнопке — значок не должен читаться дважды.
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

enum class ShiftDirection { LEFT, UP, RIGHT, DOWN }

@Composable
private fun CenterTargetButton(onCenter: () -> Unit) {
    val centerLabel = stringResource(R.string.core_center_button)
    val centerAction = stringResource(R.string.core_center_island)
    Surface(
        modifier =
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .rainContact()
                .clickable(role = Role.Button, onClickLabel = centerAction, onClick = onCenter)
                .semantics { contentDescription = centerLabel },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.CenterFocusStrong,
                // Кликабельна вся кнопка, а не только значок: описание на Surface.
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
fun CrosshairPad(
    onShift: (ShiftDirection) -> Unit,
    onCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = LocalKapsulaDimens.current
    val centerAction = stringResource(R.string.core_center_island)
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StepButton(
            icon = Icons.Filled.KeyboardArrowUp,
            contentDescription = stringResource(R.string.core_shift_up),
            onStep = { onShift(ShiftDirection.UP) },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.core_shift_left),
                onStep = { onShift(ShiftDirection.LEFT) },
            )
            Spacer(Modifier.width(dimens.itemSpacing))
            CenterTargetButton(onCenter = onCenter)
            Spacer(Modifier.width(dimens.itemSpacing))
            StepButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.core_shift_right),
                onStep = { onShift(ShiftDirection.RIGHT) },
            )
        }
        StepButton(
            icon = Icons.Filled.KeyboardArrowDown,
            contentDescription = stringResource(R.string.core_shift_down),
            onStep = { onShift(ShiftDirection.DOWN) },
        )
        Spacer(Modifier.height(4.dp))
        Surface(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = centerAction, onClick = onCenter),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Box(
                modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.core_center_button),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
fun ValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        // Подпись и значение — один смысловой элемент: скринридер читает их вместе.
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val LONG_PRESS_DELAY_MS = 400L
private const val REPEAT_DELAY_MS = 80L
