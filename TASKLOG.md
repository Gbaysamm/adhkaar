# Task log

The running record of what we're doing on Adhkaar: what was asked, what was decided, what's done and what's next. Chat history gets lost; this file doesn't.

**How to use it:** read this first at the start of every session. Add an entry whenever an instruction is given, something is built or fixed, or a decision is made. Newest entries go at the top of the log. Keep the "Current status" and "Next up" sections true at all times.

---

## Current status (updated 2026-11-24)

- **Last released build:** 0.1.7 (testing), `versionCode 8`. Released 2026-09-27.
- **Built since 0.1.7, not yet released:**
  - A new **Qur'an tab and reader**: the Madinah mushaf, 604 pages line by line from the King Fahd Complex's fonts, no downloads. A book-style page curl, full-screen reading, a page scrubber, hizb and sajdah marks, an ayah sheet, and ayahs shared as cards. Code is in `app/src/main/java/org/adhkaar/app/ui/quran/`.
  - The evening-before fasting text fix and the clipped Today widget fix (already in CHANGELOG "Unreleased").
  - An after-salah reading no longer counts as the evening adhkaar.
- **Not in the CHANGELOG yet:** the Qur'an tab. Add it before the next release.
- **Owner's phone:** has the latest uncommitted build (installed 2026-11-24 over USB).
- **Bigger plan:** see [PLAN.md](PLAN.md) (features and milestones) and [docs/LAUNCH.md](docs/LAUNCH.md) (road to Google Play). Still open: content review, device testing across brands, making the repo public, Play Store launch.

## Next up (paused 2026-11-24 at the owner's request)

**The Qur'an reader is not finished.** Picked up later from here:

