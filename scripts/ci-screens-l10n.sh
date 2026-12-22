#!/usr/bin/env bash
# German / French screenshot walk on one simulator. Usage: ci-screens-l10n.sh se|pro de|fr
set -euo pipefail
cd "$(dirname "$0")/.."
command -v xcodegen >/dev/null || brew install xcodegen
xcodegen generate
if [ "$1" = se ]; then
  RT=$(xcrun simctl list runtimes available | grep -oE 'com\.apple\.CoreSimulator\.SimRuntime\.iOS-[0-9-]+' | tail -1)
  SIM=$(xcrun simctl create "iPhone SE CI" com.apple.CoreSimulator.SimDeviceType.iPhone-SE-3rd-generation "$RT")
else
  SIM=$(xcrun simctl list devices available | grep -E "iPhone 1[6-9] Pro \(|iPhone 1[6-9] \(" | grep -oE '[0-9A-F]{8}-([0-9A-F]{4}-){3}[0-9A-F]{12}' | head -1)
fi
RC=0
xcodebuild -project Cosmica.xcodeproj -scheme CosmicaScreens -destination "id=$SIM" -resultBundlePath l10n.xcresult \
  -only-testing:"CosmicaUITests/ScreensUITests/test_localized_$2" -skipPackagePluginValidation -skipMacroValidation \
  CODE_SIGN_IDENTITY=- CODE_SIGN_STYLE=Manual DEVELOPMENT_TEAM= PROVISIONING_PROFILE_SPECIFIER= \
  test > l10n.log 2>&1 || RC=$?
grep -E "error:|Test Case .*(passed|failed)" l10n.log | sort -u | head -40 || true
mkdir -p shots && xcrun xcresulttool export attachments --path l10n.xcresult --output-path raw
python3 - <<'PY'
import json, os, re, shutil
for t in json.load(open("raw/manifest.json")):
    for a in t.get("attachments", []):
        n = re.sub(r"_\d+_[0-9A-F-]{36}", "", os.path.splitext(a.get("suggestedHumanReadableName") or a["exportedFileName"])[0])
        shutil.copy(os.path.join("raw", a["exportedFileName"]), os.path.join("shots", n + ".png"))
PY
ls shots | wc -l
exit $RC
