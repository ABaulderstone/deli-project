"""One-off helper: turns a /public/catalog response into fixtures/catalog.json.

Image URLs become small inline SVG cards (data: URIs), so the fixture build needs no network and
nothing fixture-only ships in public/. Usage:
  curl -s localhost:8080/public/catalog | python3 scripts/make-fixture.py > fixtures/catalog.json
"""
import json, sys, urllib.parse

COLOURS = ["#c9a66b", "#8a2b2b", "#5f7a3a", "#a4643b", "#6b4f7a", "#3f6f73"]

def card(name, i):
    svg = (
        '<svg xmlns="http://www.w3.org/2000/svg" width="800" height="600" viewBox="0 0 800 600">'
        f'<rect width="800" height="600" fill="{COLOURS[i % len(COLOURS)]}"/>'
        '<text x="400" y="315" font-family="Georgia, serif" font-size="48" fill="#fff" '
        f'text-anchor="middle">{name}</text></svg>'
    )
    return "data:image/svg+xml," + urllib.parse.quote(svg)

catalog = json.load(sys.stdin)
# local smoke-test leftovers aren't real catalogue data
catalog["categories"] = [c for c in catalog["categories"] if not c["slug"].startswith("smoke-")]
n = 0
for category in catalog["categories"]:
    for product in category["products"]:
        for image in product["images"]:
            image["url"] = card(product["name"], n)
            n += 1
json.dump(catalog, sys.stdout, indent=2, ensure_ascii=False)
print()