1. Owner checks on the phone: lines and spacing across many kinds of pages (short surahs, pages with several headings, long surahs), letter weight, ayah taps opening the right ayah, the timer staying visible and carrying on.
2. Decide which printing to follow. Ours is the **1421 print** (Quran.com website, the Complex's QCF V2 fonts). The Quran Android app shows the **1441 print**, which differs slightly (e.g. on 18 surahs the heading is at the top of the next page; lines shift by a word). Matching 1441 needs a source of its line data.
3. Pages 256 and 270: the build tool found some lines it couldn't measure cleanly. Look at them.
4. "Go to surah" opens the page with the surah's first ayah, while on 18 surahs the heading sits at the foot of the page before. Decide whether to open the page before.
5. Review drawn-out letters (kashida) across the whole mushaf for any that look odd. The rules live in `ui/quran/Kashida.kt`.
6. Run the full test suite (10+ min, then `git restore docs/screenshots` if it rewrites them), add the Qur'an tab to the CHANGELOG, bump to 0.1.8, commit.
7. Minor: stray scrollbar on the setup screen (#10).

**Data check done 2026-11-24:** all 604 pages have their lines; all 77,629 words of the 6,236 ayahs appear once, in order; 114 headings; 17 centred lines.

**Nothing is committed yet.** Uncommitted: Qur'an reader fixes (`ui/quran/*`, `QuranStore.kt`), rebuilt `assets/quran/mushaf.txt`, `tools/quran/build.py` + `fetch_lines.py`, tests, this file.

## Backlog (owner's list, 2026-12-05)

The owner's view: the app isn't yet at the level it should be. Everything below is wanted; order to be agreed.

**Qur'an engine (first)**
- **Q1. Counting only real reading.** Today the page timer starts the moment any page opens, so a page visited only to look something up gets marked read. Count only during a reading session (started from the daily reading, the reminder, or by choosing to track), and/or ask before counting a page reached by search or jump.
- **Q2. Daily portion done properly.** Set how much to read a day (pages exist; maybe also by juz/hizb or minutes) and the pace (seconds per page: today 1:00, 1:30, 2:00 only).
- **Q3. Choose the surahs to read.** The "Surahs I choose" order exists and the app can store a list (`chosenSurahs`), but there's no screen to pick them.
- **Q4. Qur'an reminder**, like the adhkaar reminder: a time the user sets (or a random time in a window); it opens the reader at the right page; the page counts when read. Settings fields `reminderOn`/`reminderMinute` exist, but there's no UI and nothing schedules it.
- **Q5. Search** in Arabic and English (meaning): results list, tap one to jump to the ayah.
- **Q6. Al-Mulk at night notification** doesn't exist (only a card on the Qur'an tab at night). Al-Kahf on Friday works (`session/CalendarReminders.kt`). Build Mulk like Kahf, with its own setting.
- Plus the Qur'an items under "Next up" above.

**App-wide**
- **R1. Reward system**: something that motivates (beyond today's Insights streaks). To design with the owner.
- **B1. Battery and resource use**: audit and reduce (services, wakeups, the Lockdown watchdog, widgets updating, the reader).
- **A1. Alarm system reliability**: audit that every reminder fires on time and is "in control" across phone brands; tighten what isn't.
- Owner: "and a lot of other things" — add as they come up.

## Open issues

| # | Issue | Where | Status |
|---|---|---|---|
| 1 | Qur'an lines congested: words run together, look distorted (e.g. page 77, An-Nisa) | `ui/quran/PageLayouts.kt` | Fixed, needs check on phone |
| 2 | Short lines filled with very wide gaps between words (~1,000 lines) | `ui/quran/Kashida.kt` | Fixed (kashida), needs check on phone |
| 3 | Page turn inconsistent: sometimes full page, sometimes the top/bottom bars show or fade mid-swipe | `ui/quran/QuranReader.kt`, `CurlPager.kt` | Fixed, needs check on phone |
| 4 | Remove the long scrubber bar at the bottom of the reader | `ui/quran/QuranReader.kt` | Done |
| 5 | Page timer hides with the bars (tap/swipe), so it can't be seen | `QuranReader.kt` | Fixed (timer always shown), not yet on phone |
| 6 | Page timer restarts from zero when you turn away and come back | `QuranReader.kt`, `QuranStore.kt` | Fixed (time kept per page for the day), not yet on phone |
| 7 | Tapping an ayah opens a different ayah (the invisible next page was on top and took the tap) | `CurlPager.kt` | Fixed, not yet on phone |
| 8 | Line breaks wrong where print centres lines (e.g. p.604), and pages 1–2 | `tools/quran`, `mushaf.txt` | Fixed: rebuilt from the 1421 print's line data (Quran.com `line_v2`); 347 pages changed, 17 centred lines. Note the Quran Android app shows the 1441 print, which differs slightly (e.g. An-Nisa heading at top of p.77; ours at foot of p.76). |
| 9 | Letters thinner/smaller and word gaps wider than print (vs Quran.com app) | `PageLayouts.kt`, `MushafPage.kt` | Done: type 3% larger, gaps ~2/3, letters traced 1.4% fuller (owner found 2.8% too bold) |
| 11 | Letters looked hollow/outlined after turning away from a page and back (pp. 1, 3, 4…) | `MushafPage.kt` | Fixed (fill drawn explicitly; test `revisit`), on phone |
| 10 | Stray scrollbar on the setup screen "How firm should the reminder be?" | onboarding | To do (minor) |

---

## Log

### 2026-11-24 (later): Line breaks, and the app back on the phone

- Owner compared with the Quran Android app (Quran.com): its page 604 breaks lines differently and **centres** short lines, as print does. Our data had guessed every page's breaks by equal widths (`tools/quran/build.py`), which is wrong wherever print centres a line.
- Fix in progress (background agent): fetch each word's true printed line from the Quran.com API (build time only, cached in `tools/quran/.cache/lines/`), rebuild `mushaf.txt`, mark centred lines, and set them centred at natural spacing in the reader. The app still downloads nothing.
- Installed the current build (optimised `benchmarkRelease`, debug-signed) on the owner's Xiaomi (2412DPC0AG) over USB: `./gradlew :app:installBenchmarkRelease`. adb is at `%LOCALAPPDATA%/Android/Sdk/platform-tools`.

### 2026-11-24: Qur'an reader fixes from the owner's screenshots

- **Owner's instruction:** the Qur'an must look top class on *every* page, as good as other mushaf apps, so people trust it. Fix congested lines, the inconsistent swipe, and remove the bottom bar.
- **Cause of congestion:** the app draws all pages in one font (Uthmanic Hafs) with the printed line breaks. In that font printed lines range from 0.6x to 1.5x a typical line's width (the print evens them with calligraphy). Lines were narrowed to at most 84%, and when that wasn't enough the space between words went negative, so words ran together. 228 lines across the mushaf were affected.
- **Fix (all 604 pages, measured on all 8,820 lines):** type 8% smaller; letters narrowed at most to 90% (was 84%) and widened at most 105%; words never closer than 60% of a space. A long line may go to 87% / half a space before anything else; only 68 lines are then set smaller as a whole (44 by under 3%, 3 by more than 7%), never crushed.
- **Short lines:** filled with *kashida* (letters drawn out with tatweel), as print does, instead of wide gaps. Prefers existing tatweel, then seen/sad/kaf strokes, then before a word's last letter. Never into an alif or a final alif maqsura (so never inside lam-alif), never in a two-letter word, never in the name of Allah; at most 4 words a line, each up to 4 spaces long. Unit-tested in `KashidaTest`. Display only: copy/share use the plain text.
- **Swipe:** bars now hide the moment a page is taken, so every turn is the same full page; the 3.5s auto-hide no longer restarts on each turn.
- **Bottom bar:** the page scrubber slider is removed; the "Today · x of y pages" pill stays.
- **Owner's decision:** the app must stay as light as possible (download size, battery, resources). So no per-page fonts: the Complex's 604 page fonts would match print exactly (as Quran.com/Ayah do) but total ~200 MB. We stay with the one built-in font and make it as good as it can be.
- Checked by rendering pages 3, 50, 77, 81 (the hardest page), 192, 205, 486, 604 and the page-turn drags. Screenshot test: `MushafScreenshotTest` (output in `app/build/mushaf/`).
- Note: the full unit-test suite takes over 10 minutes (it renders every screen); run only the Qur'an tests while working on the reader.

### 2026-11-24 — Picking the project back up

- The previous chat history was lost. Rebuilt the picture from the commit history, PLAN.md and CHANGELOG.md.
- **Instruction from the owner:** keep this task log. Record instructions, what we build, ideas and decisions, and what's next, so we can always find where we are.
- Owner has noted some issues in the app and will share screenshots. They had deleted the app from their phone, so we'll reinstall.

### 2026-09-27 — Qur'an tab (reconstructed from commits)

- Added the Madinah mushaf data (604 pages, line by line, from the King Fahd Complex's fonts).
- Built a Qur'an tab and reader drawn in the Complex's page fonts; pages drawn in one light font with the printed line breaks, no downloads.
- Page turning went through several rounds: book-style turn, the page beneath is the next one, the edge follows the finger with a firm snap, our own curl where the back comes from the right, then a rolled fold with the words showing through the paper.
- Polish: the mushaf opens like a cover, headings centred and one per surah, page edges, a tick on landing, full-screen reading, a page scrubber, hizb and sajdah marks, a fading highlight, a cleaner ayah sheet, ayahs shared as cards.

### 2026-09-26 to 2026-09-27 — Testing releases 0.1.0 to 0.1.7 (reconstructed)

- 0.1.0 first testing release, then 0.1.1 to 0.1.7. Details per version are in [CHANGELOG.md](CHANGELOG.md).
- Built the website (`site/`) with a 72-screen app simulator, FAQ and APK download.
- Made social posts and a 0.1.7 update flyer for testers (`marketing/`).
