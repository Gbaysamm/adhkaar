"""Builds the Qur'an assets for the app (app/src/main/assets/quran/) from the King Fahd Glorious
Qur'an Printing Complex's own files:

  * the 604 page fonts of the Madinah mushaf, 1421 AH print (QCF2001..QCF2604), used here only to
    measure: every word is drawn at its printed width, and every full line of a page fills the same
    width. They are NOT shipped in the app.
  * the printed line of every word of that print (Quran.com's V2 layout, fetched by fetch_lines.py),
    checked against those widths. A line clearly narrower than the page's full lines is one the print
    centres (the last line of some surahs).
  * the Uthmanic Hafs font (v22) and its text, shipped unchanged: one 300 KB font for the whole
    mushaf, drawn line by line with the printed line breaks.

Output: mushaf.txt (the lines of every page), quran.txt (the text, one ayah per line) and the font.
Run: python tools/quran/fetch_lines.py, then python tools/quran/build.py   (both download into tools/quran/.cache once)
"""
import json
import math
import os
import shutil
import sys
import urllib.request
from pathlib import Path

from fontTools.ttLib import TTFont

HERE = Path(__file__).parent
CACHE = HERE / ".cache"
OUT = HERE.parent.parent / "app/src/main/assets/quran"
FONT_OUT = HERE.parent.parent / "app/src/main/res/font/uthmanic_hafs.ttf"
REPO = "https://raw.githubusercontent.com/nuqayah/qpc-fonts/master"
AYAHS = [7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135, 112, 78, 118, 64, 77,
         227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55,
         78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25,
         22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6]
REFS = [(s + 1, a + 1) for s, n in enumerate(AYAHS) for a in range(n)]
# Pause marks the Complex sometimes draws as a glyph of their own after the word.
MARKS = {chr(c) for c in range(0x06D6, 0x06DD)} | {"۩"}
# Pages 1 and 2 are set in a smaller frame whose lines narrow towards the top and bottom: their lines
# aren't measured against a full width, and they keep only the lines they print (8 each).
OPENING = (1, 2)


def fetch(url: str, path: Path):
    if not path.exists():
        path.parent.mkdir(parents=True, exist_ok=True)
        urllib.request.urlretrieve(url, path)
    return path


def page_font(p: int) -> TTFont:
    return TTFont(fetch(f"{REPO}/mushaf-v2/QCF2{p:03d}.ttf", CACHE / f"v2/QCF2{p:03d}.ttf"))


def load():
    hafs = json.loads(fetch(f"{REPO}/text-mushafs/UthmanicHafs_V22/UthmanicHafs%20v22.json", CACHE / "hafs_v22.json").read_text(encoding="utf-8"))
    codes = [l.split(",", 1) for l in fetch(f"{REPO}/mushaf-v2.txt", CACHE / "mushaf-v2.txt").read_text(encoding="utf-8").splitlines()]
    assert len(hafs) == len(codes) == 6236
    return [h[0] for h in hafs], codes


def glyph_stream():
    """Every page's glyphs in reading order: the Complex numbers a page's words consecutively."""
    stream = []
    for p in range(1, 605):
        f = page_font(p)
        cmap, hmtx = f.getBestCmap(), f["hmtx"]
        # A page's own words run from U+FC41 without a gap; the codes around them are shared.
        code = 0xFC41
        while code in cmap:
            stream.append((p, code, hmtx[cmap[code]][0]))
            code += 1
    return stream


def assign(stream, codes):
    """How many glyphs each ayah has, checked against the stream; gaps in the code list are filled from it."""
    counts = []
    pos = 0

    def ayah_codes(i):
        t = codes[i][1]
        return None if t == "None" else [ord(c) for c in t if c != " "]

    def matches(at, cs):
        return at + len(cs) <= len(stream) and all(stream[at + k][1] == c for k, c in enumerate(cs))

    skip = set()
    for i in range(6236):
        if i in skip:
            continue
        cs = ayah_codes(i)
        if cs is not None and matches(pos, cs) and (i == 6235 or ayah_codes(i + 1) is None or matches(pos + len(cs), ayah_codes(i + 1))):
            counts.append(len(cs))
            pos += len(cs)
            continue
        # Unknown or wrong: this ayah runs up to where the next known ayah begins.
        j = i + 1
        while j < 6236 and ayah_codes(j) is None:
            j += 1
        nxt = ayah_codes(j) if j < 6236 else None
        if nxt is None:
            n = len(stream) - pos
        else:
            n = next(k for k in range(1, 400) if matches(pos + k, nxt))
        if j > i + 1:
            # Several unknown in a row (e.g. حمٓ then عٓسٓقٓ): each has its words and its number;
            # the last takes what is left, and it must come out the same.
            words = [len([w for w in HAFS[k].split(" ") if w]) + 1 for k in range(i, j)]
            if sum(words) != n:
                raise SystemExit(f"can't split {REFS[i]}..{REFS[j - 1]}: {n} glyphs for {words}")
            for k, c in zip(range(i, j), words):
                counts.append(c)
                print(f"  filled {REFS[k]} from the page fonts: {c} glyphs")
            pos += n
            skip.update(range(i + 1, j))
            continue
        counts.append(n)
        pos += n
        print(f"  filled {REFS[i]} from the page fonts: {n} glyphs")
    assert pos == len(stream), (pos, len(stream))
    return counts


