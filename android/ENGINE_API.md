# Cosmica engine (Kotlin) — API for the Compose UI

A port of the iOS engine (`Cosmica/` on branch `android`). It contains the math, state, save and orchestration code, with no Android imports. Compose screens read `engine.state` and call engine methods. They re-read state whenever `engine.version` ticks.

## Package layout (`com.compofelice.cosmica.game`)

| Package | Files | What it holds |
|---|---|---|
| `game` | `Big.kt`, `GameClock.kt`, `Formatter.kt`, `Progress.kt` | `Big` number type plus `BigSerializer`. `GameClock.now()` and the time helpers `secondsBetween`, `secondsToMs`, `epochSeconds`, `epochMs`, `swiftRounded`. `Formatter.short/count/multiplier/duration`. `Progress.logProgress` (the bar math from iOS `BigBangView.logProgress`). |
| `game.model` | `GameState`, `Generator` (+`Upgrade`), `GeneratorSpecialization`, `Tier`, `Rgb`, `Achievement`, `CosmicWonder`, `VoidWonder`, `CosmicEvent`, `DailyReward`, `WeeklyChallenge`, `SeasonalTrail`, `OrbSkin` | The save. Catalogs and rules that read the save. |
| `game.content` | `GameContent`, `CosmicTree` | Generator/upgrade tables and the Stellar Map, kept line-for-line with Swift. |
| `game.engine` | `GameEngine`, `GameSession`, `EngineHooks`, `AutomationManager`, `CostCurve`, `OfflineAccrual`, `PrestigeCalculator`, `CosmosCalculator`, `MultiverseCalculator`, `Omniverse` (`Dilation`, `OmniverseCalculator`, `OmniverseTree`), `Rifts` (`RiftCatalog`) | Mutations, the economy formulas, and the app lifecycle. |
| `game.services` | `Persistence`, `KeyValueStore` (+`InMemoryKeyValueStore`), `ReviewPrompter`, `TrialEndOffer`, `ShopStats`, `LeaderboardScores`, `DemoState` | The pure parts of the iOS services. Storage goes through `KeyValueStore`, so the app can back it with SharedPreferences or DataStore. |

The economy parity script requires each economy table to live in a Kotlin file with the same base name as its Swift file. Keep it that way when editing.

### Conventions
- **Numbers.** `Big` holds every large value. Build one with the top-level factories `Big(1e6)`, `Big(12)`, `Big(5L)` or `Big(mantissa = 2.5, exponent = 1234.0)`. Constants are `Big.ZERO`, `Big.ONE` and `Big.MAX`. Arithmetic and comparison work with `Double`, `Int` or `Long` on either side. When the plain number is on the left (`2.0 * big`), import `com.compofelice.cosmica.game.*`. Convert with `.double`, which clamps to the Double range; get the size with `.log10Value`. Display with `Formatter.short(big)`.
- **Time.** In memory, every date is a `Long` of epoch milliseconds. Durations are `Double` seconds, as in Swift. On disk, dates are epoch seconds stored as a JSON Double, the same format iOS uses.
- **Save JSON.** It uses the same keys as iOS `GameState`, so an iOS save decodes on Android and the reverse. Decoding is lenient: unknown keys are ignored. `GameState.fromJson` runs `migrate()` afterwards, which fills keys missing from older saves. A `Big` is written as a JSON number while |exponent| < 300, and as a string such as `"2.5e1234"` above that. Whole numbers have no `.0`, which matches Swift's `JSONEncoder`.
- **Mutability.** `GameState` is a mutable class, whereas Swift's is a struct. To get a snapshot or an independent copy, call `state.deepCopy()`.

## Construct, load, save, tick

```kotlin
val persistence = Persistence(context.filesDir)            // file "cosmica.save.json", atomic writes
val engine = GameEngine(persistence.load(), persistence)   // load() returns a fresh GameState if none or corrupt
engine.hooks = myHooks                                     // sounds, haptics, review prompt, analytics
engine.applyEntitlements(removeAds, automationCore, doubler, supporter, premium)  // from Play Billing
val session = GameSession(engine)
session.launch()                    // pays the offline absence (-> session.offlineSummary), starts the engine

// Lifecycle (ProcessLifecycleOwner / Activity):
session.onForeground()              // warm resume: pays the time away, restarts the tick
session.onInactive()                // saves
session.onBackground()              // stamps lastSeen, saves, stops

// Tick: run in a lifecycle-scoped coroutine (10 Hz, calls engine.tickFromClock()).
lifecycleScope.launch { repeatOnLifecycle(STARTED) { session.runTickLoop() } }
```

