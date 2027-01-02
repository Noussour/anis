# Design system

**Direction: the month as a sky.** The anchor is one real object: the moon of Ramadan over an Algerian town. Flat shapes, like cut paper. No decoration that says nothing.

**Signature:** a khatma is a sky of moons, 29 for tarawih, 30 at a time for a longer plan. Each one has the real phase of its evening, and a gold tick when the night or the day is recited. This is the only bold element. Everything else stays quiet.

**No design decision without a source.** A new screen, colour or component starts from evidence: platform guidance, a study, or what a real app does and what its reviews say. Write the source here. An opinion counts as an opinion.

Source of truth: [`shared/design`](../shared/design). Run `make design` after a change. Both apps then receive the same colours, sizes, icons and illustrations.

## Logo

<img src="../shared/design/brand/icon.svg" width="128" alt="Anis icon">

A mihrab whose base is an open mushaf, with the sun setting in the fold of the pages. It says three things: prayer, Quran, evening.

- Keep free space around it equal to a quarter of its width. Never below 24 px.
- Never rotate it, outline it, recolour it or put it on a photo.
- `mark.svg` has light pages: put it on the night of the icon, never on a light ground.
- Files: `brand/icon.svg` (app icon), `brand/mark.svg` (symbol alone), `brand/banner.svg` (README).

## What the evidence says