# Where the line data's words differ from the text's: (surah, ayah) -> for each word of the text, the
# data's word it begins. The data splits these words in two (and lays both halves on one line).
SPLIT = {(15, 7): [0, 2, 3, 4, 5, 6, 7], (27, 20): [0, 1, 2, 3, 5, 6, 7, 8, 9, 10, 11], (36, 22): [0, 2, 3, 4, 5, 6, 7]}
# A full line is never wider than TOO_WIDE times the page's full width; a line narrower than CENTRED
# times it is one the print centres (the narrowest full lines come to 0.97, the widest centred 0.91).
TOO_WIDE = 1.03
CENTRED = 0.95


def printed_lines(hafs):
    """The printed (page, line) of every word, as {(ayah, word): (page, line)}, word -1 being the ayah's
    number, from .cache/lines_v2 (see fetch_lines.py). Returns it and notes on the ayahs whose words
    didn't match the text one for one."""
    src = CACHE / "lines_v2"
    if not (src / "114.json").exists():
        raise SystemExit("run tools/quran/fetch_lines.py first: it fetches the printed line of every word")
    index = {f"{s}:{a}": i for i, (s, a) in enumerate(REFS)}
    data = {}
    for s in range(1, 115):
        for v in json.loads((src / f"{s}.json").read_text()):
            data[index[v["key"]]] = v["words"]
    where, notes = {}, []
    for i in range(6236):
        words = [w for w in hafs[i].split(" ") if w]
        toks = [(p, l) for p, l, t in data[i] if t == "word"]
        ends = [(p, l) for p, l, t in data[i] if t == "end"]
        assert len(ends) == 1 and data[i][-1][2] == "end", REFS[i]
        if len(toks) == len(words):
            m = list(range(len(words)))
        elif words[0] == "۞" and len(toks) == len(words) - 1:
            # The data has no word for the ۞ that opens a quarter of a hizb: it goes with the word after it.
            m = [0] + list(range(len(toks)))
        elif REFS[i] in SPLIT:
            m = SPLIT[REFS[i]]
            notes.append(f"{REFS[i]}: {len(words)} words, the data {len(toks)}: a word split in two, both halves on one line")
        elif len(toks) == len(words) - 1:
            # Two words of the text are one in the data ("بَعۡدَ مَا"): its lines follow the page fonts
            # word by word, so they are taken in order and the last word takes the last line.
            m = [min(j, len(toks) - 1) for j in range(len(words))]
            notes.append(f"{REFS[i]}: {len(words)} words, the data {len(toks)}: two words joined, taken in order")
        else:
            raise SystemExit(f"{REFS[i]}: {len(words)} words, the line data {len(toks)}")
        for j, t in enumerate(m):
            where[(i, j)] = toks[t]
        # An ayah's number is never on a line before its last word.
        where[(i, -1)] = max(ends[0], where[(i, len(words) - 1)])
        if where[(i, -1)] != ends[0]:
            notes.append(f"{REFS[i]}: its number put on its last word's line, {where[(i, -1)][1]}, not {ends[0][1]}")
    return where, notes


