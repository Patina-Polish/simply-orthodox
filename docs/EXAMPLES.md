# Example outputs

Traces the sample API response in [`sample-api-response.json`](./sample-api-response.json)
through the app's formatting layers so you can see what reaches the screen. The
inputs/outputs below are produced by `OrthocalParser` → `WidgetTextFormatter`
(`widget/WidgetTextFormatter.kt`) and the renderers in `widget/WidgetUi.kt` /
`notify/OrthoNotifications.kt`.

## 1. API response → `OrthoDay`

`OrthocalParser.parse(...)` keeps only the fields the app uses and turns `null`
collections into empty lists:

```
OrthoDay(
  year=2026, month=6, day=18, weekday=4 (Thursday), tone=1,
  titles=["Thursday of the 3rd week after Pentecost"],
  summaryTitle="Martyr Leontius and Companions",
  feastLevelDescription="Liturgy",
  feasts=[],
  fastLevelDesc="Apostles Fast",
  fastExceptionDesc="Wine and Oil are Allowed",
  saints=["Martyr Leontius and Companions"],
  readings=[
    Reading(source="Epistle", display="Romans 8.22-27", shortDisplay="Rom 8.22-27"),
    Reading(source="Gospel",  display="Matthew 10.23-31", shortDisplay="Matt 10.23-31"),
  ],
)
```

## 2. `OrthoDay` → `WidgetContent` (default config, en-US)

`WidgetTextFormatter.format(day, WidgetConfig())` with the default config
(`DateStyle.FULL`, all sections on):

```
title = "Thursday, June 18, 2026 — Martyr Leontius and Companions"

sections:
  FASTING  "Fasting"         -> "Apostles Fast — Wine and Oil are Allowed"
  FEASTS   "Feasts"          -> "Liturgy"
  SAINTS   "Commemorations"  -> "• Martyr Leontius and Companions"
  READINGS "Readings"        -> "Epistle: Romans 8.22-27\nGospel: Matthew 10.23-31"
```

## 3. Widget render (icons on)

In a medium/large widget with section icons enabled, each icon'd row drops the
header (the icon labels it); the iconless Readings row keeps its header:

```
┌──────────────────────────────────────────────┐
│ Thursday, June 18, 2026 — Martyr Leontius …   │   ← title (header)
│                                                │
│ 🕊  Apostles Fast — Wine and Oil are Allowed   │   ← FASTING  (tinted icon)
│ 🍞  Liturgy                                     │   ← FEASTS
│ ⛪  • Martyr Leontius and Companions            │   ← SAINTS
│ Readings                                       │   ← READINGS (no icon → header kept)
│ Epistle: Romans 8.22-27                        │
│ Gospel: Matthew 10.23-31                       │
└──────────────────────────────────────────────┘
```

On a **compact** widget the same content is capped to the first two enabled
sections (e.g. Fasting + Feasts), respecting whatever toggles are on.

Colors come from the chosen `WidgetTheme` (System uses Material You dynamic
colors; Transparent draws no background and uses light text with a shadow).

## 4. Daily notification

`OrthoNotifications.showDaily(...)` formats with `DateStyle.MEDIUM`, shows the
fasting line collapsed, and the full day expanded:

```
Title:     Jun 18, 2026 — Martyr Leontius and Companions
Collapsed: Apostles Fast — Wine and Oil are Allowed
Expanded:  Fasting: Apostles Fast — Wine and Oil are Allowed
           Feasts: Liturgy
           Commemorations: • Martyr Leontius and Companions
           Readings: Epistle: Romans 8.22-27 · Gospel: Matthew 10.23-31
```

> Icons in section 3 are illustrative; the app uses the tintable vector drawables
> `res/drawable/ic_section_{fasting,feasts,saints}.xml`. Readings has no icon.
