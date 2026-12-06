# Daily reminder library

`build.py` builds the everyday "Reminder for today" rotation in
`app/src/main/assets/reminders/` from openly licensed sources, and checks the hand-written
special-day items in `app/src/main/assets/reminders.json` against the same authentic texts.
Why these sources, their terms and what the app must show are in
[docs/REMINDERS.md](../../docs/REMINDERS.md).

Python 3.10+ standard library only.

```bash
python tools/reminders/build.py                # build from the locked sources
python tools/reminders/build.py --update-lock  # accept new versions of the sources
python -m unittest discover tools/reminders    # tests for the selection rules (offline)
```

## What it does

1. Downloads each source into `.cache/` (not committed) and checks its SHA-256 against
   `sources.lock.json`. If a source changed, the build stops: look at what changed, then accept
   it with `--update-lock` and commit the new lock file with the rebuilt assets.
   QuranEnc asks republishers to keep up with its latest version, so check for updates
   (`--update-lock`) before every release.
2. Picks Qur'an verses and short passages that read well on their own (rules below), with the
   Tanzil Arabic and the Rowwad English exactly as published.
3. Picks HadeethEnc hadith graded sahih and attributed to Sahih al-Bukhari and/or Sahih Muslim
   alone, up to 400 characters of English, leaving out those filed only under rulings (trade,
   family law, punishments and so on). It finds each one's number (see below).
4. Keeps each text once: a verse whose words repeat another's (a refrain such as "Indeed, your Lord
   is the All-Mighty, the Most Merciful", or a verse a special day already shows) is left out after
   its first appearance in the mushaf. Hadith that cite the same book number as another, or as a
   special-day item, are printed for review: exclude the duplicate in `curation.json`, or list the
   pair under `distinct` when they are different hadith filed under one number.
5. Deals verses and hadith out in turns, in a fixed shuffled order, and writes them 100 to a file
   (`everyday-000.json`, ...) with `library.json` holding the count. The app parses only the file
   for the day it shows. Every file carries the sources' copyright and version notices.
6. Fills in the special-day items in `reminders.json` that carry a `"source"` (HadeethEnc or
   QuranEnc) with the source's own text and reference, and leaves them out of the rotation (see
   "Special-day items from the sources" below). It also adds the sources' notices to that file.
   Checks every other Arabic text in `reminders.json`: verses letter for letter against Tanzil, hadith
   against the full Arabic of the book and number cited first. Items from other books must carry
   their grading in the reference, e.g. `Jami' at-Tirmidhi 761 (hasan)`.
7. Writes `review.tsv`, the checklist for the scholar review, and the source versions into
   `app/src/main/res/values/strings_reminder_sources.xml`.

## Verse rules

A verse (or the first verse of a passage of up to three) must:

- start a sentence: a capital letter, not a continuation such as "And", "So", "Then", "Who",
  "Those who", "That", "When", "The Day", "Lord of";
- make sense alone: quotation marks that open and close inside it, no lowercase "my"/"me"
  (a person in a story speaking) unless it follows "Say", and a person named before any
  "they", "them", "he", "his" (the translation capitalises the pronouns of Allah);
- not tell a story (past-tense "said", the names of the people of the stories) or give a ruling
  (divorce, inheritance, fighting, debts and similar);
- have no footnote marker such as `[66]` (see docs/REMINDERS.md);
- be 40 to 320 characters of English, and the passage must end a sentence.

The rules are deliberately cautious. A reviewer removes anything they miss by adding its id to
`curation.json` with the reason, and rebuilding.

## Hadith numbers

HadeethEnc gives the al-Bukhari and Muslim numbers for about a third of its hadith. For the rest,
the build matches the Arabic against the full text of both books
([fawazahmed0/hadith-api](https://github.com/fawazahmed0/hadith-api), public domain, pinned to a
commit) and takes the number of the best match. Muslim is numbered as Fu'ad 'Abd al-Baqi's
edition (the one sunnah.com and HadeethEnc cite). In places the dataset's numbers run a few
ahead of or behind the printed editions', so matched numbers are marked `matched` in
`review.tsv` and need checking. A HadeethEnc number whose text is clearly another hadith is replaced, and the
build prints it.

## Special-day items from the sources

To show a HadeethEnc hadith or a QuranEnc verse on a special day, add it to `reminders.json` with
only its id, tags, event and source, where it should fall in its event's order, and rebuild:

```json
{ "id": "h5394", "tags": ["friday"], "event": "JUMUAH", "source": "HadeethEnc" }
{ "id": "q62_10", "tags": ["friday"], "event": "JUMUAH", "source": "QuranEnc" }
```

The build fills in `kind`, `arabic`, `meaning` and `reference`, and stops if the item breaks a
rule: a hadith must be graded sahih or hasan by HadeethEnc, at most 400 characters, and from
al-Bukhari or Muslim with a number found, or from the Sunan books it knows (`SUNAN_BOOKS`); a
verse or passage (up to three verses) must have no footnote marker, be at most 320 characters and
end a sentence. The item then leaves the everyday rotation (a verse whenever a special day shows
any of its ayahs), so nothing is shown twice.

Each event's items are shown once a year in their order over its days (`DayReminders.forDate`),
so keep anything tied to a date in its place, and keep each multi-day event's items at or under
its number of days (51 Fridays, 32 white days, 20 Ramadan days, 10 nights, 8 days of Dhul Hijjah):
a longer pool moves round year by year and its items lose their days.