def even_out(lines, width, notes, p):
    """A line wider than the page's full lines (TOO_WIDE) can't be printed so: the data has a word on
    the wrong line. It moves to the line before or after, if that brings both to a full width.
    Returns the page's full width."""
    full = sorted(width(l["items"]) for l in lines)[len(lines) // 2]
    for _ in range(4):
        moved = False
        for k, line in enumerate(lines):
            if width(line["items"]) <= full * TOO_WIDE:
                continue
            options = []
            if k > 0 and lines[k - 1]["n"] == line["n"] - 1:
                options.append((k - 1, 0))
            if k + 1 < len(lines) and lines[k + 1]["n"] == line["n"] + 1:
                options.append((k + 1, -1))
            for other, at in options:
                item = line["items"][at]
                a = [x for x in line["items"] if x != item]
                b = lines[other]["items"] + [item] if at == 0 else [item] + lines[other]["items"]
                if a and all(1 / TOO_WIDE <= width(x) / full <= TOO_WIDE for x in (a, b)):
                    notes.append(f"page {p}: {REFS[item[0]]} word {item[1]} moved from line {line['n']} to {lines[other]['n']}, as the widths say")
                    line["items"], lines[other]["items"] = a, b
                    moved = True
                    break
        if not moved:
            break
    return full


def align_words(words, glyph_widths, word_widths):
    """Which glyphs make each word (the last glyph, the ayah's number, is left out). A word takes one
    glyph, plus one for each pause mark the Complex drew apart; widths decide which."""
    n, m = len(glyph_widths), len(words)
    extra = [sum(1 for c in w if c in MARKS) for w in words]
    scale = sum(glyph_widths) / max(1, sum(word_widths))
    inf = float("inf")
    best = [[inf] * (n + 1) for _ in range(m + 1)]
    back = [[0] * (n + 1) for _ in range(m + 1)]
    best[0][0] = 0
    for i in range(m):
        for j in range(n + 1):
            if best[i][j] == inf:
                continue
            # A few ayahs carry a glyph the text has no mark for (a sajdah line), so a word may take
            # up to two glyphs more than its marks, at a cost, and widths decide.
            for take in range(1, extra[i] + 4):
                if j + take > n:
                    break
                gw = sum(glyph_widths[j:j + take])
                c = best[i][j] + abs(math.log(max(gw, 1) / max(word_widths[i] * scale, 1))) + 0.5 * max(0, take - 1 - extra[i])
                if c < best[i + 1][j + take]:
                    best[i + 1][j + take] = c
                    back[i + 1][j + take] = take
    if best[m][n] == inf:
        return None
    takes, j = [], n
    for i in range(m, 0, -1):
        t = back[i][j]
        takes.append(t)
        j -= t
    takes.reverse()
    owner = []
    for i, t in enumerate(takes):
        owner += [i] * t
    return owner


def main():
    CACHE.mkdir(exist_ok=True)
    global HAFS
    hafs, codes = load()
    HAFS = hafs
    print("reading the 604 page fonts…")
    stream = glyph_stream()
    counts = assign(stream, codes)
    hafs_font = TTFont(fetch(f"{REPO}/text-mushafs/UthmanicHafs_V22/uthmanic_hafs_v22.ttf", CACHE / "uthmanic_hafs_v22.ttf"))
    hcmap, hmtx = hafs_font.getBestCmap(), hafs_font["hmtx"]

    def word_width(w):
        return sum(hmtx[hcmap[ord(c)]][0] for c in w if ord(c) in hcmap)

    # Every glyph: (page, width, ayah index, word index in the ayah or -1 for the ayah's number).
    glyphs = []
    pos = 0
    for i, n in enumerate(counts):
        words = [w for w in hafs[i].split(" ") if w]
        ws = [g[2] for g in stream[pos:pos + n]]
        owner = align_words(words, ws[:-1], [word_width(w) for w in words])
        if owner is None:
            raise SystemExit(f"can't match {REFS[i]}: {n} glyphs, {len(words)} words")
        for k in range(n):
            g = (stream[pos + k][0], stream[pos + k][2], i, owner[k] if k < n - 1 else -1)
            glyphs.append(g)
        pos += n

    where, notes = printed_lines(hafs)
    item_width = {}
    for g in glyphs:
        item_width[(g[2], g[3])] = item_width.get((g[2], g[3]), 0) + g[1]
        assert where[(g[2], g[3])][0] == g[0], (REFS[g[2]], g[0], where[(g[2], g[3])])
    width = lambda items: sum(item_width[x] for x in items)
    by_page = {}
    for item, (p, n) in where.items():
        by_page.setdefault(p, {}).setdefault(n, []).append(item)
    order = lambda item: (item[0], item[1] if item[1] >= 0 else 10 ** 6)

    # Lines with no words are surah headings, each with its basmala: on the line (or two) before the
    # surah's first ayah, which may be the last of the page before (an-Nisa's heading ends page 76).
    heads = {}
    slots = [(p, n) for p in range(1, 605) for n in range(1, 16)]
    starts = sorted({where[(i, 0)] for i in range(6236) if REFS[i][1] == 1})
    for p, n in starts:
        k = slots.index((p, n))
        s = REFS[min(i for i in range(6236) if where[(i, 0)] == (p, n) and REFS[i][1] == 1)][0]
        if s in (1, 9):
            heads[slots[k - 1]] = f"H{s}"
        else:
            heads[slots[k - 2]], heads[slots[k - 1]] = f"H{s}", "B"

    lines_out = []
    debug = {}
    centred = []
    for p in range(1, 605):
        lines_out.append(f"P{p}")
        lines = [{"n": n, "items": sorted(items, key=order)} for n, items in sorted(by_page[p].items())]
        full = None if p in OPENING else even_out(lines, width, notes, p)
        texts = {l["n"]: l["items"] for l in lines}
        last = max(texts) if p in OPENING else 15
        empty = [n for n in range(1, last + 1) if n not in texts]
        if empty != [n for (q, n) in heads if q == p]:
            raise SystemExit(f"page {p}: no words on lines {empty}, but headings due on {[n for (q, n) in heads if q == p]}")
        debug[p] = []
        for n in range(1, last + 1):
            if (p, n) in heads:
                lines_out.append(heads[(p, n)])
                continue
            items = texts[n]
            # A line: runs of "ayahIndex:firstWord-lastWord" with "e" when the ayah's number ends it.
            runs = []
            for ay, w in items:
                if not runs or runs[-1][0] != ay:
                    runs.append([ay, None, None, False])
                if w < 0:
                    runs[-1][3] = True
                else:
                    runs[-1][1] = w if runs[-1][1] is None else runs[-1][1]
                    runs[-1][2] = w
            parts = []
            for ay, w0, w1, end in runs:
                span = "" if w0 is None else f"{w0}-{w1}"
                parts.append(f"{ay}:{span}{'e' if end else ''}")
            share = width(items) / full if full else 1
            debug[p].append((n, round(share, 3)))
            # A line well short of the full width is set at its natural width, centred ("C").
            if share < CENTRED:
                centred.append((p, n, round(share, 2)))
            lines_out.append(("C " if share < CENTRED else "L ") + " ".join(parts))
    print("matched by rule or adjusted:")
    for note in notes:
        print("  " + note)
    print(f"centred lines: {len(centred)}", centred)
    wide = [(p, n, w) for p, ws in debug.items() for n, w in ws if w > TOO_WIDE]
    print("lines still wider than a full line (the page font's widths are off there):", wide)

    (CACHE / "debug_lines.json").write_text(json.dumps(debug))
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "mushaf.txt").write_text("\n".join(lines_out) + "\n", encoding="utf-8")
    (OUT / "quran.txt").write_text("\n".join(hafs) + "\n", encoding="utf-8")
    shutil.copyfile(CACHE / "uthmanic_hafs_v22.ttf", FONT_OUT)
    # Surah headings and the basmala as printed: the Complex's heading font, shipped unchanged.
    shutil.copyfile(fetch(f"{REPO}/mushaf-v2/QCF2BSML.ttf", CACHE / "v2/QCF2BSML.ttf"), FONT_OUT.with_name("qcf_bsml.ttf"))
    write_meanings()
    print("wrote", OUT, "and", FONT_OUT)


