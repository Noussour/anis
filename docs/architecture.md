# Architecture

Two native apps share data, not code. `shared/` holds every rule that both apps must agree on, with test cases that both run.

## Context

```mermaid
flowchart LR
  person(["Person praying or reading"])
  anis["Anis on the phone"]
  complex["King Fahd Complex<br/>Warsh text and font"]
  dev["Developer's computer"]
  person --> anis
  complex -- "download, checked by SHA-256, at build time only" --> dev
  dev -- "app with everything inside" --> anis
```

There is no server. The phone never needs the internet.

## Parts

```mermaid
flowchart TB
  subgraph shared["shared/"]
    sql["db/ : SQL schemas"]
    fixtures["fixtures/ : test cases"]
    reference["reference/ : rules in Python"]
    design["design/ : tokens, SVG, fonts"]
    quran["quran/ : manifest and digest"]
  end
  subgraph android["android/ : Java, XML views"]
    aui["ui"] --> adomain["domain"]
    aui --> adata["data"]
    adata --> adomain
  end
  subgraph ios["ios/ : Swift, SwiftUI"]
    app["Anis app target"] --> core["AnisCore package<br/>Domain, Data"]
  end
  reference --> fixtures
  sql --> adata
  sql --> core
  quran --> adata
  quran --> core
  fixtures -. tests .-> adomain
  fixtures -. tests .-> core
  design --> aui
  design --> app
```

| Layer | Android | iPhone | May use |
|---|---|---|---|
| Screens | `ui/<feature>/` | `ios/Anis/Features/` | Domain, data |
| Data | `data/` | `AnisCore/Sources/Data` | Domain, SQLite |
| Domain | `domain/` | `AnisCore/Sources/Domain` | Nothing from the platform |

Domain code imports no `android.*`, UIKit or SwiftUI. That is what lets the same cases run on a plain JVM and on a Mac in seconds.

## What reaches the phone, and how

| Source | Android | iPhone |
|---|---|---|
| `shared/build/quran.db`, `warsh.ttf`, `qaloon.ttf`, `quran/manifest.json` | Copied to assets by the `SharedAssets` Gradle task | Resources of the Xcode project |
| `shared/db/user/*.sql` | Same task | Symbolic link in `AnisCore` |
| `shared/spec/prayer.json`, `cities.json`, `world.tsv` | Same task | Symbolic links in `AnisCore` |
| `shared/adhan/manifest.json`, and the recordings that `make adhan` prepares | Same task, and the `adhanSounds` task for the sounds, which are resources | Symbolic link in `AnisCore`, and resources of the Xcode project |
| Tokens, icons, illustrations | Generated XML in `res/` | Generated Swift and asset catalog |
| `shared/fixtures/` | Test system property `anis.shared` | Path from the test file |

`make design` writes the generated design files. They are committed, so both IDEs build without extra tools. `make check` fails when they are stale.

The texts of the interface stay in each app, in `strings.xml` and `Localizable.xcstrings`. [`shared/spec/wording.json`](../shared/spec/wording.json) says which strings match, and `make check` fails when two of them differ or when a new string is in neither list.

## Two databases

- **`quran.db`** is read-only and rebuilt from the pinned source. Android copies it out of the assets at first start, the iPhone reads it inside the app. Both check its text digest before showing a verse.
- **`user.db`** holds the person's data. It is created and upgraded by the numbered files in `shared/db/user/`.

They are separate so that an update of the text can never touch user data. Details in [data.md](data.md).

## Rules that keep it simple

1. A rule used by both apps starts in `shared/reference`, becomes a fixture, then is written in Java and Swift.
2. SQL lives only in the data layer. Screens call a method and get model objects.
3. The interface never decides who may do something. The repository checks the role, the interface only hides the button.
4. One screen has one state object or one activity. No event bus, no dependency framework.
5. Add a module, a library or an interface only when a second real use exists.

## Why it is like this

The reasons and the rejected options are in [decisions/](decisions/).
