package dev.kapsula.island.service.accessibility

import dev.kapsula.island.core.model.IslandSettings
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VisibilityPolicyTest {

    @Test
    fun `по умолчанию остров показывается везде`() {
        val settings = IslandSettings()

        val hide = VisibilityPolicy.shouldHide(
            settings = settings,
            isLauncherForeground = true,
            isKeyguardLocked = true,
        )

        assertFalse(hide)
    }

    @Test
    fun `скрытие на рабочем столе работает только при включённой настройке`() {
        val settings = IslandSettings(hideOnLauncher = true)

        assertTrue(
            VisibilityPolicy.shouldHide(settings, isLauncherForeground = true, isKeyguardLocked = false),
        )
        assertFalse(
            VisibilityPolicy.shouldHide(settings, isLauncherForeground = false, isKeyguardLocked = false),
        )
    }

    @Test
    fun `скрытие на локскрине работает только при включённой настройке`() {
        val settings = IslandSettings(hideOnLockScreen = true)

        assertTrue(
            VisibilityPolicy.shouldHide(settings, isLauncherForeground = false, isKeyguardLocked = true),
        )
        assertFalse(
            VisibilityPolicy.shouldHide(settings, isLauncherForeground = false, isKeyguardLocked = false),
        )
    }

    @Test
    fun `выключенный остров скрыт независимо от остальных настроек`() {
        val settings = IslandSettings(enabled = false)

        assertTrue(
            VisibilityPolicy.shouldHide(settings, isLauncherForeground = false, isKeyguardLocked = false),
        )
    }

    @Test
    fun `скрытие в выбранных приложениях срабатывает по пакету переднего плана`() {
        val settings = IslandSettings(hiddenPackages = listOf("com.example.game"))

        assertTrue(
            VisibilityPolicy.shouldHide(
                settings,
                isLauncherForeground = false,
                isKeyguardLocked = false,
                foregroundPackage = "com.example.game",
            ),
        )
        assertFalse(
            VisibilityPolicy.shouldHide(
                settings,
                isLauncherForeground = false,
                isKeyguardLocked = false,
                foregroundPackage = "com.example.chat",
            ),
        )
    }
}
