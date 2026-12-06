package dev.kapsula.island.service.accessibility

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.kapsula.island.core.model.ActionSpec
import dev.kapsula.island.core.platform.ActionTitles
import dev.kapsula.island.core.platform.AppDirectory
import dev.kapsula.island.core.render.IslandRenderStyle

/** Native shortcut tiles on the existing animated card surface. No AppWidgetHost or extra permission. */
@Suppress("MagicNumber")
internal object QuickDockPanel {
    fun create(
        context: Context,
        slots: List<ActionSpec>,
        style: IslandRenderStyle,
        onPick: (ActionSpec) -> Unit,
    ): LinearLayout {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            slots.forEach { action ->
                val tile = createTile(context, action, style, ::dp, onPick)
                addView(tile, LinearLayout.LayoutParams(0, dp(84), 1f).apply {
                    setMargins(dp(2), dp(3), dp(2), dp(3))
                })
            }
        }
    }

    private fun createTile(
        context: Context,
        action: ActionSpec,
        style: IslandRenderStyle,
        dp: (Int) -> Int,
        onPick: (ActionSpec) -> Unit,
    ): LinearLayout {
        val packageName = action.params["package"]
        val label = if (packageName != null) AppDirectory.label(context, packageName)
            else ActionTitles.title(context, action.id)
        val icon = packageName?.let {
            runCatching { context.packageManager.getApplicationIcon(it) }.getOrNull()
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            contentDescription = label
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                setColor(style.accentColor and 0x00FFFFFF or 0x18000000)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), style.outlineColor)
            }
            setOnClickListener { onPick(action) }
            if (icon != null) {
                addView(ImageView(context).apply { setImageDrawable(icon) },
                    LinearLayout.LayoutParams(dp(32), dp(32)))
            } else {
                addView(TextView(context).apply {
                    text = shortcutGlyph(action.id)
                    textSize = 24f
                    gravity = Gravity.CENTER
                    setTextColor(style.accentColor)
                })
            }
            addView(TextView(context).apply {
                text = label
                textSize = 10f
                maxLines = 2
                gravity = Gravity.CENTER
                setTextColor(style.textPrimaryColor)
            })
        }
    }

    private fun shortcutGlyph(id: String): String = when (id) {
        "torch" -> "✦"
        "media_toggle" -> "⏯"
        "media_next" -> "⏭"
        "media_previous" -> "⏮"
        "screenshot" -> "▣"
        "lock_screen" -> "▢"
        else -> "◆"
    }
}
