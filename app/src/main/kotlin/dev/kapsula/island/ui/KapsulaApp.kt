package dev.kapsula.island.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import dev.kapsula.island.R
import dev.kapsula.island.core.common.log.KapsulaLogger
import dev.kapsula.island.core.model.KapsulaSettings
import dev.kapsula.island.core.model.SettingsUpdater
import dev.kapsula.island.core.ui.KapsulaTab
import dev.kapsula.island.core.ui.Routes
import dev.kapsula.island.core.ui.components.NeonBackdrop
import dev.kapsula.island.core.ui.components.CoralBackdrop
import dev.kapsula.island.core.ui.components.DualToneBackdrop
import dev.kapsula.island.core.ui.components.OpticalGlassBackdrop
import dev.kapsula.island.core.ui.components.LiquidNavigationScope
import dev.kapsula.island.core.ui.components.liquidNavigationAvailable
import dev.kapsula.island.core.ui.components.liquidNavigationSource
import dev.kapsula.island.core.ui.theme.LocalKapsulaNeon
import dev.kapsula.island.core.ui.theme.LocalDualToneTheme
import dev.kapsula.island.core.ui.theme.LocalKapsulaCoral
import dev.kapsula.island.core.ui.theme.LocalKapsulaGlass
import dev.kapsula.island.feature.about.AboutScreen
import dev.kapsula.island.feature.about.LicensesScreen
import dev.kapsula.island.feature.about.WhatsNewScreen
import dev.kapsula.island.feature.about.UpdatesScreen
import dev.kapsula.island.feature.backup.BackupScreen
import dev.kapsula.island.feature.behavior.ActionPickerScreen
import dev.kapsula.island.feature.behavior.BehaviorScreen
import dev.kapsula.island.feature.home.HomeScreen
import dev.kapsula.island.feature.island.AnimationScreen
import dev.kapsula.island.feature.island.CompanionScreen
import dev.kapsula.island.feature.island.FontScreen
import dev.kapsula.island.feature.island.HaloAppsScreen
import dev.kapsula.island.feature.island.HaloScreen
import dev.kapsula.island.feature.island.HideIslandScreen
import dev.kapsula.island.feature.island.IslandScreen
import dev.kapsula.island.feature.island.PositionScreen
import dev.kapsula.island.feature.island.ShapeScreen
import dev.kapsula.island.feature.onboarding.OnboardingScreen
import dev.kapsula.island.feature.settings.PermissionsScreen
import dev.kapsula.island.feature.settings.ReliabilityScreen
import dev.kapsula.island.feature.settings.SettingsScreen
import dev.kapsula.island.feature.support.SupportScreen

/**
 * Оболочка приложения (02 §1): четыре вкладки, плавающая пилюля навигации,
 * одноуровневые подэкраны с возвратом.
 *
 * Навигация ручная: экраны простые, уровень вложенности один — системная кнопка
 * «Назад» возвращает из подэкрана на вкладку, затем выходит из приложения (02 §1).
 * Вкладки сохраняют собственную позицию прокрутки (02 §1).
 */
