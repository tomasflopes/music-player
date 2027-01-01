# Contributing

Solo project, written so a future feature is "add code in one place".

## Rules

- `:core:*` modules are pure Kotlin: no Android imports. `:app` talks to repositories and use cases, never to DAOs or MediaStore.
- New behaviour is a new implementation of a small interface, not an edit to a `when` over every case.
- Never check a list's id to decide behaviour; add a property to `DynamicListProvider` or `ListTileLook`.
- A new setting gets its own small interface, like `ArtistPhotoSettings` (ADR 0179).
- Facts about a `PlaySource` are a `when` that names every source, never with `else`.
- Every tunable number (skip weights, half-life, exploration ratio, batch sizes) lives in one config object, never inline.
- The listening log (`play_event`, `search_event`) is append-only. Scores, Top 100 and Wrapped are derived and rebuildable from it.
- Room: every schema change has a migration and a migration test. Never `fallbackToDestructiveMigration`.
- The network is used for artist photos, album covers, track numbers and library sync only (ADRs 0028, 0181, 0186, 0130). `INTERNET` and
  `ACCESS_NETWORK_STATE` are the only network permissions; OkHttp and Coil's network fetcher are allowed in `:app`
  only. Every photo or cover request goes through an `OnlinePolicy` (one setting for each); sync runs only on
  "Sync now". Nothing else may use the network.
- Versions live only in `gradle/libs.versions.toml`.
- No comments. Say it with names and tests; put reasons in an ADR. The only exception is one line that stops a change
  that would break something silently.

## Before you push

`./gradlew check` must pass (the pre-push hook runs it, after `scripts/check-private.sh`, ADR 0175). One branch per feature; small commits.

## How to add a feature

Every extension point is a small interface. A new behaviour is a new implementation, one binding line and a test
that extends the interface's contract. The screens and the queue read the Hilt sets and never name a member, so nothing
else changes. A decision behind a new extension point still gets an ADR (see `docs/adr/INDEX.md`).

### Add a dynamic list (Top 100, Discover, Rewind)

- **Interface:** `DynamicListProvider` in `:core:model` (`core/model/.../lists/`): `id`, `title`, `order`,
  `playSource`, `songs()`. Optional: `showWhenEmpty` (false hides the Home card while there are no songs),
  `showsPlaces` (the screen numbers the songs), `windowDays()` (the "Last N days" caption), `helperOrder` (offered
  after quick skips, lower first) and `hold()` (keeps a date-dependent list still while its screen is open).
- **Implement** it in `:core:taste/lists/`, pure Kotlin and without annotations, taking ports in its constructor
  (see `RecentlyAddedProvider`). `playSource` is what plays started from the list are logged as; a new `PlaySource`
  does not compile until each `when` over it answers, among them the name in Now playing (`PlayingFrom` in `:app`).
- **Binding line:** in `ExtensionPointsModule` (`:app`):
  `@Binds @IntoSet abstract fun topHundred(provider: TopHundredProvider): DynamicListProvider`. Core classes carry
  no annotations, so its construction is one `@Provides` in `RepositoryModule` (`:data`), beside
  `recentlyAddedProvider`.
- **Test:** a class extending `DynamicListProviderContract` (`core/taste/src/test/.../lists/`) that implements
  `provider()`; see `RecentlyAddedProviderTest`.
- **Tile:** a list without a `ListTileLook` (`:app`, `ui/home/sections/ListTileLooks.kt`) gets a plain large one. For
  its own look, implement `LargeTileLook` (`position` orders the tiles) or `SmallTileLook` (a small tile before the
  mixes) and bind it `@IntoSet` as `ListTileLook` in `ExtensionPointsModule`.

### Add a search field or tier

- **Interface:** `SearchMatcher` in `:core:search`, one rule per `SearchField`; the tiers are `MatchTier`.
- **New field:** add an entry to `SearchField` (its position is the tie-break order) and put its values in the
  documents `SearchIndex` builds. `FieldMatcher.defaults()` already makes one matcher per entry.
- **New tier or smarter rule:** add a `MatchTier` entry with its rank and return it from a `SearchMatcher`. Read
  ADR 0012 first: the tiers decide what is shown under "See all".
- **Binding line:** `SearchIndex()` in `CoreSearchEngineFactory.build` (`:app`, `ui/search/SearchEngine.kt`)
  becomes `SearchIndex(matchers = FieldMatcher.defaults() + MyMatcher())`. A matcher for a field that already has
  one replaces the default, because the last one listed wins.
- **Test:** add cases to `SearcherTest` (`core/search/src/test/...`). There is no abstract contract test for
  `SearchMatcher` yet; write one if a second custom matcher appears.

### Add a Home section

- **Interface:** `HomeSection` in `:app` (`ui/home/HomeSection.kt`): unique `id`, `order` (lower first) and
  `@Composable Content(onNavigate)`. The dynamic lists are order 10, lanes 15, mixes 20, just added 25,
  playlists 30.
- **Implement** a class with `@Inject constructor()` in `ui/home/sections/`, with its own `@HiltViewModel` (see
  `PlaylistsSection`, `DynamicListsSection`).
- **Binding line:** in `ExtensionPointsModule`:
  `@Binds @IntoSet abstract fun mySection(section: MySection): HomeSection`.
