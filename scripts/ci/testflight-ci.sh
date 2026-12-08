#!/usr/bin/env bash
# v4.0 — TestFlight from a GitHub macOS runner (.github/workflows/ios-release.yml), manual signing:
# the shared Apple Distribution cert (temp keychain, set up by the workflow) + the two API-made
# App Store profiles "Cosmica AppStore CI" / "Cosmica Widget AppStore CI"
# (scripts/ci/ios_signing_setup.py). The Mac keeps using scripts/testflight.sh (automatic signing).
# Build number = git commit count (same rule as testflight.sh). Env: ASC_KEY_ID, ASC_ISSUER_ID,
# ASC_KEY_PATH. Pass --no-upload to stop after a signed export.
set -euo pipefail
cd "$(dirname "$0")/../.."
UPLOAD=1; [ "${1:-}" = "--no-upload" ] && UPLOAD=0
TEAM_ID="7H5T5AR2X5"
APP_PROFILE="Cosmica AppStore CI"
WIDGET_PROFILE="Cosmica Widget AppStore CI"
BUILD_DIR="build"; ARCHIVE="$BUILD_DIR/Cosmica.xcarchive"; EXPORT_DIR="$BUILD_DIR/export"
mkdir -p "$BUILD_DIR"

command -v xcodegen >/dev/null || brew install xcodegen
xcodegen generate
BUILD_NUMBER="$(git rev-list --count HEAD)"
VERSION="$(grep -E '^ *MARKETING_VERSION:' project.yml | head -1 | sed -E 's/.*"([^"]+)".*/\1/')"
echo "Cosmica $VERSION ($BUILD_NUMBER)"

# Standing rule: never ship with the developer tools switched on.
if grep -qE "static let buildFlag *= *true" Cosmica/Services/DevTools.swift; then
  echo "DevTools.buildFlag is true; refusing to ship a dev build"; exit 1
fi

AUTH=(-authenticationKeyPath "$ASC_KEY_PATH" -authenticationKeyID "$ASC_KEY_ID" -authenticationKeyIssuerID "$ASC_ISSUER_ID")

xcodebuild archive \
  -project Cosmica.xcodeproj -scheme Cosmica -configuration Release \
  -destination "generic/platform=iOS" -archivePath "$ARCHIVE" \
  -skipPackagePluginValidation -skipMacroValidation \
  CODE_SIGN_STYLE=Manual CODE_SIGN_IDENTITY="Apple Distribution" DEVELOPMENT_TEAM="$TEAM_ID" \
  COSMICA_APP_PROFILE="$APP_PROFILE" COSMICA_WIDGET_PROFILE="$WIDGET_PROFILE" \
  CURRENT_PROJECT_VERSION="$BUILD_NUMBER" FACEBOOK_CLIENT_TOKEN="${META_CLIENT_TOKEN:-}" \
  > "$BUILD_DIR/archive.log" 2>&1 || true
[ -d "$ARCHIVE" ] || { echo "archive failed"; grep -E "error:" "$BUILD_DIR/archive.log" | sort -u | head -40; tail -30 "$BUILD_DIR/archive.log"; exit 1; }
BUILT="$(/usr/libexec/PlistBuddy -c 'Print :ApplicationProperties:CFBundleVersion' "$ARCHIVE/Info.plist")"
[ "$BUILT" = "$BUILD_NUMBER" ] || { echo "archive has build $BUILT, expected $BUILD_NUMBER"; exit 1; }
# 4.0.7 — SKAdNetwork IDs must reach the shipped Info.plist (Meta install ads + AdMob attribution).
APP_PLIST="$(ls -d "$ARCHIVE"/Products/Applications/*.app)/Info.plist"
SKAN="$(/usr/libexec/PlistBuddy -c 'Print :SKAdNetworkItems' "$APP_PLIST" 2>/dev/null | grep -c 'SKAdNetworkIdentifier' || true)"
echo "SKAdNetworkItems in built Info.plist: $SKAN"
for id in cstr6suwn9 v9wttpbfk9 n38lu8286q; do
  /usr/libexec/PlistBuddy -c 'Print :SKAdNetworkItems' "$APP_PLIST" | grep -q "$id.skadnetwork" || { echo "missing SKAdNetwork $id"; exit 1; }
done
[ "$SKAN" -ge 50 ] || { echo "expected 50 SKAdNetworkItems, found $SKAN"; exit 1; }
# 4.0.8 — Meta SDK keys must be in the shipped Info.plist, with auto logging + IDFA collection off.
FB_ID="$(/usr/libexec/PlistBuddy -c 'Print :FacebookAppID' "$APP_PLIST" 2>/dev/null || true)"
FB_TOKEN_LEN="$(/usr/libexec/PlistBuddy -c 'Print :FacebookClientToken' "$APP_PLIST" 2>/dev/null | tr -d '\n' | wc -c | tr -d ' ')"
FB_AUTO="$(/usr/libexec/PlistBuddy -c 'Print :FacebookAutoLogAppEventsEnabled' "$APP_PLIST" 2>/dev/null || true)"
FB_IDFA="$(/usr/libexec/PlistBuddy -c 'Print :FacebookAdvertiserIDCollectionEnabled' "$APP_PLIST" 2>/dev/null || true)"
echo "Meta: app id $FB_ID, client token length $FB_TOKEN_LEN, auto-log $FB_AUTO, IDFA collection $FB_IDFA"
[ "$FB_ID" = "1463695968520612" ] || { echo "FacebookAppID missing/wrong"; exit 1; }
[ "$FB_TOKEN_LEN" -ge 20 ] || { echo "FacebookClientToken empty: set the META_CLIENT_TOKEN repo secret"; exit 1; }
{ [ "$FB_AUTO" = "false" ] && [ "$FB_IDFA" = "false" ]; } || { echo "Meta auto-log / IDFA collection must be false in Info.plist"; exit 1; }

DEST=export; [ "$UPLOAD" -eq 1 ] && DEST=upload
cat > "$BUILD_DIR/ExportOptions.plist" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>method</key><string>app-store-connect</string>
    <key>destination</key><string>$DEST</string>
    <key>teamID</key><string>$TEAM_ID</string>
    <key>signingStyle</key><string>manual</string>
    <key>signingCertificate</key><string>Apple Distribution</string>
    <key>provisioningProfiles</key>
    <dict>
        <key>com.centricfiber.cosmica</key><string>$APP_PROFILE</string>
        <key>com.centricfiber.cosmica.widget</key><string>$WIDGET_PROFILE</string>
    </dict>
    <key>uploadSymbols</key><true/>
    <key>manageAppVersionAndBuildNumber</key><false/>
</dict>
</plist>
EOF
set +e
xcodebuild -exportArchive -archivePath "$ARCHIVE" -exportOptionsPlist "$BUILD_DIR/ExportOptions.plist" \
  -exportPath "$EXPORT_DIR" "${AUTH[@]}" > "$BUILD_DIR/upload.log" 2>&1
RC=$?
set -e
tail -25 "$BUILD_DIR/upload.log"
[ "$RC" -eq 0 ] || { echo "export/upload failed (rc $RC)"; grep -E "error" "$BUILD_DIR/upload.log" | head -20; exit 1; }
echo "Done: Cosmica $VERSION ($BUILD_NUMBER) $( [ "$UPLOAD" -eq 1 ] && echo 'uploaded to TestFlight' || echo exported )."
