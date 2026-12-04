# Cosmica on Google Play: what only Anthony can click (2026-12-04)

Package **`com.compofelice.cosmica`** (permanent once uploaded). Newest signed AAB: GitHub release
`android-build-N` on https://github.com/Compo-CF/cosmica/releases (highest N), file `cosmica-<version>-<code>.aab`
(the matching `.apk` installs straight onto a phone for a quick look). Upload key SHA-256 starts `44:91:7F:A0`.

## 0. One command first (lets the cosmica repo's CI upload to Play without keys)
Run in a terminal (same command the store-ops README uses for every Play repo):
```
gcloud iam service-accounts add-iam-policy-binding play-publisher@restaurantsfeed.iam.gserviceaccount.com --project=restaurantsfeed --role=roles/iam.workloadIdentityUser --member="principalSet://iam.googleapis.com/projects/896206213654/locations/global/workloadIdentityPools/github/attribute.repository/Compo-CF/cosmica"
```
(Or tell the Cosmica Android session "yes, add the binding" and it runs it.)

## A. Create the app + first upload (about 15 min, Console only: no API for these)
1. play.google.com/console > **Create app**: name `Cosmica: Idle Universe`, language English (US), **Game**,
   **Free**, tick the two declarations > Create app.
2. **Users and permissions** > Invite new users > `play-publisher@restaurantsfeed.iam.gserviceaccount.com` >
   App permissions > add Cosmica > tick **View app information**, **Release apps to testing tracks**,
   **Manage testing tracks and edit tester lists**, **Manage store presence**, **Release to production** > Invite.
3. **Test and release > Testing > Internal testing** > Create new release > accept **Play App Signing**
   (Google-generated key) > upload the newest `.aab` > Next > **Save and publish**. Testers tab: create an email
   list with your own Gmail, copy the opt-in link, accept it on your phone, install from Play.
4. Tell the Cosmica Android session "Play app exists". Claude then pushes the listing, the 17 products and every
   later build by API (section C).

## B. App content (Monitor and improve > Policy and programs > App content)
All answers, read from the code, are in `android/play/DATA_SAFETY.md`. Short version:
privacy policy `https://compo-cf.github.io/cosmica/privacy/` · App access: no special access · Ads: **Yes** ·
Content rating: Game, No to everything, digital purchases Yes (expect Everyone / PEGI 3) · Target audience:
**13-15, 16-17, 18+** only, appeals to children **No** · Data safety: collects Yes (AdMob only: device IDs,
app interactions, diagnostics, approximate location; shared with Google for ads), encrypted Yes, deletion No ·
Advertising ID: **Yes** (advertising) · Government/financial/health/news: No.
**Store settings:** category **Game > Simulation**, tags Idle, Space, Simulation, Casual (+1), email
`hello@afterhoursdevstudio.com`, website **`https://apps.compofelice.com/`** exactly (AdMob reads app-ads.txt
there; `listing.py` sets it too).

## C. Claude does these once A is done (CI, keyless)
- `gh workflow run play-setup.yml -R Compo-CF/cosmica --ref android -f step=listing`: title, short + full
  description (`android/play/listing_en-US.json`), icon, feature graphic, 8 phone screenshots, website.
- `gh workflow run play-setup.yml -R Compo-CF/cosmica --ref android -f step=products`: the 17 one-time products
  (`android/play/products.json`, ids = iOS suffix in snake_case, USD = iOS prices, other regions converted by
  Google). Needs step A3 done first (Play refuses products before a build with the billing permission).
- Later builds: bump `versionCode` in `android/app/build.gradle.kts`, then
  `gh workflow run android.yml -R Compo-CF/cosmica --ref android -f play_track=internal`, or push a tag
  `android-v<version>`.

## D. Android AdMob (5 min, apps.admob.com)
Apps > Add app > **Android** > "Is the app listed on a supported app store?" **No** (until production) > name
`Cosmica Android` > Add. Ad units: **Banner** `Cosmica Android Banner`, **Interstitial** `Cosmica Android
Interstitial`, **Rewarded** `Cosmica Android Rewarded` (defaults). Send Claude the App ID (`~`) and the 3 unit
IDs (`/`); they go in `android/gradle.properties` (not secret). Privacy & messaging > the GDPR message >
add **Cosmica Android** > Publish. Until then release builds use Google's test units (no revenue, no risk).
After production: link the AdMob app to the Play listing.

## E. Closed test, the gate to production (personal account: >= 12 opted-in testers, 14 straight days)
1. Testing > **Closed testing** > Alpha (or Create track) > Testers: **Email list** `Cosmica testers` (its own
   list, not a Google Group) > add 15+ addresses.
2. First closed release **by hand**: "Add from library" (the internal AAB is fine) > Send for review. Opt-in
   link: `https://play.google.com/apps/testing/com.compofelice.cosmica`.
3. Testers: real people, and optionally a paid service (PrimeTestLab was used for Loop & Bloom; it supplies a
   CSV). **Paid = your call on the amount.** Disclose it in the production-access application.
4. After 14 days with 12+ opted in: Dashboard > **Apply for production**, then production release by hand
   (first release on a track can't go by API; set Countries/regions first).
