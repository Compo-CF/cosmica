"""Push Cosmica's Google Play store listing (en-US text + icon, feature graphic, phone screenshots)
and the contact website AdMob checks for app-ads.txt.

  python scripts/play/listing.py --dry-run
  python scripts/play/listing.py
  CI (no local login): gh workflow run play-setup.yml -R Compo-CF/cosmica -f step=listing

Auth: on Windows, play_publish.get_credentials (gcloud ADC impersonating play-publisher); in GitHub
Actions, the keyless Workload Identity ADC. The SA needs "Manage store presence" on the app.
Text: android/play/listing_en-US.json. Images replace whatever is there (deleteall, then upload).
Copied from Ghostline's scripts/play/listing.py (2026-12-04).
"""
import argparse, glob, json, os, sys
from googleapiclient.discovery import build              # noqa: E402
from googleapiclient.http import MediaFileUpload         # noqa: E402

PKG, LANG = "com.compofelice.cosmica", "en-US"
WEBSITE = "https://apps.compofelice.com/"  # AdMob reads app-ads.txt from the listing's website
PLAY = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "android", "play")
LIMITS = {"title": 30, "shortDescription": 80, "fullDescription": 4000}


def credentials():
    if os.environ.get("GITHUB_ACTIONS"):
        import google.auth
        return google.auth.default(scopes=["https://www.googleapis.com/auth/androidpublisher"])[0]
    sys.path.insert(0, os.path.expanduser("~/appstoreconnect"))
    from play_publish import get_credentials
    return get_credentials()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()
    text = json.load(open(os.path.join(PLAY, "listing_en-US.json"), encoding="utf-8"))
    for k, n in LIMITS.items():
        print(f"{k}: {len(text[k])}/{n}")
        if len(text[k]) > n:
            sys.exit(f"{k} too long")
    images = {"icon": [os.path.join(PLAY, "icon-512.png")],
              "featureGraphic": [os.path.join(PLAY, "feature-graphic-1024x500.png")],
              "phoneScreenshots": sorted(glob.glob(os.path.join(PLAY, "screenshots", "phone-*.png")))}
    for t, fs in images.items():
        print(t, [os.path.basename(f) for f in fs])
    if a.dry_run:
        return
    svc = build("androidpublisher", "v3", credentials=credentials(), cache_discovery=False)
    ed = svc.edits()
    eid = ed.insert(packageName=PKG, body={}).execute()["id"]
    details = ed.details().get(packageName=PKG, editId=eid).execute()
    details.update(contactWebsite=WEBSITE, defaultLanguage=LANG)
    ed.details().update(packageName=PKG, editId=eid, body=details).execute()
    ed.listings().update(packageName=PKG, editId=eid, language=LANG, body=dict(text, language=LANG)).execute()
    for t, fs in images.items():
        ed.images().deleteall(packageName=PKG, editId=eid, language=LANG, imageType=t).execute()
        for f in fs:
            ed.images().upload(packageName=PKG, editId=eid, language=LANG, imageType=t,
                               media_body=MediaFileUpload(f, mimetype="image/png")).execute()
    ed.commit(packageName=PKG, editId=eid).execute()
    print("committed")


if __name__ == "__main__":
    main()
