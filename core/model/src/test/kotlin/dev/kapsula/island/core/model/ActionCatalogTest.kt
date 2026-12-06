package dev.kapsula.island.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Каталог действий и разрешение жеста в действие (02 §5, 04 §4.3). */
class ActionCatalogTest {
    @Test
    fun `каталог содержит все категории и уникальные идентификаторы`() {
        val ids = ActionCatalog.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size, "идентификаторы действий не должны повторяться")
        assertEquals(ActionCategory.entries.toSet(), ActionCatalog.ALL.map { it.category }.toSet())
        assertTrue(ActionCategory.APPS.let { ActionCatalog.byCategory(it).isNotEmpty() })
    }

    @Test
    fun `действие по умолчанию раскрывает остров на касании`() {
        assertEquals("island_expand", defaultActionFor(GestureType.TAP)?.id)
        assertEquals("island_collapse", defaultActionFor(GestureType.SWIPE_DOWN)?.id)
        assertNull(defaultActionFor(GestureType.LONG_PRESS))
    }

    @Test
    fun `привязка «Ничего» не перекрывает действие по умолчанию`() {
        val bindings = listOf(GestureBinding(GestureType.TAP, ActionSpec(ActionCatalog.NOTHING.id)))
        assertNull(bindings.actionFor(GestureType.TAP))
    }

    @Test
    fun `removed actions are cleaned without changing other settings`() {
        val kept = GestureBinding(GestureType.SWIPE_LEFT, ActionSpec("media_next"))
        val keptRule = Rule("keep", action = ActionSpec("media_next"))
        val settings =
            KapsulaSettings(
                gestures =
                    listOf(
                        GestureBinding(GestureType.TAP, ActionSpec("brightness")),
                        GestureBinding(GestureType.SWIPE_DOWN, ActionSpec("rotate")),
                        kept,
                    ),
                rules = listOf(Rule("old", action = ActionSpec("rotate")), keptRule),
            )
        val cleaned = settings.withoutRetiredActions()
        assertEquals(listOf(kept), cleaned.gestures)
        assertEquals(listOf(keptRule), cleaned.rules)
        assertNull(ActionCatalog.find("brightness"))
        assertNull(ActionCatalog.find("rotate"))
        assertEquals("island_expand", defaultActionFor(GestureType.TAP)?.id)
        assertEquals(cleaned, cleaned.withoutRetiredActions())
    }

    @Test
    fun `triple tap defaults to dock and can be reassigned or disabled`() {
        val gesture = GestureType.TRIPLE_TAP
        assertEquals("quick_dock", emptyList<GestureBinding>().configuredGestureAction(gesture)?.id)
        val app = ActionSpec("open_app", mapOf("package" to "example.app"))
        assertEquals(app, listOf(GestureBinding(gesture, app)).configuredGestureAction(gesture))
        assertEquals("none", listOf(GestureBinding(gesture, ActionSpec("none"))).configuredGestureAction(gesture)?.id)
        assertTrue(gesture in ActionCatalog.customGestures)
        assertTrue(GestureType.LONG_PRESS !in ActionCatalog.customGestures)
    }

    @Test
    fun `quick dock holds five ordered slots and rejects nested actions`() {
        val dock = BehaviorConfig().withSlot(2, ActionSpec("torch")).withSlot(4, ActionSpec("quick_dock"))
        assertEquals(5, dock.slots().size)
        assertEquals(ActionSpec("torch"), dock.slots()[2])
        assertNull(dock.slots()[4])
        assertEquals(dock, dock.withSlot(5, ActionSpec("torch")))
    }

    @Test
    fun `назначенное действие возвращается как есть`() {
        val bindings = listOf(GestureBinding(GestureType.SWIPE_LEFT, ActionSpec("media_next", mapOf("x" to "1"))))
        assertEquals("media_next", bindings.actionFor(GestureType.SWIPE_LEFT)?.id)
        assertEquals("1", bindings.actionFor(GestureType.SWIPE_LEFT)?.params?.get("x"))
    }
}
