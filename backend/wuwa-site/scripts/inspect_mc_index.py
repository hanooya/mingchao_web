import re
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[1]
MC_INDEX = ROOT / "mc-index.js"

text = MC_INDEX.read_text(encoding="utf-8", errors="ignore")

# Find unique JSON filenames referenced in the JS bundle.
files = set(re.findall(r"[A-Za-z0-9_\-]+\.json", text))

print("mc-index.js json-filename count:", len(files))
for f in sorted(files)[:200]:
    print(f)

# Find any other JS chunks referenced by dynamic imports / glob imports.
js_urls = set(re.findall(r"https?://[^\"'\s]+\.js[^\"'\s]*", text))
print("\nmc-index.js js-url count:", len(js_urls))
for u in sorted(js_urls)[:80]:
    print(u)

# Also find relative/static asset JS chunks (Vite code-splitting references).
chunk_files = set(re.findall(r"assets/[^\"'\s]+\.js[^\"'\s]*", text))
print("\nmc-index.js chunk-file count:", len(chunk_files))
for f in sorted(chunk_files)[:200]:
    print(f)

# Find API-like URLs that might return resonator data.
api_urls = sorted({u for u in re.findall(r"https?://[^\"'\s]+", text) if "web_site" in u or "/role" in u or "reson" in u.lower() or "character" in u.lower()})
print("\nmc-index.js api-url candidates:", len(api_urls))
for u in api_urls[:120]:
    print(u)

