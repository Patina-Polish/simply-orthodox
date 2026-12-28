# Liturgical icon colors

**Why:** recognize the kind of day at a glance. No color may mean two things.

**What:** a per-widget "Icon colors" setting, *Match theme* (default, unchanged look)
or *Liturgical*. Liturgical draws a section's icon on a disc of its color, with a
light or dark glyph so it reads on all four themes. It needs section icons on.
Following the phone's palette is already the System theme.

| Color | Means | Given up |
|---|---|---|
| White | Feasts of the Lord, incl. Pascha, Palm Sunday, Pentecost | |
| Blue | Theotokos | angels, virgins (gold) |
| Red | Martyrs | apostles (gold), Nativity/Apostles' fasts (purple), Holy Week (black) |
| Green | Monastics | Palm Sunday, Pentecost (white), prophets (gold) |
| Gold | Sacred things: scripture, apostles, prophets, hierarchs, every other feast or saint | |
| Purple | Fasts outside Holy Week | |
| Black | Fasting in Holy Week | Lenten weekdays (purple) |

- Fasting: no color on "No Fast" and "Fast Free" days.
- Feasts: the API's major-feast level decides, else the first feast's wording. A row
  that only shows a service level gets no color.
- Saints: the first saint's wording. The API gives no type, so a monastic or martyr
  listed only as "St" is gold.
- Readings: always gold, the color of sacred objects.

**Approaches:** color each row's icon (chosen: a feast inside a fast shows both), or
the whole background (bolder, but one color per day hides the fast).

**In the app (added later):** Home always uses these colors, with a faint wash on each
card. The menu icons use related accents: Home blue (church domes), News green, Widgets
purple, Icons gold, Saints red, Settings neutral.

**Not doing:** notification colors, per-jurisdiction palettes, custom colors.

**Steps:** `Vestment` rules with tests; `WidgetConfig.liturgicalColors`; discs in
`WidgetUi`; the setting on the configure screen; check the rules over a year of data.
