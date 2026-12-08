package com.omnihome.launcher.ui.studio

import com.omnihome.launcher.data.model.*

private const val WHITE = 0xFFFFFFFF
private const val SOFT = 0xFFCBD5E1
private const val INK = 0xFF111827

fun blankWidgy(number: Int): WidgyWidgetConfig = WidgyWidgetConfig(
    id = LayoutSeeder.newId("widgy"),
    name = "My widget $number",
    layers = listOf(
        WidgyLayer(LayoutSeeder.newId("l"), "Time", WidgyLayerType.TEXT, xFraction = 0.5f, yFraction = 0.42f, text = "{time}", fontSizeSp = 36f),
        WidgyLayer(
            LayoutSeeder.newId("l"), "Date", WidgyLayerType.TEXT, xFraction = 0.5f, yFraction = 0.72f,
            text = "{day}, {date}", fontSizeSp = 13f, bold = false, colorHex = SOFT
        )
    )
)

/** A new layer of [type] with sizes that look right straight away. */
fun newWidgyLayer(type: WidgyLayerType, shape: WidgyShape = WidgyShape.RECTANGLE): WidgyLayer {
    val base = WidgyLayer(id = LayoutSeeder.newId("l"), name = type.title, type = type)
    return when (type) {
        WidgyLayerType.TEXT -> base.copy(text = "Text")
        WidgyLayerType.SHAPE -> when (shape) {
            WidgyShape.LINE -> base.copy(name = "Line", shape = shape, widthFraction = 0.6f, heightFraction = 0.02f, accentHex = WHITE)
            WidgyShape.RECTANGLE -> base.copy(name = "Rectangle", shape = shape, widthFraction = 0.4f, heightFraction = 0.4f)
            else -> base.copy(name = shape.title, shape = shape, widthFraction = 0.28f, heightFraction = 0.5f)
        }
        WidgyLayerType.RING_PROGRESS -> base.copy(widthFraction = 0.3f, heightFraction = 0.5f)
        WidgyLayerType.ARC_PROGRESS -> base.copy(widthFraction = 0.34f, heightFraction = 0.6f)
        WidgyLayerType.BAR_PROGRESS -> base.copy(widthFraction = 0.7f, heightFraction = 0.07f)
        WidgyLayerType.ANALOG_CLOCK -> base.copy(widthFraction = 0.3f, heightFraction = 0.6f, clockTicks = true)
        WidgyLayerType.BAR_CHART -> base.copy(widthFraction = 0.5f, heightFraction = 0.4f)
        WidgyLayerType.PHOTO -> base.copy(widthFraction = 0.3f, heightFraction = 0.6f)
        WidgyLayerType.ICON -> base.copy(widthFraction = 0.16f, heightFraction = 0.32f, accentHex = WHITE)
        WidgyLayerType.TAP_AREA -> base.copy(widthFraction = 0.4f, heightFraction = 0.5f)
    }
}

private fun text(
    id: String, name: String, x: Float, y: Float, value: String, size: Float,
    color: Long = WHITE, bold: Boolean = true, align: WidgyTextAlign = WidgyTextAlign.CENTER,
    font: WidgetFont = WidgetFont.DEFAULT
) = WidgyLayer(
    id = id, name = name, type = WidgyLayerType.TEXT, xFraction = x, yFraction = y, text = value,
    fontSizeSp = size, colorHex = color, bold = bold, textAlign = align, font = font
)