| Rule in Anis | Why |
|---|---|
| Home answers one question: what do I recite in this prayer? One gold button. The khatma is a quiet line below, and takes the first place only in a night of tarawih | Most people here pray daily and few read a portion daily ([problem.md](problem.md)). [Apple on buttons](https://developer.apple.com/design/human-interface-guidelines/buttons): the prominent style is for the most likely action. Reviews of prayer apps complain first about ads and too many features ([roundup](https://unstar.app/blog/muslim-pro-quran-majeed-athan-pillars-tarteel-quran-prayer-apps-ranked-2026), opinion) |
| Show, then name. No sentence that repeats a picture or a title | People read about 20% of the words of a page ([NN/g](https://www.nngroup.com/articles/how-little-do-users-read/)) |
| An icon has a word next to it, except for the few that everyone knows | [NN/g on icons](https://www.nngroup.com/articles/icon-usability/), [Apple on tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars) |
| On Android, the five sections have their words, and their order starts where the reading starts | The five pictures alone were tried in December 2026. The moon was then both "Khatmas" and "My plan", and nothing said which. Words help ([NN/g on icons](https://www.nngroup.com/articles/icon-usability/)), and a bar follows the direction of the language ([Apple on right to left](https://developer.apple.com/design/human-interface-guidelines/right-to-left)) |
| A tick says done, saved or chosen. What is known by heart is a heart, on both phones | One picture for one meaning ([NN/g on consistency](https://www.nngroup.com/articles/consistency-and-standards/)) |
| The filter of the khatmas has the same circle as the button beside it. The circle takes the colour of a selected choice while the filters are open | [NN/g on consistency](https://www.nngroup.com/articles/consistency-and-standards/). The circle alone used to say that they are open, so one of two equal buttons looked unfinished |
| On an ordinary phone, the arc of the day and its rows are shorter, so that "estimated times" is seen without scrolling | People look mostly at the first screen ([NN/g](https://www.nngroup.com/articles/scrolling-and-attention/)). This line protects from a wrong time, so it cannot wait under the bar |
| Details wait behind one tap, never two | [Progressive disclosure](https://www.nngroup.com/articles/progressive-disclosure/) |
| No gradient, glow (except the sun on the arc), or card around everything. Space and thin lines separate | The usual signs of a generated interface ([list](https://supercharge.design/blog/60-signs-of-ai-slop-in-ui-design), opinion) |
| Dark by default, with larger and heavier text, and a light theme | Small text on a dark screen is harder to read ([NN/g](https://www.nngroup.com/articles/dark-mode/)) |
| The moon shows the date, never the progress | It shrinks after night 15, which would look like losing ground |
| The sky of home follows the prayer: first light at Fajr, a sun from sunrise, a pink line after sunset, the night from Isha. Only home does it, and the other skies stay at night | Home names the prayer of this hour, and the picture says the same. The background of [Apple Weather](https://www.macrumors.com/guide/ios-15-weather-app) changes through the day and the night, and [Simple Salah Times](https://mwm.ai/apps/simple-salah-times/6760982824) has a sky for each prayer. We found no study and no review about it, so this is an opinion |
| At Maghrib the sun is not drawn | The time starts when it has set |
| Before a prayer, everything to choose is in one view, and hints come last | People spend 57% of their viewing time on the first screen of a web page ([NN/g](https://www.nngroup.com/articles/scrolling-and-attention/)). The notice that scholars differ was there, and it must be seen before the start |
| The slider for the distance touches the text it changes. The window on the text grows only when the finger leaves the slider | Things that are close are seen as belonging together ([NN/g](https://www.nngroup.com/articles/chunking/)). A slider that moves under the finger is hard to hold (opinion) |
| The moon is never mirrored in Arabic. The order of the nights is | [Apple on right to left](https://developer.apple.com/design/human-interface-guidelines/right-to-left) |
| The next prayer is the only one in gold: at the end of the line above the arc, on the arc, and in the list of the day. The others are in the ordinary text colour, and sunrise is quiet, because it is not a prayer. | Gold means tonight, now or done, and one gold thing is found at once. On Android a light beats around the sun of the arc in 1.2 seconds. The beat was a choice of the owner of the app, and it is the only light that moves. It was around the next prayer first, which then looked like the thing that moves. It is still when the phone asks for less motion ([WCAG 2.3.3](https://www.w3.org/WAI/WCAG22/Understanding/animation-from-interactions.html)) |
| Under the prayer times, the notifications and the qibla are two buttons with their names. On home the qibla is a named tool, and the notifications are one tap further, with the prayer times | Words help ([NN/g on icons](https://www.nngroup.com/articles/icon-usability/)). The two round pictures in the corners of the sky did not say what they open |
| Two tools are rows, three or more are pictures with their names. "My plan" is a calendar | Two circles alone floated in an empty screen. The moon is already the picture of the khatmas ([NN/g on consistency](https://www.nngroup.com/articles/consistency-and-standards/)) |
| The question about the next prayer among the notifications comes on home, after the first start, with its reason | [Apple on notifications](https://developer.apple.com/design/human-interface-guidelines/managing-notifications): say why before the system asks |
| The surah and the page at the top of the reader are plain text. A touch on one opens the choice of another, with the same rows as the list of the Quran | A choice of the owner of the app: two buttons above the text took its room. The place and the way to change it are one thing ([NN/g on recognition](https://www.nngroup.com/articles/recognition-and-recall/)). A screen reader says what the touch does |
| No streak, no ranking. A missed night is a quiet outline, never red | Users call streaks discouraging after an illness ([Quranly](https://apps.apple.com/ca/app/quranly/id1559233786) reviews) |
| The day is an arc, with the name and the time of every prayer | The arc alone is hard to read ([Helios](https://apps.apple.com/us/app/helios-golden-hour-forecast/id1260649184) reviews) |
| The qibla dial always turns, and says its error above 20°. The band around the Kaaba is as wide as the error. The arch turns gold when the Kaaba is at the top. Above 35° the words ask for the figure 8 and never say that the qibla is ahead. A Pixel 8 Pro said 90° for a whole visit, so a hidden dial looked broken | A [study of 25 apps](https://ijps.um.edu.my/index.php/fiqh/article/download/61089/18534/173953) found 32% off by 3° or more |
| The first choice of a new khatma is its kind, as two pictures: every day or tarawih. The words and the fields follow it | [Werd](https://play.google.com/store/apps/details?id=com.werd.app) and [Quran Habit](https://apps.apple.com/app/id6760786830) also keep a Ramadan khatma apart from the others |
| Five usual lengths, a week, 1, 3 and 6 months, a year, then any number of days | [Quran Khatam Planner](https://apps.garmin.com/apps/83846475-28aa-4f49-ab49-720698c67245) offers fixed plans of 7 to 365 days beside any number. A chip is made for [one choice in a small set](https://m2.material.io/components/chips) |
| A plan of more than 30 parts shows 30 moons at a time, with two arrows, and opens at today | The day that was chosen stays close to its moon. A [date picker](https://m1.material.io/components/pickers.html) also goes one month at a time |
| Under a chosen night, the next two nights are listed with their verses and their day, and "Log it" stands beside the night | Seeing what comes next avoids tapping moons one by one ([NN/g on recognition rather than recall](https://www.nngroup.com/articles/recognition-and-recall/)), and keeping the logging button next to the night uses the room without pushing the list off screen ([NN/g on scrolling](https://www.nngroup.com/articles/scrolling-and-attention/)) |
| In the khatmas list, the active khatma stands at the top in a night sky with its gold button, and the others follow below | Gives one prominent action to the ongoing plan ([Apple on buttons](https://developer.apple.com/design/human-interface-guidelines/buttons)) and puts the primary task above the fold while keeping finished or paused plans one glance away ([NN/g on progressive disclosure](https://www.nngroup.com/articles/progressive-disclosure/)) |
| In the groups list, the group illustration stands above the rows and each row shows the role, member count and overlapping member initial badges | Member initials let a person recognize who is in a group at a glance rather than recalling it ([NN/g on recognition rather than recall](https://www.nngroup.com/articles/recognition-and-recall/)). Anchoring a short list with the existing group illustration keeps visual consistency with the empty and wide layouts (opinion) |
| After missed days, a daily khatma says its pages each day, not a percentage | In the test story of a year, the percentage passes 10,000 near the end |
| An everyday prayer starts from home. The prayer is named, and the voice finds any place of the Quran, so nothing has to be chosen | [Apple on entering data](https://developer.apple.com/design/human-interface-guidelines/entering-data): choosing in a list is easier than typing, and good default values leave less to do. All the reasons are in [everyday-prayer.md](everyday-prayer.md) |
| Two views of one screen, a prayer or a reading from any place, share one control at the top | [Apple on segmented controls](https://developer.apple.com/design/human-interface-guidelines/segmented-controls), [Material on segmented buttons](https://m3.material.io/components/segmented-buttons/guidelines) |
| After an everyday prayer, one question for each surah, which can be left without an answer | The person alone knows if they looked at the text ([everyday-prayer.md](everyday-prayer.md)) |
| Two wheels to choose where the verses start, two for where they stop. Another surah is proposed whole | The same wheels as after a prayer, so there is nothing new to learn |
| Above the arc, the last prayer and the next one stand at the two ends, in minutes: "28 min ago", "In 51 min". Nothing is red | The red timer with + and seconds was tried in December 2026. Red says danger to many people ([Apple on colour](https://developer.apple.com/design/human-interface-guidelines/color)), and a prayer that started is not one. Naming both prayers leaves nothing to decode. Home says the same in the same words. The notification of the next prayer keeps the first timer, because the phone draws it alone: its colour says the same as its sign ([WCAG 1.4.1](https://www.w3.org/WAI/WCAG22/Understanding/use-of-color.html)) |
| The school of Asr is one quiet button under the prayer times, and says the choice that is on | It is chosen once, so it comes after what is used every day. It names the schools, because nobody has to know the length of a shadow |
| "Now" stands beside the prayer whose time it is | The list says what is next in gold. Without the word, the prayer of this hour looked like the ones that are over |
| A touch on a prayer opens one sheet with its sound and its reminder. The list shows a picture only where something sounds or vibrates | Details wait behind one tap. Six crossed speakers said six times that nothing happens. A [bottom sheet](https://m3.material.io/components/bottom-sheets/guidelines) keeps the times in view |
| On iPhone, that sheet has two choices, "Sound" and "Muted", and a menu for the reminder. "Notifications" opens the same sheet for all the prayers | The system has no notification that only vibrates: the silent mode of the phone decides. [Apple on segmented controls](https://developer.apple.com/design/human-interface-guidelines/segmented-controls), [on pop-up buttons](https://developer.apple.com/design/human-interface-guidelines/pop-up-buttons) |
| On the arc, the part of the day that is over is bright and grows wider until now, like the tail of a comet, and prayers still to come are rings. The sun is the plain pale disc of home, larger than a prayer. The next prayer is drawn in front of it, or the sun would hide it in the last minutes. The sun travels to its place once, in 0.9 seconds, when the screen opens, and is there at once when the phone asks for less motion | On a real phone in Arabic, at 10 in the morning, the sun seemed to go down: the day goes from right to left ([Material on bidirectionality](https://m2.material.io/design/usability/bidirectionality.html)), and nothing said so. The sun and the next prayer were both gold circles, and nobody could say which one moves. An arrow in the sun was tried first, and the owner of the app refused it. Size, tail and colour together tell them apart ([WCAG 1.4.1](https://www.w3.org/WAI/WCAG22/Understanding/use-of-color.html)) |
| A city is chosen in a list with a search, also in the forms | A menu cannot hold 7,000 names. The country of the person comes first, and the others say their country |
| The voices of the adhan are a list, and a touch chooses and plays at once | A name says nothing about a voice: it has to be heard. One touch instead of two ([NN/g on recognition](https://www.nngroup.com/articles/recognition-and-recall/)). Adding a file is a button under the list, because it is not a choice |
| The moon of the arc is small and stands above the line | On the line, it hid the prayer that had just started |
| "Use my location" is one button above the list of cities, with what happens to the place under it. The question of the system comes only after the tap | [Apple on privacy](https://developer.apple.com/design/human-interface-guidelines/privacy): ask when the person uses the feature, and say why |
| Each prayer has three pictures, sound, vibration, muted, and the choice is written under its name. A first row changes all of them | The person sees and changes everything in one view, instead of opening a list for each prayer ([NN/g on recognition](https://www.nngroup.com/articles/recognition-and-recall/)). A widely used prayer app has one list for each (opinion) |
| Help about the battery is one line of the notification settings, never a window that opens by itself | [Apple on notifications](https://developer.apple.com/design/human-interface-guidelines/managing-notifications): the settings of notifications belong inside the app. A window at the start interrupts everybody for the few phones that need it (opinion) |
| On iPhone, home and the prayer times stop growing at 235%, the third of the five accessibility sizes. A prayer and its time always share a line | A choice of the owner of the app: at 310% three rows filled the window. [WCAG 1.4.4](https://www.w3.org/WAI/WCAG22/Understanding/resize-text.html) asks for 200%, which is also the largest text of Android. The Quran, the forms and the settings still follow the phone to the end |
| The first start is one page: a picture of the text and the voice, a title, one line and "Start" | Five pages with a tour in the settings were tried in December 2026. They described the mushaf, the times, the khatma and the groups, which the bar already names. [Apple on onboarding](https://developer.apple.com/design/human-interface-guidelines/onboarding): fast, fun and optional, and no setup that can wait |
| No Quran text as decoration, ۞ only where the mushaf has it, no crescent with a star | Religious opinions differ on the first, and the last has no agreed basis |

**Moon.** The phase comes from [`shared/reference/moon.py`](../shared/reference/moon.py), checked against the phases [published for Algiers](https://www.timeanddate.com/moon/phases/algeria/algiers?year=2027). In North Africa the evening crescent of February is lit from the lower right.

## Colour

Use the role, never the palette and never a hex value.

| Role | Use | Light | Dark |
|---|---|---|---|
| `background` | Screen | `#f8f5fc` | `#161026` |
| `surface` | Fields, sheets, bars | `#ffffff` | `#221938` |
| `surface-tint` | Selected row, quiet button | `#f0e9fe` | `#30254c` |
| `verse-here` | Behind the words recited, or the verse touched or opened, in the reader | `#dacdfc` | `#463868` |
| `text`, `text-muted` | Main and secondary text | `#1d1433`, `#5a4b85` | `#f8f3e8`, `#c6bcdb` |
| `primary` | Selected state, controls | `#6139c9` | `#bfa8f8` |
| `accent` | **Today, now or done** | `#eeb52f` | `#f7c548` |
| `outline`, `outline-strong` | Thin lines, edge of a control | | |
| `ahead`, `elapsed` | Timer before a prayer, and after its start. Always with a sign | `#1a6b3f`, `#b3261e` | `#8fe3b0`, `#ffb4ab` |
| `danger` | Error, deletion | | |
| `sky-*`, `on-sky-*` | The night scene, same in both themes | `#2b1d5e` | `#2b1d5e` |
| `sky-dawn-*`, `sky-day-*`, `sky-dusk-*` | The sky of home outside the night, same in both themes | `#35297a`, `#4b3aa8`, `#43216b` | the same |
| `prayer-*` | Tarawih mode, same in both themes | `#0c0816` | `#0c0816` |

- **Flat colours only.** The build has no gradient to offer.
- **Gold has one meaning:** today or tonight, now, or done. The main button of a screen is gold because it is what to do now.
- Colour never carries meaning alone: a recited night also has a tick.
- The build stops when text falls under 4.5:1, a control edge under 3:1, or text on any sky and in tarawih mode under 7:1.

## Type

Interface: **Readex Pro**, one family for Arabic and Latin (SIL Open Font License).

| Style | Size | Weight | Use |
|---|---|---|---|
| Display | 34 | SemiBold | One number or one short title |
| Title | 26 | SemiBold | Screen title |
| Heading | 20 | SemiBold | Name of a row, main button |
| Body | 17 | Regular | Text |
| Label | 16 | Medium | Fields, secondary buttons |
| Caption | 14 | Regular | Details |

Quran text: **only** the Complex's Warsh font. The person sets the size.

**Size for tarawih.** Reading at full speed needs letters of about 0.2° or more ([Legge and Bigelow, 2011](https://legge.dl8.umn.edu/sites/legge.psych.umn.edu/files/2020-08/Legge%20Bigelow%202011%20Does%20size%20matter%20for%20reading%3F%20A%20review%20of%20findings%20from%20vision%20science%20and%20typography.pdf)). The body of a letter in the Warsh font is 0.25 of the size, and one point is about 0.16 mm, so **a size of 87 is readable from 1 metre**, 131 from 1.5 metres. The slider shows this distance. The numbers were measured on Latin letters: confirm them on a real phone and a stand.

**A word of the Quran is never cut between two lines.** At these sizes a word can be wider than the phone. On a screen of 320 points we measured 67 words that are too wide at a size of 87, 2,172 at 131 and 9,627 at 174, out of 22,929 different words. Both systems then cut the word silently. Only those words are drawn smaller, to fill one line.

- Never set letter spacing on Arabic: it breaks the joined letters.
- Never fix the height of a view that holds Arabic.
- Digits follow the language: `ar-DZ` uses 0 to 9.

## Space, shape, motion

- Space: steps of 4 (`space-1` = 4 to `space-12` = 48). Screen margin 20.
- Radius: `control` 14 for fields, `card` 22 for the picture of the touch zones, `pill` for buttons.
- Lists are rows with a thin line, not a stack of cards. No shadow. Icons, words and lines of every row start at the screen margin.
- Motion: `quick` 150 ms for feedback, `calm` 320 ms for a change of screen. Nothing loops. Tarawih mode has no decorative motion. Respect "reduce motion": on iPhone, `.motion(_:value:)` does.
- Motion between screens, on Android: the main sections fade in place (`quick`), because they are beside each other ([Material, fade through](https://github.com/material-components/material-components-android/blob/master/docs/theming/Motion.md)). A detail rises a little over its list (`calm`) and goes back faster (`quick`). It moves up, not sideways: the system plays it and does not know the direction of the app's language. Tarawih mode appears at once.

## Our own images

| Kind | Files | Rule |
|---|---|---|
| Icons | `design/icons` | 24 × 24, stroke 1.75, round ends. Coloured by the app |
| Night scene | `illustrations/stars`, `hills`, `town`, `town-lights`, `town-wide`, `town-wide-lights` | Layers. `hills` takes `sky-shape`, `town` takes `background`, so the scene flows into the screen. The wide town is for a scene behind a whole window |
| Illustrations | `illustrations/empty-khatma`, `group-khatma`, `mushaf`, `prayer-page` | One per empty screen, and beside a list or a form in a wide window. `prayer-page` is for the first start: its lines are bars. No people, no Quran text |
| Moon, arch, day arc, qibla dial | Drawn in code | They show data. The arch is one rak'a |
| Star badge | Drawn in code | Eight points. Only around surah numbers |

The minaret is square with a lantern on top, as in Algeria.

New icon: draw it as SVG with strokes, no text, filter or mask, save it in `design/icons`, run `make design`. Do not use another icon set, or two styles will mix.

## Components

| Need | Android | iPhone |
|---|---|---|
| Main action | `Widget.Anis.Button.Accent` | `.buttonStyle(.accent)` |
| Night scene | `ui/sky/NightScene` | `NightScene` |
| Moon, moons of a khatma | `ui/sky/MoonView`, `MoonCell` in an `EvenGrid` | `MoonView`, `MoonGrid` |
| Prayers of the day, qibla | `ui/sky/DayArc`, `QiblaDial` | `DayArc`, `QiblaDial` |
| A number with − and +. Holding a button goes on | `ui/StepperView` | `Stepper` |
| One of a few usual values | `Widget.Anis.Chip` | The lengths in `KhatmaForm` |
| Surah and verse | `ui/khatma/VersePicker` | `VersePicker` |
| Choices of one prayer, in a bottom sheet | `ui/prayer/CallSheet` | |
| A page that always fits in its window | `ui/welcome/FittingPage` | |
| Quiet action | `Widget.Anis.Button.Quiet`, `.Text`, `.Danger`, `.Row` | `.buttonStyle(.quiet)`, `.rowStyle()` |
| Field, list, line | `Widget.Anis.Field`, `.List`, `.Line` | `FormField`, `.plainRowStyle()` |
| Number badge | `@drawable/bg_star_badge` | `StarBadge` |
| Two parts, side by side when there is room | `ui/TwoPanes` | `TwoPanes` |
| Widest line or button | `ui/Column`, `ui/ReadableList` | `Room.readable`, `Room.button` |
| Text | `TextAppearance.Anis.*` | `.anisText(.body)` |
| Colour | `@color/anis_primary` | `Color(.anisPrimary)` |

Both apps show the same things in the same order, with the same words, icons and colours. A person who changes phones finds everything again. Each app keeps its platform's own habits: Material dialogs, toasts and Back on Android; sheets, navigation stack and system bars on iPhone. On iPhone, Liquid Glass stays on floating controls and never behind Quran text.

## Tarawih screen

- `prayer-background`, `prayer-text`, nothing else bright. Contrast above 7:1.
- Text in the middle, stop mark, a small cross, the page and the rak'a number in the corners, and one bar. No clock. An everyday prayer has no rak'a number, because nobody counts the ones without a surah.
- **Pages of the mushaf, with a scroll inside a long one.** The pages are those of the mushaf, so a verse has the same place as in the printed book. At a size made for a distance, one page is longer than the screen. It scrolls until its last line, then the next page comes from the left, in 320 ms. There is no movement when the phone asks for less motion. Studies prefer pages to one long scroll ([Sanchez and Wiley, 2009](https://quartz-digitalbrain.pages.dev/To-scroll-or-not-to-scroll.pdf), [a Norwegian study, 2022](https://link.springer.com/article/10.1007/s11145-022-10328-9)), so the scroll never crosses the end of a page.
- **The line being recited stays in the upper third**, with the next ones always visible below it. The people who run teleprompters say that most speakers want it there ([Creative COW](https://creativecow.net/?p=837620)). This is experience, not a study. The text moves by whole lines and rests between two of them, so no line is cut at the top.
- **The bar** under the corners says how much of the rak'a is recited. It is as thick as `space-2`, to be seen from a distance without reading, and uses `prayer-dim` on `prayer-here`, so it is never brighter than the text. A progress bar that knows the length [fills from the leading side](https://developer.apple.com/design/human-interface-guidelines/progress-indicators). Here that is always the right, like a line of the text. It is full where the gold mark is.
- **The next words** are small and quiet at the bottom left of the end of a page, so the voice never waits for the next one. Manuscripts do the same with a [catchword](https://www.nlm.nih.gov/hmd/arabic/glossary.html). There is none where a rak'a ends, because the person stops there.
- **The words being recited** have a band of `prayer-here` behind them, never a colour on their letters. With the voice it covers whole words of the verse, from the first one heard to the last one, because a whole verse behind one word says more than the app knows. With the pace it covers the verse, because the place is only an estimate. Marking the sentence being read helps readers to feel focused, without a measured effect on understanding ([Visible Language](https://journals.uc.edu/index.php/vl/article/download/8818/7090/13184)). With taps, nobody knows the place, so there is no band.
- **One ribbon keeps the place**, as in a paper mushaf. It hangs in the margin beside the line where its verse starts, in `accent-text`, so no letter changes. Touch a verse and press "I stopped here", or simply read on: it follows after 5 seconds on the next verses. It does not follow someone who looks up another surah, because that is how places get lost in other apps: reviewers of [iQuran](https://apps.apple.com/gb/app/id285944183) dislike an app that returns to a page they only looked at, and users of [Quran.com](https://feedback.quran.com/bugs/p/reading-bookmark-bug-for-surah-15) and [Al Quran by Greentech](https://feedback.gtaf.org/board/p/last-read-ayat-not-correct) report a last place that is old or wrong. "Continue" scrolls to the verse itself, not only to its page, which [Quran.com users asked for](https://feedback.quran.com/mobile-app/p/reading-interrupted-due-to-faulty-scroll). The words avoid "علامة الوقف", the name of the pause signs in the text.
- **The reader** follows the voice with the same band, in `verse-here`, after a tap on the microphone at the top. [Tarteel](https://apps.apple.com/us/app/-/id1391009396), the best known app of this kind, also has a microphone in the reader and marks what is being recited. While it listens, the icon is on a full circle, so the state does not depend on a colour alone. Until the first words are found, a line at the bottom says that any verse of the Quran works. A verse far away opens at once, because an animation over hundreds of pages would say nothing. The text rests while the recited line is well inside the screen, then puts it in the upper third.
- Lower half of the screen moves on by a screen, upper half goes back or stops the pace. A swipe to the side turns the whole page. A hint about it belongs to the screen before the prayer, never to this one.
- It works in both orientations. Long lines help: about 13 characters or more on a line ([Atilgan and others, 2020](https://pmc.ncbi.nlm.nih.gov/articles/PMC7720185)).

## Every screen size

A layout follows the room of its window, never the name of the device or how it is held: a tablet can show Anis in a small window, and a phone can unfold ([Apple, layout](https://developer.apple.com/design/human-interface-guidelines/layout), [Android, window size classes](https://developer.android.com/develop/ui/views/layout/use-window-size-classes)). Every function exists in every size. Sizes are in points on iPhone and iPad, in dp on Android.

| Room | What changes | Why |
|---|---|---|
| Width under 600 | One column. Sections at the bottom | Compact width, a phone held upright |
| Width 600 or more | Android: the sections move to the side where the text starts. iPad: the system tab bar | Android asks for [no bottom bar on large screens](https://developer.android.com/develop/ui/views/layout/build-responsive-navigation). Apple prefers a [tab bar on iPad](https://developer.apple.com/design/human-interface-guidelines/tab-bars) |
| Wider than high, and 600 or more | Two parts side by side: the sky and the night, the arc and the times, the text and its size, the rak'at and the last verse. Each scrolls alone. One night fills the window from edge to edge: the first part is in its sky, and the second one is a panel in front of it. A list, a form or an empty screen gets the panel, with its picture in the sky. The main button stays under the second part | [Supporting pane](https://developer.android.com/develop/ui/views/layout/canonical-layouts) |
| Height under 480 | The same from a width of 520. Lower rows, a smaller moon, a town of a fifth of the height, no title on home, and no list beside its detail. The filters take two lines | [Almost every phone on its side is that low](https://developer.android.com/develop/ui/views/layout/use-window-size-classes), and a screen that does not scroll upright [should not scroll on its side](https://developer.android.com/design/ui/mobile/guides/layout-and-content/postures-and-orientation) |
| Width 840 or more, on Android. The regular size on iPad | A list keeps what was opened beside it: khatmas, surahs | [List and detail](https://developer.apple.com/design/human-interface-guidelines/split-views): show one more level when there is room |
| Height under 740 between the bars, on iPhone | The sky of home is only as high as its content, with a smaller moon | The four shortcuts must stay above the tab bar on a phone of the usual size |
| Height 1000 or more, or a wide tablet | Home shows the six times of the day, not only the next one | Room is used for content, not for larger pictures |
| Wide, and not low | The moons of a khatma stand seven in a row beside the night, or ten in a row above it. They grow up to 80, or up to 44 above a night in a window lower than 900, where larger ones would hide its facts. A panel is as high as its rows, and an empty list has no panel. Two short parts meet in the middle of the window | Seen on our own drawings of a tablet: rows of eleven small moons left two thirds of the sky empty (opinion). Android asks to [take advantage of a large screen](https://developer.android.com/docs/quality-guidelines/adaptive-app-quality/tier-2) |
| Largest text sizes | The two parts are always one under the other | A half column would cut the words |

- **Widest line** 672, the readable width of iPadOS. Lists, forms and the reader stop there and stay in the middle. **Widest button** 480. [Android asks for the same](https://developer.android.com/docs/quality-guidelines/adaptive-app-quality/tier-2): no button or field as wide as a tablet.
- **The sky** grows with the window until 176 for the town, then repeats, mirrored, beside itself. It is never stretched. Behind a whole window it is `town-wide`, with the colour `sky-ground` in both themes, so that a light panel does not melt into it. The moons of a khatma fill their side, so there the sky has a town only from a height of 900.
- **The mushaf** shows two facing pages on iPad when each has at least 400 and 14 letters of its size. The odd page is on the right, as in the printed book. The Android reader is one continuous list, so it keeps one column.
- **iPhone Duo.** Half folded, each part of a screen stays on its own side of the fold, and the prayer text stays in one half ([Apple, designing for iPhone Duo](https://developer.apple.com/design/human-interface-guidelines/designing-for-iphone-duo)). Closing the phone keeps what was open.
- **Android foldables** follow the same rule, with the position of the hinge from `androidx.window`. Folded like a book, the two parts of a screen, or a list and its detail from a width of 600, have one side each. Folded like a laptop, the first part is above the hinge and the controls below it. The prayer text stays in the upper half, or in the right one, where its lines start. Android asks to [keep controls and text off the fold](https://developer.android.com/develop/ui/compose/layouts/adaptive/foldables/learn-about-foldables). Forms and lists that scroll through a lying hinge stay as they are, and so do forms in the middle of a book.
- **Keyboard and page turner.** In tarawih mode, down, page down, left and space move on; up, page up and right go back; Escape finishes. In the reader, the left and right arrows turn the pages on iPad, and up, down, page up, page down and space move the text on Android. Android lists show the row under the mouse or the focus.
- **Distance.** A point is larger on a 13-inch iPad (0.19 mm) than on a phone (0.16 mm). So the distance shown before the prayer is a little too short there, never too long.

## Every screen, before it is done

- [ ] Arabic first: reading order, arrows and progress go from right to left
- [ ] Dark, then light, 200% text, small phone. No word is cut in two: `LargeText.stack` (Android) and `RowOrColumn` (iPhone) put a row in a column. `LargeTextTest` checks it on Android
- [ ] Phone on its side, tablet both ways, unfolded and half folded phone. `make android-screens` draws them
- [ ] Touch targets of 48, name for the screen reader
- [ ] Loading, empty, error and long-text states
- [ ] Plain words. The button says what happens: "Create the khatma", not "OK"
