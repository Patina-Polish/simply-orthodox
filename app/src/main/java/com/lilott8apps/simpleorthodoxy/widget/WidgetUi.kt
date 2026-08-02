package com.lilott8apps.simpleorthodoxy.widget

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
import com.lilott8apps.simpleorthodoxy.R
import com.lilott8apps.simpleorthodoxy.data.WidgetConfig
import com.lilott8apps.simpleorthodoxy.data.WidgetTheme

/** Everything the widget composable needs to render one update. */
internal data class WidgetRenderState(
    val config: WidgetConfig,
    val content: WidgetContent?,
    val isError: Boolean,
)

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

private fun iconFor(type: SectionType): Int? = when (type) {
    SectionType.FASTING -> R.drawable.ic_section_fasting
    SectionType.FEASTS -> R.drawable.ic_section_feasts
    SectionType.SAINTS -> R.drawable.ic_section_saints
    SectionType.READINGS -> R.drawable.ic_section_readings
}

@Composable
internal fun OrthoWidgetContent(state: WidgetRenderState, onClick: GlanceModifier) {
    val context = LocalContext.current
    val colors = colorsFor(state.config.theme)
    val scale = state.config.fontScale.multiplier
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
        val title = state.content?.title.orEmpty()
        if (state.config.showHeader && title.isNotBlank()) {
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
            state.isError -> BodyText(
                context.getString(R.string.widget_error_body), colors.body, compact, scale,
            )

            else -> {
                val sections = state.content?.sections.orEmpty()
                // `sections` already reflects the enabled toggles; on small widgets
                // just cap how many of them are shown (don't override the choice).
                val shown = if (compact) sections.take(2) else sections

                if (shown.isEmpty()) {
                    BodyText(context.getString(R.string.widget_empty_body), colors.body, compact, scale)
                } else {
                    shown.forEachIndexed { index, section ->
                        if (index > 0) Spacer(GlanceModifier.height(4.dp))
                        SectionRow(section, state.config.showIcons, colors, compact, scale)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionRow(
    section: WidgetSection,
    showIcons: Boolean,
    colors: GlanceColors,
    compact: Boolean,
    scale: Float,
) {
    val iconRes = iconFor(section.type)
    val withIcon = showIcons && iconRes != null
    val iconSize = (18 * scale).dp

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        if (withIcon) {
            Image(
                provider = ImageProvider(iconRes!!),
                contentDescription = section.header,
                colorFilter = androidx.glance.ColorFilter.tint(colors.body),
                modifier = GlanceModifier.size(iconSize),
            )
            Spacer(GlanceModifier.width(8.dp))
        }
        // With an icon the icon labels the row; otherwise prefix the header.
        val text = if (withIcon) section.body else "${section.header}\n${section.body}"
        Text(
            text = text,
            maxLines = if (compact) 1 else 4,
            style = TextStyle(color = colors.body, fontSize = (12 * scale).sp),
            modifier = GlanceModifier.defaultWeight(),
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