- `GameEngine(state, persistence: Persistence?, clock: () -> Long = { GameClock.now() })`. Pass `null` for persistence in tests and previews. Tests can inject `clock`; `GameClock.nowProvider` is also settable.
- `engine.tick(dtSeconds, now)` advances by an explicit step. `engine.tickFromClock()` steps by the wall-clock time since the last tick and does nothing while the engine is stopped. Use `start()` and `stop()` to toggle `running`.
- `engine.save()` writes through `Persistence`. If the write throws, the engine calls `hooks.onSaveFailed(e)` and does not rethrow. Before the offline payout (`offlinePending`), a save never moves `lastSeen`; this is the v4.0.2 fix.
- For a cloud save, use `session.adoptIfAhead(remote) { e -> e.applyEntitlements(...) }`. It replaces the state, re-applies entitlements and pays the remote save's absence.
- The welcome-back sheet reads `session.offlineSummary`, a `StateFlow<OfflineAccrual.Result?>`. Show it while `session.shouldShowOfflineSummary` is true and close it with `session.dismissOfflineSummary()`. The 2x-by-ad offer and the catch-up offer call `engine.offlineCatchUpAmount(engine.adCatchUpCap)` and `engine.applyOfflineCatchUp(cap)`.

## Observing changes: `engine.version`

`engine.version: StateFlow<Long>` goes up after every mutation, every tick, and every assignment to `engine.state`. For example:

```kotlin
val v by engine.version.collectAsStateWithLifecycle()
// read engine.state.* / engine.availableShards etc. inside composables keyed on v
```

If you mutate `engine.state` directly, for example from a dev tool, call `engine.notifyChanged()` afterwards. The 10 Hz tick already triggers recomposition about 10 times a second.

UI flags that iOS publishes are plain `var`s on the engine and update together with `version`: `showAbsoluteCelebration`, `showOmniverseDoor`, `completedRiftId`, `recentAchievementUnlocks`. Clear each with its call: `acknowledgeAscension()`, `acknowledgeOmniverseDoor()`, `acknowledgeRiftCompletion()`, `clearRecentAchievementUnlocks()`.

## EngineHooks

```kotlin
interface EngineHooks {   // every method has a default no-op body
    fun onBigBang(shards: Big, auto: Boolean)
    fun onTrueCosmos(fragments: Big, auto: Boolean)
    fun onMultiverseCollapse(sparks: Big, auto: Boolean)
    fun onOmniverseCollapse(echoes: Big)
    fun onAbsoluteAscension()
    fun onOmniverseDoorOpened()
    fun onRiftTierCompleted(riftId: String, tier: Int)
    fun onAchievementsUnlocked(achievements: List<Achievement>)
    fun onCosmicEventStarted(event: CosmicEvent)
    fun onChallengeCompleted()
    fun onSaveFailed(error: Throwable)
}
```

These replace the iOS side effects (SoundManager, Haptics, the Game Center submit, and `ReviewPrompter` calls inside views). The default is `NoEngineHooks`. To run the review prompt, have the hook call `ReviewPrompter(store, shopStats, clock) { launchPlayInAppReview() }.maybePrompt(reason, engine.state)`.

## Entitlements (non-consumables)

`engine.applyEntitlements(removeAds, automationCore, doubler, supporter, premium)`. Call it after Play Billing restores purchases, after each purchase, and after adopting a cloud save. It is idempotent. If the Doubler changes, the engine saves. To work out the flags from owned products, use `store.Entitlements.grant(ProductId)`, which covers the bundles. Read them back with `engine.removeAdsOwned`, `engine.automationCoreOwned`, `engine.state.doublerOwned`, `engine.supporterOwned` and `engine.premiumOwned`.

## Consumable grants

Call `engine.grantConsumable(productId: String, quantity = 1): Boolean` with the Play id (`ProductId.id`) once the purchase is acknowledged. It returns `false` for an unknown id.

| Play id | Grant |
|---|---|
| `boost_2x_24hr` | `grantPaidBoost(24h)`, the separate 3x timer that stacks with the ad boost |
| `offline_7day` | `grantOfflineCatchUp()`, which pays up to the 7-day cap |
| `shards_pack_small` / `_large` / `_huge` | `grantShardPack(GameEngine.smallShardPack / largeShardPack / hugeShardPack)` |
| `timewarp_8h` / `timewarp_24h` | `grantTimeWarp(8.0 / 24.0)` |
| `tip_small` / `tip_medium` / `tip_large` | Nothing; returns true |

The individual calls are also public. For Shop card labels, use `engine.shardPackAmount(base, multiple)` and `engine.shardPackTarget(amount)`, `engine.timeWarpAmount(hours)`, and `engine.offlineCatchUpAmount(engine.iapCatchUpCap)`.