- **Test:** there is no contract test for `HomeSection` (it is a composable). Test its ViewModel the way
  `DynamicListsViewModelTest` does; the Home flow is covered on the emulator by `OnboardingFlowTest`.

### Add a Settings entry

- **Interface:** `SettingsEntry` in `:app` (`ui/settings/SettingsEntry.kt`): `id`, `group`, `order` and
  `@Composable Content(onNavigate)`, drawn below the group's built-in rows (ADRs 0019, 0172). Use `SettingRow` for a row that looks like
  the others.
- **Implement** a class with `@Inject constructor()`; keep its state in its own ViewModel.
- **Binding line:** `@Binds @IntoSet abstract fun myEntry(entry: MyEntry): SettingsEntry` in `ExtensionPointsModule`
  for every build, or in a module under `app/src/debug` for a debug-only entry (see `DebugModule`; `main` must
  not name debug classes).
- **Test:** no contract test exists. `SettingsSectionsTest` and `SettingsViewModelTest` show how entries are grouped and
  ordered (`FakeSettingsEntry`); test your entry's own ViewModel beside it.

### Swap the shuffle strategy

- **Interface:** `ShuffleStrategy` in `:core:taste` (`shuffle/`): `order(items, random)`, which must not change
  `items`, and `orderAfter(preceding, items, random)` for songs that play next. Keep `PlainShuffle` when adding
  another, so both can be compared.
- **Binding line:** `fun shuffleStrategy(): ShuffleStrategy = SmartShuffle(SmartShuffleConfig())` in `PlaybackModule` (`:playback`).
  Change the right-hand side.
- **Test:** a class extending `ShuffleStrategyContract` (`core/taste/src/test/.../shuffle/`) that implements
  `strategy()`; see `PlainShuffleTest`.

### Add an artist image source

- **Interface:** `ArtistImageSource` in `:core:artistimage`: `priority` (unique, lower first), `online`, and
  `find(artist)` returning `Found`, `Miss` or `SkipOnline`. Pure Kotlin, ports in the constructor. Use
  `ArtistImagePriority` for the slots; a source need not catch, one that throws counts as a miss; a source that uses the network must say `online = true` and ask the
  `OnlinePolicy` first.
- **Binding line:** one `@Provides @IntoSet` in `ArtistImageModule` (`:app`).
- **Test:** a class extending `ArtistImageSourceContract` (`core/artistimage/src/test/.../`); see `DeezerSourceTest`.

### Add a playlist suggestion rule

- **Interface:** `SuggestionFilter` in `:core:taste` (`suggest/`): a unique `id` (filters apply in id order),
  `isRelevanceCheck` and `points(candidate, context)`. Points are finite, the same for the same input, and it never
  throws. A relevance check gives no negative points, and none for an empty playlist; a filter that only ranks can
  never make a song appear on its own.
- **Binding line:** one `@Provides @IntoSet` in `SuggestionModule` (`:app`).
- **Test:** a class extending `SuggestionFilterContract`.

### Add a transition technique

- **Interface:** `TransitionTechnique` in `:core:model` (`transition/`): `name`, `priority` (lower asked first; the
  crossfade is last and always answers), `plan(request)` returning null when it does not apply, and `whyNot` for the
  debug tally. Pure: no player, no clock. A technique never looks at another one.
- **Binding line:** one `@Provides @IntoSet` in `PlaybackModule` (`:playback`).
- **Test:** a class extending `TransitionTechniqueContract` (`core/model/src/testFixtures`).

### Add a kind of refill

- **Interface:** `RefillSource` in `:app` (`refill/`): `handles(seed)`, `lowWater` (refill when this many songs that
  were not added by hand are left), `enabled()` (read at each refill) and `batch(signal)`, which does its work on
  `Dispatchers.Default`.
- **Binding line:** one `@Provides @IntoSet` in `RefillModule` (`:app`).
- **Test:** there is no contract test; follow `SoloRefillSourceTest`.
- **New seed:** add it to `RefillSeed` (`:core:model`), then to `PlaybackCommands` and `QueueCodec` (`:playback`),
  which send and store it (ADR 0178).

### Add a Stats card or a story page

- **Interface:** `WrappedCard` (`:app`, `ui/stats/`) or `StoryPage` (`ui/story/`): unique `id`, `order` (lower
  first), `hasContent(data)` (false leaves it out) and `Content`. A story page draws behind the system bars and
  keeps to `safe`; `onLight` says its top is light.
- **Binding line:** one `@Binds @IntoSet` in `StatsModule` or `StoryModule`.
- **Test:** `WrappedCardsTest`, `StoryRulesTest`.

### Change the schema

- **Interface:** Room's `Migration`.
- **Binding line:** the entry you add to `Migrations.ALL` (`:data`, `data/db/Migrations.kt`).
- **Test:** a `migrateNToN+1` case in `MusicDatabaseMigrationTest` (`data/src/androidTest`), run with
  `./gradlew deviceCheck` (ADR 0009).

Steps:

1. Change the entities and bump `version` in `MusicDatabase`.
2. Add `Migration(n, n + 1)` to `Migrations.ALL` (hand-written SQL; never destructive).
3. Build once and commit the new `data/schemas/.../<n + 1>.json`.
4. In the test, insert a `play_event` row at version n, run the migration and find the row afterwards.
