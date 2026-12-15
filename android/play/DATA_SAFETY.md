# Cosmica (Android) — Data Safety + App content answers

Read out of the code on branch `android` (2026-12-04). Re-check before promoting any build that adds an SDK
or permission. Play Console > Monitor and improve > Policy and programs > **App content**.

## What the app contains
- Manifest permissions: `INTERNET`, `VIBRATE` (+ `AD_ID`, `ACCESS_NETWORK_STATE` merged in by Google Mobile Ads,
  `com.android.vending.BILLING` merged in by Play Billing). No location, contacts, camera, mic, storage, accounts.
- SDKs: Google Mobile Ads 25.5 (banner, interstitial, rewarded), Google UMP 3.2 (consent), Play Billing 8.3,
  Play In-App Review. **No analytics, no crash reporting, no Firebase, no backend, no sign-in.**
- The save game is a JSON file in the app's private storage, backed up by Android Auto Backup to the user's own
  Google account (Google-managed, not sent to us).

## Data safety form
**Does your app collect or share any of the required user data types?** Yes (because of AdMob).
**Is all of the user data collected by your app encrypted in transit?** Yes (AdMob uses HTTPS).
**Do you provide a way for users to request that their data is deleted?** No (we hold no user data; there is
no account). Optional deletion URL: leave empty.

| Data type | Collected | Shared | Optional? | Purposes | Why |
|---|---|---|---|---|---|
| Device or other IDs (advertising ID, app set ID) | Yes | Yes | No (required for ads) | Advertising or marketing; Fraud prevention, security, and compliance | Google Mobile Ads SDK |
| App interactions (ad views/clicks) | Yes | Yes | No | Advertising or marketing; Analytics | Google Mobile Ads SDK |
| Diagnostics (crash logs, performance) | Yes | Yes | No | Analytics; Fraud prevention | Google Mobile Ads SDK |
| Approximate location (from IP) | Yes | Yes | No | Advertising or marketing; Fraud prevention | Google Mobile Ads SDK infers it from IP |
| Purchase history | No | — | — | — | Play Billing handles payment; the app keeps no purchase records off-device |
| Everything else (personal info, financial info, messages, photos, contacts, files, calendar, health, web history, precise location) | No | — | — | — | — |

Processed ephemerally? No for the ad data. Collected data is not sold for any other purpose.

## Other App content sections
- **Privacy policy:** `https://afterhoursdevstudio.com/cosmica/privacy/` (one page for both platforms; the old
  compo-cf.github.io URL in the Console redirects there). Android section `#android` added 2026-12-15 (PrimeTestLab
  M-03): Auto Backup save, Play Billing, AdMob ad ID / approx location / interactions / diagnostics, UMP consent,
  In-App Review, Shop counts never uploaded on Android. Re-checked against the table above 2026-12-15: matches.
  Source snapshot: `~/app-promo/brand/app_pages/cosmica/privacy.html` -> `build_app_pages.py`.
- **Ads:** Yes, the app contains ads.
- **App access:** All functionality is available without special access.
- **Content rating (IARC questionnaire):** Category *Game*. No violence, no sexuality, no language, no
  controlled substances, no gambling (no real-money or simulated gambling; shard packs are fixed items, no loot
  boxes), no user-generated content, no user interaction/chat, no location sharing. **In-app purchases: yes.**
  Expected: Everyone / PEGI 3 / USK 0.
- **Target audience and content:** 13+ age groups only (13-15, 16-17, 18+). Do NOT tick under-13: the app
  runs personalised ads after consent, and AdMob requests are not child-directed. "Could the app appeal to
  children?" — No.
- **News app:** No. **COVID-19 tracing:** No. **Data safety:** as above. **Government app:** No.
- **Financial features:** None. **Health:** None.
- **Advertising ID:** Yes, the app uses the advertising ID — for Advertising or marketing (AdMob). The `AD_ID`
  permission is merged by the Ads SDK.
