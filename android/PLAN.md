# Cosmica on Google Play: port plan (2026-12-04)

Why: Play has earned $5.08 lifetime across the portfolio; Cosmica alone makes ~$700/month on iOS.

## Approach
**Native Kotlin + Jetpack Compose twin** (the playbook default for a rich SwiftUI app; same as S-Tier Eats and
Critter Conga). Lives in this repo under `android/` on branch `android` (worktree `~/cosmica-android`), so the
Swift and Kotlin sources sit side by side and one script can diff the economy.

- Package / applicationId: **`com.compofelice.cosmica`** (permanent after the first upload).
- minSdk 26, target/compile 36, AGP 8.13, Kotlin 2.2, Play Billing 8.3, AdMob 25.5 + UMP 3.2 (Critter Conga's stack).
- Builds run in GitHub Actions only (Windows Gradle is EDR-blocked): `.github/workflows/android.yml` builds a signed
  AAB, attaches it to a GitHub Release `android-build-N`, then uploads keyless (Workload Identity) to Play internal.

## v1 scope (Play 1.0)
In: the whole idle loop and every prestige layer, because they are the game:
- Tap, 16 generators, upgrades, specializations, tiers, offline earnings + welcome back.
- Big Bang + Cosmic Tree, Absolute, True Cosmos, Multiverse collapse (Void Sparks, Void Wonders), Omniverse
  (Echoes, dilation past 1.8e308), Rifts, Wonders, Achievements, daily reward, Cosmic Events, Weekly Challenge,
  Seasonal Trails (Binary Stars runs Jan 15 - Feb 14 on both platforms).
- Automation (auto-buy, auto Big Bang, auto tree) with the 4h rewarded-ad trial and the trial-end offer.
- Shop with all 17 iOS products (Play IDs = iOS suffix, snake_case), restore, premium-offer logic.
- AdMob banner / interstitial (manual Big Bang only, 3-min floor) / rewarded, UMP consent, G rating.
- Local save (JSON, same keys as iOS) + Android Auto Backup. Play In-App Review at the iOS happy moments.

Out of v1 (later, if Play earns): widgets, Play Games leaderboards + cloud save (iCloud saves can't cross over
anyway), notifications, cross-promo shelf, Black Friday labels, alternate icons, dev tools.

## Economy in step
Swift stays the source of truth (it is live; no refactor of iOS). Kotlin keeps the content tables line-for-line,
and `scripts/economy_parity.py` extracts the numbers from both and fails CI on any drift. The Kotlin unit tests
are ports of `CosmicaTests` with the same expected values.

## Store side
Anthony: create the Play app, grant the publisher SA, do the first internal release by hand (click list in
`android/PLAY_CONSOLE_CLICKLIST.md`). Products, listing text, Data Safety answers are drafted in `android/play/`.
Closed test needs 12+ testers for 14 days before production (paid tester service only with his OK on the amount).