@Composable
fun KapsulaApp(
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    logger: KapsulaLogger,
    modifier: Modifier = Modifier,
) {
    val surface = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
    if (!settings.onboardingCompleted) {
        Box(modifier = surface, contentAlignment = Alignment.TopCenter) {
            ThemedBackdrop(Modifier.matchParentSize())
            OnboardingScreen(
                onFinish = { updater.update { it.copy(onboardingCompleted = true) } },
                modifier = Modifier.widthIn(max = AppContentMaxWidth),
            )
        }
        return
    }

    var tabIndex by rememberSaveable { mutableStateOf(KapsulaTab.HOME.ordinal) }
    var subRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var subArg by rememberSaveable { mutableStateOf<String?>(null) }
    val open: (String, String?) -> Unit = { route, arg ->
        subRoute = route
        subArg = arg
    }
    val close: () -> Unit = {
        val previous = parentRoute(subRoute, subArg)
        subRoute = previous?.first
        subArg = previous?.second
    }
    BackHandler(enabled = subRoute != null) { close() }

    val tabScrollStates = rememberSaveable(saver = TabScrollSaver) {
        List(KapsulaTab.entries.size) { ScrollState(0) }
    }
    val route = subRoute
    val arg = subArg
    val selectTab: (Int) -> Unit = {
        tabIndex = it
        subRoute = null
        subArg = null
    }

    BoxWithConstraints(
        modifier = surface.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        ThemedBackdrop(Modifier.matchParentSize())
        val showRail = maxWidth >= AppRailMinWidth
        val showBottomBar = !showRail && route == null
        val floatingGlass = showBottomBar && liquidNavigationAvailable()
        Row(Modifier.fillMaxSize()) {
            if (showRail) {
                AppNavigationRail(tabIndex, selectTab)
            }
            // Non-optical navigation keeps its reserved layout. The live lens is a
            // sibling overlay above this page, with extra scroll space and safe insets.
            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                AnimatedAppPage(
                    page = AppPage(tabIndex, route, arg),
                    modifier = Modifier.weight(1f).fillMaxWidth().then(
                        if (floatingGlass) Modifier.liquidNavigationSource() else Modifier,
                    ),
                ) {
                    val scroll = if (it.route == null) {
                        tabScrollStates[it.tab]
                    } else {
                        rememberSaveable(it, saver = ScrollState.Saver) { ScrollState(0) }
                    }
                    AppContent(
                        route = it.route,
                        subArg = it.arg,
                        tab = KapsulaTab.entries[it.tab],
                        settings = settings,
                        updater = updater,
                        logger = logger,
                        scrollState = scroll,
                        onOpen = open,
                        onBack = close,
                        floatingBarSpace = if (floatingGlass) 84.dp else 0.dp,
                    )
                }
                if (showBottomBar && !floatingGlass) {
                    AppBottomBar(
                        selectedIndex = tabIndex,
                        onSelect = selectTab,
                        modifier = Modifier.fillMaxWidth().widthIn(max = AppContentMaxWidth),
                    )
                }
            }
        }
        if (floatingGlass) {
            LiquidNavigationScope {
                AppBottomBar(
                    selectedIndex = tabIndex,
                    onSelect = selectTab,
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().widthIn(max = AppContentMaxWidth),
                )
            }
        }
    }
}

@Composable
private fun AnimatedAppPage(
    page: AppPage,
    modifier: Modifier = Modifier,
    content: @Composable (AppPage) -> Unit,
) {
    val quantum = LocalKapsulaNeon.current || LocalKapsulaCoral.current || LocalDualToneTheme.current != null
    AnimatedContent(
        targetState = page,
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
        transitionSpec = { pageTransition(quantum, pageDirection(initialState, targetState)) },
        label = "kapsulaPage",
    ) { visiblePage -> content(visiblePage) }
}

@Composable
private fun AppContent(
    route: String?,
    subArg: String?,
    tab: KapsulaTab,
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    logger: KapsulaLogger,
    scrollState: ScrollState,
    onOpen: (String, String?) -> Unit,
    onBack: () -> Unit,
    floatingBarSpace: Dp = 0.dp,
) {
    val noScrollRoute =
        route == Routes.CAMERA_HALO_APPS || route == Routes.CAMERA_HALO || route == Routes.HIDE_ISLAND
    val scrolling = if (noScrollRoute) {
        Modifier
    } else {
        Modifier.verticalScroll(scrollState).padding(bottom = 24.dp + floatingBarSpace)
    }
    Column(
        modifier =
            Modifier
                .widthIn(max = AppContentMaxWidth)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                .then(scrolling),
    ) {
        if (route == null) {
            TabContent(tab = tab, settings = settings, updater = updater, onOpen = onOpen)
        } else {
            SubScreen(
                route = route,
                arg = subArg,
                settings = settings,
                updater = updater,
                logger = logger,
                onOpen = onOpen,
                onBack = onBack,
            )
        }
    }
}

@Composable
private fun TabContent(
    tab: KapsulaTab,
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onOpen: (String, String?) -> Unit,
) {
    when (tab) {
        KapsulaTab.HOME ->
            HomeScreen(
                settings = settings,
                updater = updater,
            )

        KapsulaTab.ISLAND ->
            IslandScreen(
                settings = settings,
                updater = updater,
                onOpenPosition = { onOpen(Routes.POSITION, null) },
                onOpenShape = { onOpen(Routes.SHAPE, null) },
                onOpenFont = { onOpen(Routes.FONT, null) },
                onOpenAnimation = { onOpen(Routes.ANIMATION, null) },
                onOpenCompanion = { onOpen(Routes.COMPANION, null) },
                onOpenHalo = { onOpen(Routes.CAMERA_HALO, null) },
                onOpenAppIcon = { onOpen(Routes.APP_ICON, null) },
                onOpenHideIsland = { onOpen(Routes.HIDE_ISLAND, null) },
            )

        KapsulaTab.BEHAVIOR ->
            BehaviorScreen(
                settings = settings,
                updater = updater,
            )

        KapsulaTab.SETTINGS ->
            SettingsScreen(
                onOpenReliability = { onOpen(Routes.RELIABILITY, null) },
                onOpenUpdates = { onOpen(Routes.UPDATES, null) },
                onOpenPermissions = { onOpen(Routes.PERMISSIONS, null) },
                onOpenWhatsNew = { onOpen(Routes.WHATS_NEW, null) },
                onOpenAbout = { onOpen(Routes.ABOUT, null) },
                onOpenLicenses = { onOpen(Routes.LICENSES, null) },
                onOpenBackup = { onOpen(Routes.BACKUP, null) },
                onOpenSupport = { onOpen(Routes.SUPPORT, null) },
            )
    }
}

