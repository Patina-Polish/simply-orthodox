package app.patinaandpolish.simplyorthodox.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.background
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.DaySection
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.Vestment
import app.patinaandpolish.simplyorthodox.data.WidgetConfig
import app.patinaandpolish.simplyorthodox.data.WidgetTheme
import app.patinaandpolish.simplyorthodox.data.sections
import app.patinaandpolish.simplyorthodox.data.title
import app.patinaandpolish.simplyorthodox.data.vestment

private data class GlanceColors(
    val background: androidx.glance.unit.ColorProvider,
    val title: androidx.glance.unit.ColorProvider,
    val body: androidx.glance.unit.ColorProvider,
)

private fun colorsFor(theme: WidgetTheme): GlanceColors = when (theme) {
    // Resource-backed providers resolve day/night automatically (incl. Material You).
    WidgetTheme.SYSTEM -> GlanceColors(
        ColorProvider(R.color.widget_background),
        ColorProvider(R.color.widget_title),
        ColorProvider(R.color.widget_body),
    )
    WidgetTheme.LIGHT -> GlanceColors(
        ColorProvider(R.color.widget_background_light),
        ColorProvider(R.color.widget_title_light),
        ColorProvider(R.color.widget_body_light),
    )
    WidgetTheme.DARK -> GlanceColors(
        ColorProvider(R.color.widget_background_dark),
        ColorProvider(R.color.widget_title_dark),
        ColorProvider(R.color.widget_body_dark),
    )
    WidgetTheme.TRANSPARENT -> GlanceColors(
        ColorProvider(Color.Transparent),
        ColorProvider(R.color.widget_title_transparent),
        ColorProvider(R.color.widget_body_transparent),
    )
}

/** Renders [day] as [config] asks, or an error when it is null. */
@Composable
internal fun OrthoWidgetContent(config: WidgetConfig, day: OrthoDay?, onClick: GlanceModifier) {
    val context = LocalContext.current
    val colors = colorsFor(config.theme)
    val scale = config.fontScale.multiplier
    // Below this height there's only room for the header plus a line or two.
    val compact = LocalSize.current.height < 100.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(colors.background)
            .cornerRadius(16.dp)
            .padding(10.dp)
            .then(onClick)
    ) {
        val title = day?.title(config.dateStyle).orEmpty()
        if (config.showHeader && title.isNotBlank()) {
            Text(
                text = title,
                maxLines = if (compact) 1 else 2,
                style = TextStyle(
                    color = colors.title,
                    fontSize = (14 * scale).sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(GlanceModifier.height(4.dp))
        }

        when {
            day == null -> BodyText(
                context.getString(R.string.widget_error_body), colors.body, compact, scale,
            )

            else -> {
                val sections = day.sections().filter { config.shows(it.kind) }
                // On small widgets just cap how many of the chosen ones are shown.
                val shown = if (compact) sections.take(2) else sections

                if (shown.isEmpty()) {
                    BodyText(context.getString(R.string.widget_empty_body), colors.body, compact, scale)
                } else {
                    shown.forEachIndexed { index, section ->
                        if (index > 0) Spacer(GlanceModifier.height(4.dp))
                        SectionRow(section, config, day.vestment(section.kind), colors, compact, scale)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionRow(
    section: DaySection,
    config: WidgetConfig,
    vestment: Vestment?,
    colors: GlanceColors,
    compact: Boolean,
    scale: Float,
) {
    val header = LocalContext.current.getString(section.kind.title)

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        if (config.showIcons) {
            SectionIcon(section, header, config.liturgicalColors, vestment, colors, scale)
            Spacer(GlanceModifier.width(8.dp))
        }
        // With an icon the icon labels the row; otherwise prefix the header.
        val text = if (config.showIcons) section.stacked else "$header\n${section.stacked}"
        Text(
            text = text,
            maxLines = if (compact) 1 else 4,
            style = TextStyle(color = colors.body, fontSize = (12 * scale).sp),
            modifier = GlanceModifier.defaultWeight(),
        )
    }
}

/** With [liturgical] colors, the icon sits on a disc of its [vestment] color if it has one. */
@Composable
private fun SectionIcon(
    section: DaySection,
    label: String,
    liturgical: Boolean,
    vestment: Vestment?,
    colors: GlanceColors,
    scale: Float,
) {
    val shown = vestment.takeIf { liturgical }
    // Every row gets the disc's width, so text lines up with and without one.
    val slot = ((if (liturgical) 26 else 18) * scale).dp
    val disc = if (shown == null) GlanceModifier else GlanceModifier
        .background(ColorProvider(shown.color))
        .cornerRadius(slot / 2)

    Box(modifier = GlanceModifier.size(slot).then(disc), contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(section.kind.icon),
            contentDescription = label,
            colorFilter = androidx.glance.ColorFilter.tint(
                shown?.let { ColorProvider(it.glyph) } ?: colors.body,
            ),
            modifier = GlanceModifier.size((18 * scale).dp),
        )
    }
}

@Composable
private fun BodyText(
    text: String,
    color: androidx.glance.unit.ColorProvider,
    compact: Boolean,
    scale: Float,
) {
    Text(
        text = text,
        maxLines = if (compact) 2 else 6,
        style = TextStyle(color = color, fontSize = (12 * scale).sp),
    )
}
