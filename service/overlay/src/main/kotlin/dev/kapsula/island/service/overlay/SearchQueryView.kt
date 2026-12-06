package dev.kapsula.island.service.overlay

import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import dev.kapsula.island.core.render.IslandRenderStyle
import android.util.TypedValue

/**
 * Поле ввода карточки поиска (05 §4.1, P-6).
 *
 * Живёт в отдельном окне `TYPE_ACCESSIBILITY_OVERLAY`: только настоящий `EditText`
 * получает клавиатуру и курсор, поэтому запрос набирается здесь, а карточка рисует
 * значок лупы и найденные варианты. Окно не запирает касания вне себя — по пустому
 * месту карточки и вне острова по-прежнему работают блокировщики.
 *
 * Прозрачный фон: визуально поле — часть карточки, нарисованной на канве.
 */
internal class SearchQueryView(context: Context) : EditText(context) {

    /** Запрос изменился: служба пересчитывает совпадения. */
    var onQueryChanged: ((String) -> Unit)? = null

    /** Нажали «Поиск» на клавиатуре: запустить ближайшее совпадение. */
    var onSubmit: (() -> Unit)? = null

    init {
        background = null
        setPadding(0, 0, 0, 0)
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT
        imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        setBackgroundColor(Color.TRANSPARENT)
        // Описание нужно и доступности, и инструментам проверки на устройстве.
        contentDescription = context.getString(R.string.overlay_search_description)
        addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(
                    text: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int,
                ) = Unit

                override fun onTextChanged(
                    text: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int,
                ) = Unit

                override fun afterTextChanged(editable: Editable?) {
                    onQueryChanged?.invoke(editable?.toString().orEmpty())
                }
            },
        )
        setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                onSubmit?.invoke()
                true
            } else {
                false
            }
        }
        // Физическая клавиатура и `adb shell input keyevent ENTER` приходят как клавиша,
        // а не как действие IME: обрабатываем их так же, как кнопку «Поиск».
        setOnKeyListener { _, keyCode, event ->
            val enter = keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
            if (!enter) {
                false
            } else {
                if (event.action == KeyEvent.ACTION_UP) onSubmit?.invoke()
                true
            }
        }
    }

    /** Цвет текста и размер — из оформления острова, чтобы поле не выбивалось из карточки. */
    fun applyStyle(
        style: IslandRenderStyle,
        density: Float,
    ) {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, style.titleSp)
        setTextColor(style.textPrimaryColor)
        setHintTextColor(style.textSecondaryColor)
        hint = context.getString(R.string.overlay_search_hint)
        typeface = android.graphics.Typeface.create(style.typefaceFamily, android.graphics.Typeface.NORMAL)
        // Отступ справа не даёт тексту уехать под край карточки при длинном запросе.
        setPadding(0, 0, (ICON_GAP_DP * density).toInt(), 0)
    }

    private companion object {
        const val ICON_GAP_DP = 8f
    }
}
