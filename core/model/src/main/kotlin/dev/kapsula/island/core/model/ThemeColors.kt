package dev.kapsula.island.core.model

interface ThemeColors {
    val appearance: IslandAppearance
    val displayName: String
    val id: String
    val background: Long
    val surface: Long
    val primary: Long
    val secondary: Long
    val warmSurface: Long
    val coolSurface: Long
    val muted: Long
    val middle: Long?
    val highlight: Long?
    val studio: StudioMaterial? get() = null
    val ink: Long
    val rimColors: List<Long> get() = listOfNotNull(primary, middle, secondary, highlight)
    val progressColors: List<Long> get() = listOfNotNull(primary, middle, secondary)
    val actionAccent: Long get() = highlight ?: middle ?: secondary
    val palette: KapsulaPalette get() = KapsulaPalette(id, displayName, listOf(ink, primary, secondary, surface))
}

data class DynamicThemeColors(
    override val background: Long,
    override val surface: Long,
    override val primary: Long,
    override val secondary: Long,
    override val warmSurface: Long,
    override val coolSurface: Long,
    override val muted: Long,
    override val ink: Long,
    override val middle: Long? = null,
) : ThemeColors {
    override val appearance = IslandAppearance.DYNAMIC
    override val displayName = "Dynamic"
    override val id = "dynamic"
    override val highlight: Long? = null
}
