"""Fetches the printed page and line of every word of the Madinah mushaf, 1421 AH print (the layout of
the Complex's QCF V2 page fonts), from the Quran.com API, into .cache/lines_v2/<surah>.json. Run once;
build.py reads it. Needed only to build: the app never downloads anything.

The fields are the V2 ones, v2_page and line_v2. The plain page_number and line_number (and the
verses/by_page grouping) follow the older 1405 print, whose lines differ on many pages: page 604's
al-Ikhlas, for one, breaks after "لَمْ يَلِدْ" there and after "وَلَمْ يُولَدْ ③" in the 1421 print.
Each file is a list of {"key": "2:255", "words": [[page, line, "word" | "end"], ...]}."""
import json
import time
import urllib.request
from pathlib import Path

OUT = Path(__file__).parent / ".cache/lines_v2"
OUT.mkdir(parents=True, exist_ok=True)
URL = "https://api.quran.com/api/v4/verses/by_chapter/{s}?words=true&word_fields=v2_page,line_v2&per_page=300"

for s in range(1, 115):
    path = OUT / f"{s}.json"
    if path.exists():
        continue
    req = urllib.request.Request(URL.format(s=s), headers={"User-Agent": "adhkaar-build/1.0"})
    for attempt in range(5):
        try:
            data = json.load(urllib.request.urlopen(req, timeout=30))
            break
        except Exception:
            time.sleep(2 + attempt * 3)
    else:
        raise SystemExit(f"surah {s} failed")
    assert data["pagination"]["next_page"] is None
    verses = [{"key": v["verse_key"], "words": [[w["v2_page"], w["line_v2"], w["char_type_name"]] for w in v["words"]]}
              for v in data["verses"]]
    path.write_text(json.dumps(verses))
    time.sleep(0.15)
print("done", len(list(OUT.glob("*.json"))))
