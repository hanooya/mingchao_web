import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
mainmenu = ROOT / "MainMenu.json"

ids = {178, 184, 188}
data = json.loads(mainmenu.read_text(encoding="utf-8", errors="ignore"))
articles = data.get("article") or []
for a in articles:
    if int(a.get("articleId", -1)) in ids:
        print(a.get("articleId"), a.get("articleTitle"))

