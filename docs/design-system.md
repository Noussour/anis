# Design system

**Direction: the sky after Maghrib.** Night indigo at the top, violet in the middle, one warm line of light on the horizon. It should feel calm enough for prayer and warm enough for every day.

**Dark first.** The app is used at night, so dark is the default theme and the one to design first. Light and "same as the phone" are choices in the settings.

Source of truth: [`shared/design`](../shared/design). Run `make design` after a change. Both apps then receive the same colours, sizes, icons and illustrations.

## Logo

<img src="../shared/design/brand/icon.svg" width="128" alt="Anis icon">

A mihrab whose base is an open mushaf, with the sun setting in the fold of the pages. It says three things: prayer, Quran, evening.

- Keep free space around it equal to a quarter of its width. Never below 24 px.
- Never rotate it, outline it, recolour it or put it on a photo.
- Files: `brand/icon.svg` (app icon), `brand/mark.svg` (symbol alone), `brand/banner.svg` (README).

## Colour

Use the role, never the palette and never a hex value.

| Role | Use | Light | Dark |
|---|---|---|---|
| `background` | Screen | `#faf7ff` | `#140b2e` |
| `surface` | Cards, fields, bars | `#ffffff` | `#231549` |
| `surface-tint` | Selected row, quiet panel | `#f0e9fe` | `#2e1d60` |
| `text`, `text-muted` | Main and secondary text | `#1b0f3f`, `#5a4b85` | `#faf7ff`, `#bcaee0` |
| `primary` | Main actions, selected state | `#6139c9` | `#a98bf5` |
| `accent` | **One** warm action per screen | `#f58a4a` | `#ffa86e` |
| `outline`, `outline-strong` | Decoration, edge of a control | | |
| `success`, `danger` | Confirmation, error, deletion | | |
| `hero-*` | The dusk card | | |
| `prayer-*` | Tarawih mode, same in both themes | | |

- **One gradient only:** the dusk card, once per screen, to show tonight. No gradient on text, buttons or icons.
- **One accent per screen.** If two buttons need it, one of them is not the main action.
- Colour never carries meaning alone. Add a word or an icon.
- The build stops when a text pair falls under 4.5:1 or a control edge under 3:1.

## Type

Interface: **Readex Pro**, one family for Arabic and Latin (SIL Open Font License).

| Style | Size | Weight | Use |
|---|---|---|---|
| Display | 34 | SemiBold | One number or one short title |
| Title | 26 | SemiBold | Screen title |
| Heading | 20 | SemiBold | Card title, main button |
| Body | 16 | Regular | Text |
| Label | 15 | Medium | Fields, secondary buttons |
| Caption | 13 | Regular | Details |

Quran text: **only** the Complex's Warsh font, size `mushaf-reading` (28) or `mushaf-tarawih` (40), adjustable by the person. At 1.5 metres, letters need about 6 mm, close to 38 dp. Test it on the real phone and stand.

- Never set letter spacing on Arabic: it breaks the joined letters.
- Never fix the height of a view that holds Arabic.
- Digits follow the language: `ar-DZ` uses 0 to 9.

## Space, shape, motion

- Space: steps of 4 (`space-1` = 4 to `space-12` = 48). Screen margin 20, between cards 16, inside cards 20.
- Radius: `small` 8, `control` 14, `card` 22, `sheet` 30, `pill` for the main button. Nested corners get smaller, never equal.
- Depth comes from a one-pixel outline and tint, not from shadows.
- Motion: `quick` 150 ms for feedback, `calm` 320 ms for a change of screen. Nothing loops. Tarawih mode has no decorative motion. Respect "reduce motion".

## Our own images

| Kind | Files | Rule |
|---|---|---|
| Icons | `design/icons`, 38 files | 24 × 24, stroke 1.75, round ends. Coloured by the app |
| Illustrations | `design/illustrations`, 6 files | One per empty screen or first use. No people, no Quran text |
| Star badge | Drawn in code | Eight points. Only around night, surah and verse numbers |

New icon: draw it as SVG with strokes, no text, filter or mask, save it in `design/icons`, run `make design`. Do not use another icon set, or two styles will mix.

## Components

| Need | Android | iPhone |
|---|---|---|
| Main action | `Widget.Anis.Button.Accent` | `.buttonStyle(.accent)` |
| Card | `Widget.Anis.Card` | `Color(.anisSurface)` with `Radius.card` |
| Dusk card | `@drawable/bg_dusk` | `.background(.dusk)` |
| Quiet action | `Widget.Anis.Button.Quiet`, `.Text`, `.Danger` | |
| Field, list, note | `Widget.Anis.Field`, `.List`, `.Text.Note` | |
| Number badge | `@drawable/bg_star_badge` | `StarBadge` |
| Text | `TextAppearance.Anis.*` | `.anisText(.body)` |
| Colour | `@color/anis_primary` | `Color(.anisPrimary)` |

Each app keeps its platform's own habits: Material dialogs, toasts and Back on Android; sheets, navigation stack and system bars on iPhone. On iPhone, Liquid Glass stays on floating controls and never behind Quran text.

## Tarawih screen

- `prayer-background`, `prayer-text`, nothing else bright. Contrast above 7:1.
- Text in the middle, stop mark, rak'a number in a corner. No bar, no button, no clock.
- Lower half of the screen moves on, upper half goes back or stops the scrolling. A hint about it belongs to the screen before the prayer, never to this one.

## Every screen, before it is done

- [ ] Arabic first: reading order, arrows and progress go from right to left
- [ ] Dark, then light, 200% text, small phone. No word is cut in two: on Android, `LargeText.stack` puts a row in a column
- [ ] Touch targets of 48, name for the screen reader
- [ ] Loading, empty, error and long-text states
- [ ] Plain words. The button says what happens: "Create the khatma", not "OK"
