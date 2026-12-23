# Design system

**Direction: the month as a sky.** The anchor is one real object: the moon of Ramadan over an Algerian town. Flat shapes, like cut paper. No decoration that says nothing.

**Signature:** a khatma is 29 moons. Each one has the real phase of its evening, a blue ring when the night is recited, and a gold ring tonight. This is the only bold element. Everything else stays quiet.

**No design decision without a source.** A new screen, colour or component starts from evidence: platform guidance, a study, or what a real app does and what its reviews say. Write the source here. An opinion counts as an opinion.

Source of truth: [`shared/design`](../shared/design). Run `make design` after a change. Both apps then receive the same colours, sizes, icons and illustrations.

## Logo

<img src="../shared/design/brand/icon.svg" width="128" alt="Anis icon">

A mihrab whose base is an open mushaf, with the sun setting in the fold of the pages. It says three things: prayer, Quran, evening.

- Keep free space around it equal to a quarter of its width. Never below 24 px.
- Never rotate it, outline it, recolour it or put it on a photo.
- Files: `brand/icon.svg` (app icon), `brand/mark.svg` (symbol alone), `brand/banner.svg` (README).

## What the evidence says

| Rule in Anis | Why |
|---|---|
| Home answers one question: where do I stand tonight? One action | Reviews of prayer apps complain first about ads and too many features ([roundup](https://unstar.app/blog/muslim-pro-quran-majeed-athan-pillars-tarteel-quran-prayer-apps-ranked-2026), opinion) |
| Show, then name. No sentence that repeats a picture or a title | People read about 20% of the words of a page ([NN/g](https://www.nngroup.com/articles/how-little-do-users-read/)) |
| An icon has a word next to it, except for the few that everyone knows | [NN/g on icons](https://www.nngroup.com/articles/icon-usability/), [Apple on tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars) |
| Details wait behind one tap, never two | [Progressive disclosure](https://www.nngroup.com/articles/progressive-disclosure/) |
| No gradient, glow, or card around everything. Space and thin lines separate | The usual signs of a generated interface ([list](https://supercharge.design/blog/60-signs-of-ai-slop-in-ui-design), opinion) |
| Dark by default, with larger and heavier text, and a light theme | Small text on a dark screen is harder to read ([NN/g](https://www.nngroup.com/articles/dark-mode/)) |
| The moon shows the date, never the progress | It shrinks after night 15, which would look like losing ground |
| The moon is never mirrored in Arabic. The order of the nights is | [Apple on right to left](https://developer.apple.com/design/human-interface-guidelines/right-to-left) |
| No streak, no ranking. A missed night is a quiet outline, never red | Users call streaks discouraging after an illness ([Quranly](https://apps.apple.com/ca/app/quranly/id1559233786) reviews) |
| The day is an arc, with the name and the time of every prayer | The arc alone is hard to read ([Helios](https://apps.apple.com/us/app/helios-golden-hour-forecast/id1260649184) reviews) |
| The qibla dial disappears when the compass is not accurate | A [study of 25 apps](https://ijps.um.edu.my/index.php/fiqh/article/download/61089/18534/173953) found 32% off by 3° or more |
| No Quran text as decoration, ۞ only where the mushaf has it, no crescent with a star | Religious opinions differ on the first, and the last has no agreed basis |

**Moon.** The phase comes from [`shared/reference/moon.py`](../shared/reference/moon.py), checked against the phases [published for Algiers](https://www.timeanddate.com/moon/phases/algeria/algiers?year=2027). In North Africa the evening crescent of February is lit from the lower right.

## Colour

Use the role, never the palette and never a hex value.

| Role | Use | Light | Dark |
|---|---|---|---|
| `background` | Screen | `#ffffff` | `#141820` |
| `surface` | Fields, sheets, bars | `#f3f5f8` | `#1e2430` |
| `surface-tint` | Selected row, quiet button | `#e6ecf7` | `#2a3242` |
| `text`, `text-muted` | Main and secondary text | `#161b26`, `#545c6c` | `#eef0f3`, `#a7afbd` |
| `primary` | Selected state, controls | `#27509e` | `#a3bdf0` |
| `accent` | **Tonight, now or done** | `#e3c57c` | `#e3c57c` |
| `outline`, `outline-strong` | Thin lines, edge of a control | | |
| `danger` | Error, deletion | | |
| `sky-*`, `on-sky-*` | The night scene, same in both themes | `#222c45` | `#222c45` |
| `prayer-*` | Tarawih mode, same in both themes | `#0b0d12` | `#0b0d12` |

- **Flat colours only.** The build has no gradient to offer.
- **Gold has one meaning:** tonight, now, or done. The main button of a screen is gold because it is what to do now.
- **Colour never carries meaning alone** ([WCAG 1.4.1](https://www.w3.org/WAI/WCAG22/Understanding/use-of-color.html)). In dark mode gold and light blue are almost equally bright. So tonight has a thicker ring than a recited night, its row has an arch (Android) or a ring (iPhone) and theirs a tick, and the next prayer has a line under it. On iPhone a recited moon also has a small tick.
- A moon on the background of a screen uses quiet greys, so that only the rings have a colour. On the sky it is cream. The lit part is always the paler one, also in the light theme. In the light theme, a thin line in `outline-strong` keeps a full moon visible on white. On Android these colours are `moon_dark_side`, `moon_lit_side` and `moon_edge`, three names for existing tokens. On iPhone `NightMoon` chooses them.
- The build stops when text falls under 4.5:1, a control edge under 3:1, or text on the sky and in tarawih mode under 7:1.

## Type

Interface: **Readex Pro**, one family for Arabic and Latin (SIL Open Font License).

| Style | Size | Weight | Use |
|---|---|---|---|
| Display | 30 | SemiBold | One number or one short title |
| Title | 22 | SemiBold | Screen title |
| Heading | 17 | SemiBold | Name of a group or a khatma, main button |
| Body | 16 | Regular | Text |
| Label | 15 | Medium | Name of a row, fields, secondary buttons |
| Caption | 13 | Regular | Details |

The sizes stay close to the ones of Android: 22 for a title, 16 for a text, 14 for a label, 12 for a detail ([Material type scale](https://m3.material.io/styles/typography/type-scale-tokens)). Arabic letters are smaller than Latin ones at the same size, so the small sizes are one point larger. The user found the first screens too big and approved sketches of this tighter look in December 2026. Anis still follows the text size of the phone, up to 200%.

Quran text: **only** the Complex's Warsh font. The person sets the size.

**Size for tarawih.** Reading at full speed needs letters of about 0.2° or more ([Legge and Bigelow, 2011](https://legge.dl8.umn.edu/sites/legge.psych.umn.edu/files/2020-08/Legge%20Bigelow%202011%20Does%20size%20matter%20for%20reading%3F%20A%20review%20of%20findings%20from%20vision%20science%20and%20typography.pdf)). The body of a letter in the Warsh font is 0.25 of the size, and one point is about 0.16 mm, so **a size of 87 is readable from 1 metre**, 131 from 1.5 metres. The slider shows this distance. The numbers were measured on Latin letters: confirm them on a real phone and a stand.

**A word of the Quran is never cut between two lines.** At these sizes a word can be wider than the phone. On a screen of 320 points we measured 67 words that are too wide at a size of 87, 2,172 at 131 and 9,627 at 174, out of 22,929 different words. Both systems then cut the word silently. Only those words are drawn smaller, to fill one line.

- Never set letter spacing on Arabic: it breaks the joined letters.
- Never fix the height of a view that holds Arabic.
- Digits follow the language: `ar-DZ` uses 0 to 9.

## Space, shape, motion

- Space: steps of 4 (`space-1` = 4 to `space-12` = 48). Screen margin 20.
- Radius: `control` 14 for fields, `card` 22 for the picture of the touch zones, `pill` for buttons.
- Lists are rows with a thin line, not a stack of cards. No shadow.
- **Rows** are 48 high in a list and 50 for a tool, with the value at the end. The main button is 48. It is the smallest size that [Android asks for a finger](https://support.google.com/accessibility/android/answer/7101858). A drawing can be smaller than its touch area: a moon is 26 wide in a cell of 48 or more. Large text makes a row higher.
- Motion: `quick` 150 ms for feedback, `calm` 320 ms for a change of screen. Nothing loops. Tarawih mode has no decorative motion. Respect "reduce motion": on iPhone, `.motion(Motion.quick, value:)` does it.

## Our own images

| Kind | Files | Rule |
|---|---|---|
| Icons | `design/icons` | 24 × 24, stroke 1.75, round ends. Coloured by the app |
| Night scene | `illustrations/stars`, `hills`, `town`, `town-lights` | Layers. `hills` takes `sky-shape`, `town` takes `background`, so the scene flows into the screen |
| Illustrations | `illustrations/empty-khatma`, `group-khatma` | One per empty screen. No people, no Quran text |
| Moon, arch, day arc, qibla dial | Drawn in code | They show data. The arch is one rak'a |

The minaret is square with a lantern on top, as in Algeria.

New icon: draw it as SVG with strokes, no text, filter or mask, save it in `design/icons`, run `make design`. Do not use another icon set, or two styles will mix.

## Components

| Need | Android | iPhone |
|---|---|---|
| Main action | `Widget.Anis.Button.Accent` | `.buttonStyle(.accent)` |
| Night scene | `ui/sky/NightScene` | `NightScene` |
| Moon, moons of a khatma | `ui/sky/MoonView`, `MoonCell` in an `EvenGrid` | `MoonView`, `NightMoon`, `MoonGrid` |
| Prayers of the day, qibla | `ui/sky/DayArc`, `QiblaDial` | `DayArc`, `QiblaDial` |
| A tool and its value now | `ui/RowView` | `LinkRow` |
| A number with − and + | `ui/StepperView` | `Stepper` |
| Surah and verse | `ui/khatma/VersePicker` | `VersePicker` |
| Quiet action | `Widget.Anis.Button.Quiet`, `.Text`, `.Danger`, `.Row` | `.buttonStyle(.quiet)`, `.rowStyle()`, `LinkRow` |
| Field, list, line | `Widget.Anis.Field`, `.List`, `.Line` | `FormField`, `.plainRowStyle()` |
| Number of a surah | A plain number in `anis_primary` | A plain number in `anisPrimary` |
| Two parts, side by side when there is room | `ui/TwoPanes` | `TwoPanes` |
| Widest line or button | `ui/Column`, `ui/ReadableList` | `Room.readable`, `Room.button` |
| Text | `TextAppearance.Anis.*` | `.anisText(.body)` |
| Colour | `@color/anis_primary` | `Color(.anisPrimary)` |

## Home and the nights

| Part | What it shows | Why |
|---|---|---|
| Night scene, 180 high under the status bar | The night, its date, its moon, the town | It names the evening, then leaves the room to what can be done |
| Tonight | Surah and verses, with the pages and the rak'at at the end of the line, then the gold button | One question, one action |
| Seven nights | Tonight in the middle, a tick under the recited ones. The whole row is one button to the month | Seven cells are too narrow for a finger each on a small phone |
| Five prayers | One line of names and times. Sunrise stays in the section of the prayer times | The next prayer is read among the others, without another screen |
| Tools | Reading, qibla and groups, each with its value | [Progressive disclosure](https://www.nngroup.com/articles/progressive-disclosure/) |

The screen of a khatma starts with its moons, seven on a line as in a calendar, or six under 352 dp so that each keeps 48. The same nights follow in words. A moon or a row opens its night in place: verses, pages, rak'at, logging. Only one is open at a time, none at first. The button to pray stays at the bottom, except when another night is open.

Each app keeps its platform's own habits: Material dialogs, toasts and Back on Android; sheets, navigation stack and system bars on iPhone. On iPhone, Liquid Glass stays on floating controls and never behind Quran text.

The iPhone app has the same parts in the same order, with these differences. A night opens in a sheet at half height, the usual place for details there ([sheets](https://developer.apple.com/design/human-interface-guidelines/sheets)), and the button to pray is in it. The largest text sizes show three nights on home instead of seven.

## Tarawih screen

- `prayer-background`, `prayer-text`, nothing else bright. Contrast above 7:1.
- Text in the middle, stop mark, a small cross and the rak'a number in the corners. No bar, no clock.
- Lower half of the screen moves on, upper half goes back or stops the scrolling. A hint about it belongs to the screen before the prayer, never to this one.
- It works in both orientations. Long lines help: about 13 characters or more on a line ([Atilgan and others, 2020](https://pmc.ncbi.nlm.nih.gov/articles/PMC7720185)).

## Every screen size

A layout follows the room of its window, never the name of the device or how it is held: a tablet can show Anis in a small window, and a phone can unfold ([Apple, layout](https://developer.apple.com/design/human-interface-guidelines/layout), [Android, window size classes](https://developer.android.com/develop/ui/views/layout/use-window-size-classes)). Every function exists in every size. Sizes are in points on iPhone and iPad, in dp on Android.

| Room | What changes | Why |
|---|---|---|
| Width under 600 | One column. Sections at the bottom | Compact width, a phone held upright |
| Width 600 or more | Android: the sections move to the side, where the text starts. iPad: the system tab bar | Android asks for [no bottom bar on large screens](https://developer.android.com/develop/ui/views/layout/build-responsive-navigation). Apple prefers a [tab bar on iPad](https://developer.apple.com/design/human-interface-guidelines/tab-bars) |
| Wider than high, and 600 or more | Two parts side by side: the sky and the night, the arc and the times, the text and its size, the rak'at and the last verse. Each scrolls alone. The main button stays under the second part | [Supporting pane](https://developer.android.com/develop/ui/views/layout/canonical-layouts) |
| Height under 480 | The same from a width of 520. No town, no stars, a small moon, no title above the surahs. The filters take two lines | Almost every phone on its side is that low. A picture never takes the place of a control |
| Width 840 or more, on Android. The regular size on iPad | A list keeps what was opened beside it: khatmas, surahs | [List and detail](https://developer.apple.com/design/human-interface-guidelines/split-views): show one more level when there is room |
| Height 1000 or more, or a wide tablet | On iPhone, home shows the six times of the day, not only the next one. Android always shows the five prayers | Room is used for content, not for larger pictures |
| Largest text sizes | The two parts are always one under the other | A half column would cut the words |

- **Widest line** 672, the readable width of iPadOS. Lists, forms and the reader stop there and stay in the middle. **Widest button** 480. [Android asks for the same](https://developer.android.com/docs/quality-guidelines/adaptive-app-quality): no button or field as wide as a tablet.
- **The sky** grows with the window until 176 for the town, from 88 on Android, then repeats, mirrored, beside itself. It is never stretched.
- **The mushaf** shows two facing pages on iPad when each has at least 400 and 14 letters of its size. The odd page is on the right, as in the printed book. The Android reader is one continuous list, so it keeps one column.
- **iPhone Duo.** Half folded, each part of a screen stays on its own side of the fold, and the prayer text stays in one half ([Apple, designing for iPhone Duo](https://developer.apple.com/design/human-interface-guidelines/designing-for-iphone-duo)). Closing the phone keeps what was open.
- **Android foldables** follow the same rule, with the position of the hinge from `androidx.window`. Folded like a book, the two parts of a screen, or a list and its detail from a width of 600, have one side each. Folded like a laptop, the first part is above the hinge and the controls below it. The prayer text stays in the upper half, or in the right one, where its lines start. Android asks to [keep controls and text off the fold](https://developer.android.com/develop/ui/compose/layouts/adaptive/foldables/learn-about-foldables). Forms and lists that scroll through a lying hinge stay as they are, and so do forms in the middle of a book.
- **Keyboard and page turner.** In tarawih mode, down, page down, left and space move on; up, page up and right go back; Escape finishes. In the reader, the left and right arrows turn the pages on iPad, and up, down, page up, page down and space move the text on Android. Android lists show the row under the mouse or the focus.
- **Distance.** A point is larger on a 13-inch iPad (0.19 mm) than on a phone (0.16 mm). So the distance shown before the prayer is a little too short there, never too long.

## Every screen, before it is done

- [ ] Arabic first: reading order, arrows and progress go from right to left
- [ ] Dark, then light, 200% text, small phone. No word is cut in two: `LargeText.stack` on Android and `RowOrColumn` on iPhone put a row in a column
- [ ] Phone on its side, tablet both ways, unfolded and half folded phone. `make android-screens` draws them
- [ ] Touch targets of 48, name for the screen reader
- [ ] Loading, empty, error and long-text states
- [ ] Plain words. The button says what happens: "Create the khatma", not "OK"