/** Designs that ship with the studio. Every value they show is live data from this phone. */
fun starterDesigns(): List<WidgyWidgetConfig> = listOf(
    WidgyWidgetConfig(
        id = "starter_rings", name = "Three rings", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.SOLID, bgColorHex = 0xFF0B0B0F,
        layers = listOf(
            WidgyLayer("a", "Battery", WidgyLayerType.RING_PROGRESS, xFraction = 0.2f, yFraction = 0.45f, widthFraction = 0.24f, heightFraction = 0.5f, progressDataTag = "{battery}", accentHex = 0xFF34C759),
            WidgyLayer("b", "Steps", WidgyLayerType.RING_PROGRESS, xFraction = 0.5f, yFraction = 0.45f, widthFraction = 0.24f, heightFraction = 0.5f, progressDataTag = "{steps}", accentHex = 0xFFFF9500),
            WidgyLayer("c", "Storage", WidgyLayerType.RING_PROGRESS, xFraction = 0.8f, yFraction = 0.45f, widthFraction = 0.24f, heightFraction = 0.5f, progressDataTag = "{storage}", accentHex = 0xFF0A84FF),
            text("d", "Battery text", 0.2f, 0.86f, "Battery", 12f, bold = false),
            text("e", "Steps text", 0.5f, 0.86f, "{steps} steps", 12f, bold = false),
            text("f", "Storage text", 0.8f, 0.86f, "Storage", 12f, bold = false)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_big_time", name = "Big time", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GRADIENT, bgColorHex = 0xFFEC4899, bgGradientEndHex = 0xFF8B5CF6,
        layers = listOf(
            text("a", "Time", 0.5f, 0.4f, "{time}", 46f, font = WidgetFont.ROUNDED),
            text("b", "Day", 0.5f, 0.72f, "{day}  •  {temp}", 14f, bold = false),
            WidgyLayer("c", "Day bar", WidgyLayerType.BAR_PROGRESS, xFraction = 0.5f, yFraction = 0.9f, widthFraction = 0.8f, heightFraction = 0.05f, progressDataTag = "{day}", accentHex = WHITE)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_music", name = "Now playing", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GLASS,
        layers = listOf(
            WidgyLayer("a", "Album art", WidgyLayerType.PHOTO, xFraction = 0.2f, yFraction = 0.5f, widthFraction = 0.3f, heightFraction = 0.68f, photoSource = WidgyPhotoSource.ALBUM_ART, cornerRadiusDp = 16f, accentHex = 0xFF6366F1),
            text("b", "Song", 0.4f, 0.24f, "{song}", 16f, align = WidgyTextAlign.LEFT),
            text("c", "Artist", 0.4f, 0.43f, "{artist}", 12f, color = SOFT, bold = false, align = WidgyTextAlign.LEFT),
            WidgyLayer("d", "Song bar", WidgyLayerType.BAR_PROGRESS, xFraction = 0.67f, yFraction = 0.6f, widthFraction = 0.54f, heightFraction = 0.035f, progressDataTag = "{song}", accentHex = WHITE),
            WidgyLayer("e", "Previous", WidgyLayerType.ICON, xFraction = 0.5f, yFraction = 0.8f, widthFraction = 0.1f, heightFraction = 0.22f, iconName = "previous", accentHex = WHITE, tapExtra = WidgyTapExtra.MEDIA_PREVIOUS),
            WidgyLayer("f", "Play or pause", WidgyLayerType.ICON, xFraction = 0.67f, yFraction = 0.8f, widthFraction = 0.12f, heightFraction = 0.26f, iconName = WIDGY_ICON_PLAY_STATE, accentHex = WHITE, tapExtra = WidgyTapExtra.MEDIA_PLAY_PAUSE),
            WidgyLayer("g", "Next", WidgyLayerType.ICON, xFraction = 0.84f, yFraction = 0.8f, widthFraction = 0.1f, heightFraction = 0.22f, iconName = "next", accentHex = WHITE, tapExtra = WidgyTapExtra.MEDIA_NEXT)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_planner", name = "Day planner", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.SOLID, bgColorHex = 0xFFF5F5F0,
        layers = listOf(
            text("a", "Month", 0.17f, 0.24f, "{month_short}", 13f, color = 0xFFFF3B30).copy(textCase = WidgyTextCase.UPPER, letterSpacingSp = 2f),
            text("b", "Day number", 0.17f, 0.55f, "{day_num}", 44f, color = INK, font = WidgetFont.ROUNDED),
            text("c", "Weekday", 0.17f, 0.86f, "{day}", 11f, color = 0xFF6B7280, bold = false),
            WidgyLayer("d", "Divider", WidgyLayerType.SHAPE, xFraction = 0.34f, yFraction = 0.5f, widthFraction = 0.006f, heightFraction = 0.7f, shape = WidgyShape.RECTANGLE, cornerRadiusDp = 2f, accentHex = 0x22000000),
            WidgyLayer("e", "Calendar icon", WidgyLayerType.ICON, xFraction = 0.42f, yFraction = 0.26f, widthFraction = 0.08f, heightFraction = 0.17f, iconName = "event", accentHex = 0xFFFF3B30),
            text("f", "Next up", 0.48f, 0.26f, "Next up", 12f, color = 0xFF6B7280, bold = false, align = WidgyTextAlign.LEFT),
            text("g", "Event", 0.39f, 0.52f, "{next_event}", 15f, color = INK, align = WidgyTextAlign.LEFT),
            text("h", "Year left", 0.39f, 0.8f, "{days_left} days left in {year}", 11f, color = 0xFF6B7280, bold = false, align = WidgyTextAlign.LEFT)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_weather", name = "Weather strip", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GRADIENT, bgColorHex = 0xFF0A84FF, bgGradientEndHex = 0xFF5E5CE6, bgGradientAngle = 90f,
        layers = listOf(
            WidgyLayer("a", "Weather icon", WidgyLayerType.ICON, xFraction = 0.13f, yFraction = 0.28f, widthFraction = 0.14f, heightFraction = 0.3f, iconName = WIDGY_ICON_WEATHER, accentHex = 0xFFFFD60A),
            text("b", "Temperature", 0.24f, 0.28f, "{temp}", 34f, align = WidgyTextAlign.LEFT),
            text("c", "Condition", 0.94f, 0.2f, "{condition}", 13f, align = WidgyTextAlign.RIGHT),
            text("d", "Place", 0.94f, 0.38f, "{place}", 11f, color = 0xCCFFFFFF, bold = false, align = WidgyTextAlign.RIGHT),
            WidgyLayer("e", "Next hours", WidgyLayerType.BAR_CHART, xFraction = 0.5f, yFraction = 0.72f, widthFraction = 0.88f, heightFraction = 0.36f, chartStyle = WidgyChartStyle.AREA, accentHex = WHITE),
            text("f", "High and low", 0.06f, 0.52f, "High {high}   Low {low}", 11f, color = 0xCCFFFFFF, bold = false, align = WidgyTextAlign.LEFT)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_battery_arc", name = "Battery arc", spanCols = 2, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.SOLID, bgColorHex = 0xFF0B0B0F,
        layers = listOf(
            WidgyLayer("a", "Arc", WidgyLayerType.ARC_PROGRESS, xFraction = 0.5f, yFraction = 0.5f, widthFraction = 0.8f, heightFraction = 0.8f, progressDataTag = "{battery}", accentHex = 0xFF34C759, gradientEndHex = 0xFF22D3EE, thickness = 0.1f, showValue = false),
            text("b", "Percent", 0.5f, 0.46f, "{battery_num}", 34f, font = WidgetFont.ROUNDED),
            text("c", "State", 0.5f, 0.68f, "{charging}", 10f, color = SOFT, bold = false),
            WidgyLayer("d", "Charging bolt", WidgyLayerType.ICON, xFraction = 0.5f, yFraction = 0.86f, widthFraction = 0.14f, heightFraction = 0.14f, iconName = "bolt", accentHex = 0xFFFFD60A, visibleWhen = WidgyCondition.CHARGING)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_analog", name = "Clear clock", spanCols = 2, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.TRANSPARENT_CROP,
        layers = listOf(
            WidgyLayer("a", "Clock", WidgyLayerType.ANALOG_CLOCK, xFraction = 0.5f, yFraction = 0.44f, widthFraction = 0.78f, heightFraction = 0.78f, clockTicks = true, clockSeconds = true, accentHex = 0xFFFF3B30, trackHex = 0x33000000, strokeWidthDp = 1.5f, strokeHex = 0x66FFFFFF),
            text("b", "Date", 0.5f, 0.93f, "{day_short} {day_num} {month_short}", 11f, bold = false).copy(shadowRadiusDp = 4f)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_system", name = "Phone stats", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GLASS,
        layers = listOf(
            text("a", "Phone", 0.06f, 0.16f, "{device}", 14f, align = WidgyTextAlign.LEFT),
            text("b", "Android", 0.94f, 0.16f, "Android {android}", 11f, color = SOFT, bold = false, align = WidgyTextAlign.RIGHT),
            text("c", "Battery label", 0.06f, 0.38f, "Battery  {battery}", 11f, color = SOFT, bold = false, align = WidgyTextAlign.LEFT),
            WidgyLayer("d", "Battery bar", WidgyLayerType.BAR_PROGRESS, xFraction = 0.65f, yFraction = 0.38f, widthFraction = 0.58f, heightFraction = 0.05f, progressDataTag = "{battery}", accentHex = 0xFF34C759),
            text("e", "Memory label", 0.06f, 0.6f, "Memory  {ram}", 11f, color = SOFT, bold = false, align = WidgyTextAlign.LEFT),
            WidgyLayer("f", "Memory bar", WidgyLayerType.BAR_PROGRESS, xFraction = 0.65f, yFraction = 0.6f, widthFraction = 0.58f, heightFraction = 0.05f, progressDataTag = "{ram}", accentHex = 0xFFFF9500),
            text("g", "Storage label", 0.06f, 0.82f, "Storage  {storage}", 11f, color = SOFT, bold = false, align = WidgyTextAlign.LEFT),
            WidgyLayer("h", "Storage bar", WidgyLayerType.BAR_PROGRESS, xFraction = 0.65f, yFraction = 0.82f, widthFraction = 0.58f, heightFraction = 0.05f, progressDataTag = "{storage}", accentHex = 0xFF0A84FF)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_steps", name = "Step goal", spanCols = 2, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GRADIENT, bgColorHex = 0xFFFF9500, bgGradientEndHex = 0xFFFF2D55,
        layers = listOf(
            WidgyLayer("a", "Ring", WidgyLayerType.RING_PROGRESS, xFraction = 0.5f, yFraction = 0.42f, widthFraction = 0.66f, heightFraction = 0.66f, progressDataTag = "{steps}", accentHex = WHITE, trackHex = 0x40FFFFFF, showValue = false, thickness = 0.1f),
            text("b", "Steps", 0.5f, 0.42f, "{steps}", 20f, font = WidgetFont.ROUNDED),
            text("c", "Goal", 0.5f, 0.9f, "of {step_goal} steps", 10f, bold = false)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_paper", name = "Paper and night", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.SOLID, bgColorHex = 0xFFF5F5F0, cornerRadiusDp = 28f,
        layers = listOf(
            text("a", "Greeting", 0.07f, 0.22f, "{greeting}", 13f, color = 0xFF6B7280, bold = false, align = WidgyTextAlign.LEFT),
            text("b", "Time", 0.07f, 0.54f, "{hour}:{min}", 44f, color = INK, align = WidgyTextAlign.LEFT, font = WidgetFont.SERIF),
            text("c", "Date", 0.07f, 0.86f, "{day}, {day_num} {month}", 12f, color = 0xFF6B7280, bold = false, align = WidgyTextAlign.LEFT),
            WidgyLayer("d", "Sun", WidgyLayerType.SHAPE, xFraction = 0.82f, yFraction = 0.5f, widthFraction = 0.2f, heightFraction = 0.42f, shape = WidgyShape.ELLIPSE, accentHex = 0xFFFFD60A, gradientEndHex = 0xFFFF9500, gradientAngle = 90f)
        ),
        darkVariant = WidgyWidgetConfig(
            id = "starter_paper_dark", name = "Paper and night",
            backgroundStyle = WidgyBackgroundStyle.SOLID, bgColorHex = 0xFF111827, cornerRadiusDp = 28f,
            layers = listOf(
                text("a", "Greeting", 0.07f, 0.22f, "{greeting}", 13f, color = 0xFF94A3B8, bold = false, align = WidgyTextAlign.LEFT),
                text("b", "Time", 0.07f, 0.54f, "{hour}:{min}", 44f, color = WHITE, align = WidgyTextAlign.LEFT, font = WidgetFont.SERIF),
                text("c", "Date", 0.07f, 0.86f, "{day}, {day_num} {month}", 12f, color = 0xFF94A3B8, bold = false, align = WidgyTextAlign.LEFT),
                WidgyLayer("d", "Moon", WidgyLayerType.SHAPE, xFraction = 0.82f, yFraction = 0.5f, widthFraction = 0.2f, heightFraction = 0.42f, shape = WidgyShape.ELLIPSE, accentHex = 0xFFE2E8F0, gradientEndHex = 0xFF94A3B8, gradientAngle = 90f),
                WidgyLayer("e", "Star", WidgyLayerType.SHAPE, xFraction = 0.66f, yFraction = 0.26f, widthFraction = 0.05f, heightFraction = 0.1f, shape = WidgyShape.STAR, shapeSides = 4, starInset = 0.35f, accentHex = 0xFFFFD60A)
            )
        )
    )
)
