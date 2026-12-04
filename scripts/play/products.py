"""Create Cosmica's 17 Play one-time products from android/play/products.json (same ids as iOS, snake_case,
same USD prices; every other region converted by Google's monetization.convertRegionPrices).

  python scripts/play/products.py --dry-run
  python scripts/play/products.py

Keyless auth like play_publish.py (impersonates play-publisher@restaurantsfeed via your gcloud ADC); or run
it in CI: gh workflow run play-setup.yml -R Compo-CF/cosmica -f step=products. Needs, in Play Console > Users and permissions for this app, the SA permission "Manage store
presence" (403 without it), and the Play app must already have an AAB with the BILLING permission uploaded
(Play refuses products before that). Idempotent: patch(allowMissing=True) creates or updates.
Consumables vs non-consumables are a client concern on Play (store/Products.kt marks the consumables).
"""
import argparse, json, os, sys
from googleapiclient.discovery import build              # noqa: E402

PKG = "com.compofelice.cosmica"
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
CAT = json.load(open(os.path.join(ROOT, "android", "play", "products.json"), encoding="utf-8"))


def credentials():
    if os.environ.get("GITHUB_ACTIONS"):  # keyless Workload Identity ADC (play-setup.yml)
        import google.auth
        return google.auth.default(scopes=["https://www.googleapis.com/auth/androidpublisher"])[0]
    sys.path.insert(0, os.path.expanduser("~/appstoreconnect"))
    from play_publish import get_credentials
    return get_credentials()


def money(usd):
    units, _, frac = usd.partition(".")
    return {"currencyCode": "USD", "units": units, "nanos": int((frac + "000000000")[:9])}


def regional(svc, usd):
    conv = svc.monetization().convertRegionPrices(packageName=PKG, body={"price": money(usd)}).execute()
    return conv  # {"convertedRegionPrices": {region: {"regionCode", "price", "taxAmount"}}, "regionVersion": {...}}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()
    svc = build("androidpublisher", "v3", credentials=credentials(), cache_discovery=False, static_discovery=False)
    for p in CAT["products"]:
        conv = regional(svc, p["price"])
        regions = [{"regionCode": r, "price": v["price"], "availability": "AVAILABLE"}
                   for r, v in conv.get("convertedRegionPrices", {}).items() if r not in ("CN", "VN")]
        body = {"packageName": PKG, "productId": p["id"],
                "listings": [{"languageCode": "en-US", "title": p["name"], "description": p["desc"]}],
                "taxAndComplianceSettings": {},
                "purchaseOptions": [{"purchaseOptionId": "default", "buyOption": {"legacyCompatible": True,
                    "multiQuantityEnabled": False}, "regionalPricingAndAvailabilityConfigs": regions}]}
        print(f"+ {p['id']:<16} ${p['price']}  {len(regions)} regions")
        if a.dry_run:
            continue
        svc.monetization().onetimeproducts().patch(packageName=PKG, productId=p["id"], allowMissing=True,
            regionsVersion_version=conv["regionVersion"]["version"], updateMask="listings,purchaseOptions,taxAndComplianceSettings",
            body=body).execute()
        svc.monetization().onetimeproducts().purchaseOptions().batchUpdateStates(packageName=PKG, productId=p["id"],
            body={"requests": [{"activatePurchaseOptionRequest": {"packageName": PKG, "productId": p["id"],
                                                                  "purchaseOptionId": "default"}}]}).execute()
    print("done")


if __name__ == "__main__":
    main()