Rewarded ads call these:
- `engine.grantAdBoost()`, banked up to 8 h. Disable the button while `engine.adBoostFull()` is true.
- `engine.claimDaily(multiplier = 2.0)` for the doubled daily reward.
- `engine.applyOfflineCatchUp(engine.adCatchUpCap)`.
- `engine.automation.grantTrial(hours)`.
- `engine.claimFreeWarp()` and `engine.freeWarpAvailable()` handle the free warp, which needs no ad.

## Swift UI screen → Kotlin names

Most names are the same as in Swift. The table lists every engine and catalog name each screen uses and marks the ones that differ.

| iOS screen | Kotlin calls |
|---|---|
| **RootView** | `engine.showAbsoluteCelebration` / `acknowledgeAscension()`, `showOmniverseDoor` / `acknowledgeOmniverseDoor()`, `dailyRewardAvailable`, `challengeClaimable`, `offlineCatchUpAmount(adCatchUpCap)`, `applyOfflineCatchUp(cap)`, `state.automationTrialExpiresAt` (Long?). The trial-end sheet uses `TrialEndOffer.shouldShow(...)`, `lastOfferedExpiry(store)`, `lastShownAt(store)` and `recordShown(forExpiry, at, store)`; these take a `KeyValueStore` where iOS used `UserDefaults`. The welcome-back sheet uses `session.offlineSummary`. |
| **ObservatoryView** | `engine.manualTap()`, `state.generators`, `state.currentTier` (`Tier`: `.color`, `.title`), `state.boostMultiplier`, `state.adBoostExpiresAt`, `state.activeEvent` and `activeEventExpiresAt`, `state.totalGeneratorsBought`, `boostLabel(duration)`, `grantAdBoost()`, `OrbSkin.resolve(picked, legacyGolden, state, supporter, premium)`, `OrbSkin.storageKey` and `legacyGoldenKey`. Generator rows use `engine.buy(id, amount)`, `buyMaxAffordable(id)`, `gen.nextCost`, `gen.bulkCost(n)`, `gen.maxAffordable(budget)` and `engine.setAutoBuy(id, enabled)`. |
| **GeneratorDetailSheet** | `engine.specialize(generatorId, specId)`, `engine.canSpecialize(id)`, `GeneratorSpecCatalog.specs`, `GeneratorSpecCatalog.ownershipRequirement` |
| **UpgradesView** | `engine.buyUpgrade(id)`, `state.upgrades`, `state.generators`, `state.stardust` |
| **BigBangView** | `engine.availableShards`, `canPrestige`, `bigBang()`, `bigBangUnlockAt`, `kindlingActive`, `availableFragments` / `availableSparks` / `availableEchoes`, `canTrueCosmos` / `canCollapseMultiverse` / `canCollapseOmniverse`, `multiverseUnlocked` / `omniverseUnlocked`, `setAutoBigBangEnabled`, `setAutoBigBangThreshold(Big)`, `setAutoBigBangHoldForAbsolute`, `engine.automation.isActive`, `state.lastAutoBangAt`, `state.achievementMultiplier`, `echoMultiplier`, `voidSparkMultiplier`, `realityFragmentMultiplier`. Other names it uses: `PrestigeCalculator.nextShardThreshold`, `progressToNextShard` and `kindlingCap`; `CosmosCalculator.firstCosmosThreshold`; `Tier.entries` (Swift `allCases`). `BigBangView.logProgress` → `Progress.logProgress(value, from, to)`. |
| **TrueCosmosView** | `engine.availableFragments`, `canTrueCosmos`, `trueCosmos()`, `cosmosGoal`, `cosmosGoalMet`, `state.cosmosBestSoFar`, `state.voidShardCarryFraction`, `CosmosCalculator.nextFragmentThreshold` and `progressToNextFragment`, `MultiverseCalculator.cosmosRequired` |
| **AbsoluteAscensionView** | `engine.acknowledgeAscension()`, `Tier.absolute` |
| **MultiverseView** | `engine.availableSparks`, `canCollapseMultiverse`, `multiverseCollapse()`, `multiverseUnlocked`, `voidWonderCost(id)`, `buildVoidWonder(id)`, `state.voidFragmentMultiplier` and `voidSparkMultiplier`. `MultiverseCalculator.nextSparkThreshold`, `progressToNextSpark`, `stardustPerSpark`, `firstFragments`, `cosmosRequired`. `VoidWonderCatalog.all` |
| **OmniverseView / OmniverseDoorView** | `engine.availableEchoes`, `canCollapseOmniverse`, `omniverseCollapse()`, `omniverseNodeCost(id)`, `buyOmniverseNode(id)`, `riftsUnlocked`, `activeRift`, `state.dilationStrength`, `state.omniverseLevel(id)`, `state.omniverseBestSoFar`, `OmniverseCalculator.progressToNextEcho(bestRun)`, `OmniverseTree.all`, `acknowledgeOmniverseDoor()` |
| **RiftsView** | `RiftCatalog.all`, `rift(id)` and `maxTier`. `engine.riftGoalLog(id)` (Swift `riftGoalLog(for:)`), `enterRift(id)`, `leaveRift()`, `activeRift`, `completedRiftId` / `acknowledgeRiftCompletion()`, `state.riftTier(id)`, `state.riftGoalLog` |
| **CosmicTreeView** | `CosmicTree.skills`, `engine.cosmicSkillLevel(id)`, `cosmicSkillCost(id)` (Big?), `buyCosmicSkill(id)`, `state.shardMultiplier` |
| **WondersView** | `WondersCatalog.all`, `engine.wonderCost(id)` (Big?, null once maxed), `buildWonder(id)`, `state.wonderLevel(id)` |
| **AchievementsView** | `AchievementCatalog.all` and `multiplier`, `state.unlockedAchievementIds`, `achievement.goal.progress(state)`. Toasts come from `engine.recentAchievementUnlocks` or `hooks.onAchievementsUnlocked`. |
| **DailyRewardView** | `engine.dailyRewardAvailable`, `previewDailyReward()`, `claimDaily(multiplier)` |
| **WeeklyChallengeCard** | `engine.challenge` (`WeeklyChallenge?`: `.kind`, `.target`, `.goalAmount`, `progress`, `doneAmount`), `challengeClaimable`, `challengeRewardShards`, `claimChallenge()`, `WeeklyChallenge.weekEnd(week)` (epoch ms) |
| **SeasonalTrailSheet** | `engine.trailEvent`, `trailClaimable(step)`, `claimTrail(step)`, `trailRewardShards`. Also `SeasonalTrails.featured(now)`, `goalAmount`, `doneAmount`, `progress`, `isMet`, `isClaimed`, `claimedCount`, `title`, `previewTitle`. `TrailStep` entries are lower-case, as in Swift (`TrailStep.taps`). |
| **ShopView / BoostNudgeSheet** | `engine.boostLabel(duration)`, `grantAdBoost()`, `adBoostFull()`, `grantPaidBoost()`, `state.boostMultiplier`, `applyTimeWarp(hours)`, `timeWarpAmount(hours)`, `claimFreeWarp()` and `freeWarpAvailable()`, `shardPackAmount(...)` and `shardPackTarget(amount)`, `grantShards(amount)`, `iapCatchUpCap`, `adCatchUpCap`, `offlineCatchUpAmount(cap)`, `applyOfflineCatchUp(cap)`, `state.lastAwaySeconds` and `lastAwayPaidSeconds`. Also `engine.automation.trialActive`, `trialRemaining` and `grantTrial(hours)`. Products and offers come from `store.Offers` (`premiumOffer`, `missingSetPieces`, `deluxeUnlockedBy`, `showsStandaloneRemoveAds`). `ShopStats.shared` is a `ShopStats(store)` instance the app owns; `ShopStats.key(productId)`. |
| **TrialEndOfferSheet** | `engine.automation.grantTrial(hours)`, `TrialEndOffer.*` |
| **SettingsView** | `engine.automation.isActive`, `trialActive` and `trialRemaining`, `setAutoBuyCosmicTree`, `state.autoBuyCosmicTreeEnabled`, `engine.save()`. The stats panel reads `state.*` (`stardust`, `stardustPerSecond`, `totalTaps`, `prestigeCount`, `multiverseCount`, ...). `OrbSkin.entries` (Swift `allCases`) and `isUnlocked(state, supporter, premium)`. `ShopStats.enabled` (an instance property; iOS `ShopStats.enabledKey`). |
| **DeveloperRestoreView** | `engine.state = ...` then `engine.save()`. `DemoState.state()` gives the screenshot save (iOS `DemoMode.state()`). |
| **Leaderboards (iOS GameCenter)** | `LeaderboardScores.scores(state)` gives the leaderboard id → score map. `clampedScore(Double)` |
| **Onboarding, Splash, Privacy, Terms, TipReminder, WhatsNew, StudioShelf, BannerAdView** | No engine calls |

Not ported: widgets and the widget snapshot, CloudKit, Game Center, StoreKit (`IAPManager`), AdMob, sound and haptics, DemoMode UI, DevTools, BlackFriday (`StoreKit` price labels), `ShopStats` upload, and `StudioGame`.