def write_meanings():
    """The English meaning of every ayah, with its footnotes, from QuranEnc's Rowwad Translation
    Center edition (the one the reminders use; tools/reminders fetches and checks it). Republished
    unmodified, as QuranEnc requires, and credited in the app."""
    import sqlite3
    db = HERE.parent / "reminders/.cache/english_rwwad.sqlite"
    if not db.exists():
        raise SystemExit("run tools/reminders/build.py first: it downloads the QuranEnc translation")
    lock = json.loads((HERE.parent / "reminders/sources.lock.json").read_text(encoding="utf-8"))
    version = lock["english_rwwad.sqlite"]["version"]
    rows = sqlite3.connect(db).execute("select sura, aya, translation, footnotes from translations order by sura, aya").fetchall()
    assert len(rows) == 6236
    out = [f"# English Translation - Rowwad Translation Center, QuranEnc.com, version {version}. Republished unmodified."]
    # One ayah per line: the meaning, a tab, then its footnotes with their line breaks written as \n.
    for sura, aya, text, notes in rows:
        clean = lambda t: (t or "").replace("\r", "").replace("\t", " ").replace("\n", "\\n").strip()
        out.append(f"{clean(text)}\t{clean(notes)}")
    (OUT / "en.txt").write_text("\n".join(out) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