@Composable
private fun SubScreen(
    route: String,
    arg: String?,
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    logger: KapsulaLogger,
    onOpen: (String, String?) -> Unit,
    onBack: () -> Unit,
) {
    if (route in IslandRoutes) {
        IslandSubScreen(route, arg, settings, updater, onOpen, onBack)
    } else {
        AppSubScreen(route, arg, settings, updater, logger, onBack)
    }
}

@Composable
private fun IslandSubScreen(
    route: String,
    arg: String?,
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    onOpen: (String, String?) -> Unit,
    onBack: () -> Unit,
) {
    when (route) {
        Routes.POSITION -> PositionScreen(settings, updater, onBack)
        Routes.SHAPE -> ShapeScreen(settings, updater, onBack)
        Routes.FONT -> FontScreen(settings, updater, onBack)
        Routes.ANIMATION -> AnimationScreen(settings, updater, onBack)
        Routes.APP_ICON -> AppIconScreen(onBack)
        Routes.COMPANION -> CompanionScreen(settings, updater, onBack)
        Routes.CAMERA_HALO ->
            HaloScreen(
                settings, updater, onBack,
                onOpenApps = { onOpen(Routes.CAMERA_HALO_APPS, null) },
                startOnBehavior = arg == HALO_BEHAVIOR_ARG,
            )
        Routes.CAMERA_HALO_APPS -> HaloAppsScreen(settings, updater, onBack)
        else -> HideIslandScreen(settings, updater, onBack)
    }
}

@Composable
@Suppress("LongParameterList")
private fun AppSubScreen(
    route: String,
    arg: String?,
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    logger: KapsulaLogger,
    onBack: () -> Unit,
) {
    when (route) {
        Routes.ACTION_PICKER -> ActionPickerScreen(
            settings, updater, gestureName = arg.orEmpty(), onBack = onBack,
        )
        else -> SettingsSubScreen(route, settings, updater, logger, onBack)
    }
}

@Composable
private fun SettingsSubScreen(
    route: String,
    settings: KapsulaSettings,
    updater: SettingsUpdater,
    logger: KapsulaLogger,
    onBack: () -> Unit,
) {
    when (route) {
        Routes.RELIABILITY ->
            ReliabilityScreen(
                logger = logger,
                islandEnabled = settings.island.enabled,
                onBack = onBack,
            )
        Routes.PERMISSIONS -> PermissionsScreen(onBack = onBack)
        Routes.UPDATES -> UpdatesScreen(onBack)
        Routes.WHATS_NEW -> WhatsNewScreen(onBack)
        Routes.ABOUT -> AboutScreen(settings, onBack)
        Routes.LICENSES -> LicensesScreen(onBack)
        Routes.BACKUP -> BackupScreen(settings, updater, onBack)
        Routes.SUPPORT -> SupportScreen(onBack)
        else -> UnknownRoute(route)
    }
}

@Composable
private fun UnknownRoute(
    route: String,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
        Text(text = stringResource(R.string.unknown_screen, route), style = MaterialTheme.typography.bodyLarge)
    }
}

private val AppRailMinWidth = 840.dp
private val AppContentMaxWidth = 720.dp

private val TabScrollSaver =
    listSaver<List<ScrollState>, Int>(
        save = { states -> states.map(ScrollState::value) },
        restore = { values -> values.map(::ScrollState) },
    )

private val IslandRoutes: Set<String> =
    setOf(
        Routes.POSITION,
        Routes.SHAPE,
        Routes.FONT,
        Routes.ANIMATION,
        Routes.COMPANION,
        Routes.HIDE_ISLAND,
        Routes.CAMERA_HALO,
        Routes.CAMERA_HALO_APPS,
        Routes.APP_ICON,
    )
