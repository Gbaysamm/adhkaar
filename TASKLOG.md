# Task log

The running record of what we're doing on Adhkaar: what was asked, what was decided, what's done and what's next. Chat history gets lost; this file doesn't.

**How to use it:** read this first at the start of every session. Add an entry whenever an instruction is given, something is built or fixed, or a decision is made. Newest entries go at the top of the log. Keep the "Current status" and "Next up" sections true at all times.

---

## Current status (updated 2026-11-24)

- **Last released build:** 0.1.8 (testing), `versionCode 9`. Released 2026-12-06: the APK is on the site, and `site/version.json` announces it in the app. Debug-signed `benchmarkRelease`, the same key as 0.1.7.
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
- **Q5. Search** in Arabic and English (meaning): results list, tap one to jump to the ayah. *(Done 2026-12-05: header 🔍 on the Qur'an tab.)*
- **Q6. Al-Mulk at night notification** doesn't exist (only a card on the Qur'an tab at night). Al-Kahf on Friday works (`session/CalendarReminders.kt`). Build Mulk like Kahf, with its own setting.
- Plus the Qur'an items under "Next up" above.

**App-wide**
- **R1. Reward system**: something that motivates (beyond today's Insights streaks). To design with the owner.
- **B1. Battery and resource use**: audit and reduce (services, wakeups, the Lockdown watchdog, widgets updating, the reader).
- **A1. Alarm system reliability**: audit that every reminder fires on time and is "in control" across phone brands; tighten what isn't.
- Owner: "and a lot of other things" — add as they come up.

**Progress 2026-12-05 (branch `quran-engine`; on the phone as a debug build):**
- Q1 done: the timer counts by itself only for the day's reading (daily card, al-Kahf/al-Mulk cards, reminders); opened from the lists it shows a **Count** button.
- Q3 done (to become part of goals): surah picker in Qur'an settings for "My surahs"/"Random".
- Q4 done: daily Qur'an reminder, set time or random time in a window; opens the reader on the next page, counting; quiet once today's target is met. (No Full-screen style yet.)
- Q6 done: al-Mulk at night notification (after Isha +30 or a set time), quiet if al-Mulk was read; its own switch.
- Q2 partly: page times now 0:30–3:00. The rest becomes **reading goals** (below).
- Both reminders are in Settings › Help › Test kit.

**Reading goals (agreed 2026-12-05):** a goal = what (pages, juz, chosen surahs, or the whole Qur'an N times) + by when (every day, this week, this month, Ramadan, a date). Each day shows *today's share* = what's left ÷ days left (reading ahead lowers it, a missed day is spread over the rest). **One goal at a time**; it can be ended early (e.g. to start a Ramadan goal). The goal **replaces "Pages a day"** in settings, provided it covers everything that did. Finished/ended goals kept as history (for the reward system).

**Reading goals: built 2026-12-05 (not yet seen on the phone).**
- `data/quran/ReadingGoal.kt`: the goal, its status, today's share, history records, and Ramadan dates from the user's own hijri calendar.
- `QuranStore`: `goal`, `history`, `setGoal`, `endGoal`.
- Qur'an tab: `GoalCard` replaces the Today card. The ring shows today's share and the bar shows the whole goal and the days left; both fill on open. "Change" pill; a success haptic when the goal is met; "Set a new goal" once a goal is finished or its time has passed.
- `GoalEditor`:
  - what: Daily / Juz / Surahs / Khatm;
  - how much: stepper, or the surah picker;
  - by when: chips for a week, a month, before Ramadan, in Ramadan, or a date (our own glass month calendar);
  - a live pace preview, Start (success haptic), End goal.
- Settings: a "Reading goal" row replaces "Pages a day". "My surahs" is gone from the order choice (the Surahs goal replaces it).
- `SurahPicker` now edits a draft. `GoalMathTest` has 10 tests, all passing. Installed with installDebug.
- Not done: a screen to see the goal history (needed with R1, the reward system).

**Redesign after the owner's review, 2026-12-05.** The owner's view: the tab didn't make the Qur'an the focus; the cards and the editor were crowded and generic; they want to pick by juz or hizb; the settings button was too big.
- Qur'an tab: `TodayPage` shows the real mushaf page you'll open, on its paper, fading toward the foot. It has a ribbon bookmark that fills with today's share, the surah in Arabic, and a gold arrow. `GoalLine` is one slim line under it. GoalCard is gone.
- Goal editor: a sentence, "Read | 5 juz | this month". The tapped part gets one control below it: Pages/Juz/Portions/Qur'an plus a number dial, or chips for when ("every day" for the habit). "End current goal" is now a text link.
- Goal kinds: SURAHS became PORTIONS (surahs, juz and hizb), and PAGES (a number of pages by a date) was added. `Quran.hizbStarts` comes from Quran.com, with `Mushaf.pagesOfSurah/Juz/Hizb`.
- `PortionPicker` has Surahs/Juz/Hizb tabs. Settings has a slim goal row with a chevron.
- Review board: `GoalScreenshotTest` writes `docs/screenshots/quran-*.png`, listed at the top of `docs/screens.html`. Never use Claude artifacts.

**Owner's review on the phone, 2026-12-05 (second round).** To do:
1. The page on the tab nearly touches the goal line below it: needs clear separation.
2. Corners are too round on short containers (the goal line especially). The radius should follow the height; the tab bar's radius is right.
3. Separate goals from settings: two buttons on the tab, one for the goal (everything about it) and one for reading settings. Remove the goal row from the settings sheet.
4. The daily Qur'an reminder should also appear in the main Settings (same setting, either place).
5. "al-Mulk at night": capitalise the first letter.
6. The daily Qur'an reminder gets three levels, like the adhkaar: notification (default), a pop-up you can dismiss, and lockdown (must read unless paused). It must stay as unintrusive as possible.
7. Bug: setting the daily reminder's time from the reading settings is broken.
8. Find a better progress mark on the page than the ribbon.
9. Add a Hizb tab next to Surahs and Juz on the Qur'an tab.
10. Search (Q5): find the right place and build it.

Done the same day (installed): 1, 2, 3, 5, 7 (the times were full-width buttons squeezed into a row; now compact chips), 8 (today's marks: one per page of the share, lit as read), 9.
4 and 6 done: "quran" is now a held collection (`SettingsStore.ENFORCEABLE`), with its level in both the reading settings and the main Settings ("Daily Qur'an", beside Before sleep).
- Gentle: the notification, as before.
- Full screen: the reader comes up on the next page and can be closed (closing lets it go).
- Lockdown: held for up to 60 min until today's share is read; back and the top-left control offer a pause (10/20/30/60 min, only ones that end in time). The cover reads "Your Qur'an pages are waiting".
- Reading the share anywhere releases it (`QuranReminders.releaseIfDone`, called from the reader).
- Caveats: Lockdown needs Usage Access and the overlay permission. The setup/home checks only look at the adhkaar level, so a Qur'an Lockdown without those permissions quietly falls back to Full screen. The foreground service's Play description mentions adhkaar only.
- Still to do: 10 (search). Owner to try the levels on the phone (Test kit → daily Qur'an).

**Owner's third round, 2026-12-05.** Their concerns:
- Counting was confusing: Count had to be tapped on every page, the time before tapping was lost, and counting a page that was only looked up moved "where I stopped".
- The tab was long, and the surah list sat too low.
- There were too many things to understand ("needing onboarding shows a gap").
- The goal appeared twice.
- There was too little motion.
- The settings were cluttered.

We studied the Quran app (top-bar search with live results, Recent pages). The agreed plan has four steps. **All four built and rendered the same day:**
1. **Counting.** The Count button is gone.
   - Each page's time is always kept quietly; time with an ayah sheet open doesn't count.
   - Opened from a list or a search, the reader is "looking up": a grey ring and "Looking up · read on and it counts".
   - Two pages in a row read through count both, and from then on everything counts. The reader says "Counted as your reading", with Undo (`QuranStore.unmarkRead`).
   - Tapping the ring explains it and offers "Count from this page".
   - "Where I stopped" (`lastPage`) moves only when a page is counted. A half-read page keeps its time for the day.
2. **Tab.**
   - The header has 🔍 / flag / settings. Search (`data/quran/QuranSearch.kt`, 7 tests) finds a surah by name or number, an ayah (2:255), a page or a juz, and Arabic words (no harakat needed) or English meaning words, with the words lit.
   - A found ayah lights up in the reader for 4s.
   - A **Recent** row shows the last pages the reader was left on (`QuranStore.recent`).
   - Below that: Surahs / Juz / Hizb / Saved. Saved became a tab.
   - The page card carries the goal as a small tag, with "2 of 4 pages today" and bigger marks.
3. **Your reading** (the flag, `ui/quran/GoalPage.kt`):
   - the goal, its bar and today's share, with Change goal (or "Set a new goal" once it's done);
   - Through the Qur'an;
   - the reminders, moved out of reading settings;
   - past goals.

   Reading settings now hold only page time, theme, what each day opens on, and surahs of the day.
4. **Motion.**
   - Starting a goal closes the page, and the goal tag drops onto the card with a spring and a click.
   - Pages read since last seen light their marks one by one, with a tick each.
   - Meeting the day's share gives a gold glow around the page and the success haptic.

Caveat: in Arabic search, Bismillah is drawn as one ligature by the Uthmanic font, so it is lit as a whole.

**Owner's fourth round, 2026-12-05.** Rule from the owner: **glass only**; the mushaf page card is the one paper exception. Done:
- **Header.** Three round buttons became two (goal, settings), plus a full-width "Search the Qur'an" bar under the title.
- **Search.**
  - Tapping the bar folds the title away and the bar rises; the magnifier turns into a back arrow. There is no Cancel button: the arrow, the phone's back, or a tap on empty space closes it (with text typed, a tap only hides the keyboard).
  - Before anything is typed: "Try" chips (Al-Kahf, 2:255, Yasin, Juz 30, Page 1, mercy, الرحمن) and Recent.
- **Results** are glass cards that settle in one after another:
  - Go-to cards for an ayah show the Arabic and its meaning;
  - surah cards have a number badge and the Arabic name;
  - ayah cards carry a reference tag, the surah and page, the Arabic, then the English, with the searched words lit as one block;
  - footnote marks are stripped from the meanings.
- **Recent tiles** are glass. Each has a ring for the time already spent on the page (a tick once read), the Arabic name, the name and the page. Two tiles share the width; more scroll.
- The full test suite hangs when every screenshot test runs together. Run the screenshot tests by name, e.g. `--tests "...GoalScreenshotTest.tab*"`.

**Committed a8997ff (2026-12-05).** Then, the same day:
- **Qur'an reminder gaps.**
  - Permissions are now checked against `AppSettings.strictestInUse`: the firmest of the adhkaar level and every collection's level. Setup, onboarding and the Home notice use it, so a Lockdown chosen only for the Qur'an (or Before sleep) asks for what Lockdown needs.
  - "Your reading" shows "Lockdown needs …. Tap to allow." when they're missing.
  - The foreground service's Play description now mentions the daily Qur'an.
- **A1 alarms, checked on the owner's Xiaomi (HyperOS, Android 16).**
  - The app is battery-exempt (standby bucket 5), with background running, exact alarms and MIUI Autostart allowed.
  - Sessions use `setAlarmClock`; after-salah, collections and the Qur'an are exact.
  - Re-armed on boot, quick boot, update, time and timezone changes, and the exact-alarm permission changing.
  - **Fixed:** al-Mulk and Friday al-Kahf were inexact with a 1 h window; both are now exact. The 20:00 calendar check stays inexact.
- **B1 battery.**
  - Since the last charge: 93 wakeups, about 16 s running in total, 1.45 mAh in the background (of 6000). That's very light.
  - **Fixed:** the widgets' `updatePeriodMillis` was 30 min, which wakes the phone, duplicating `WidgetTicker` (which never wakes it). Set to 0.
- **Smoothness.**
  - `AlarmScheduler.scheduleAll` moved off the main thread in `AdhkaarApp.onCreate`.
  - Cold start: debug build ~1.9 s, the optimised `benchmarkRelease` (R8 + baseline profile) ~0.38 s. The owner now has the optimised build installed; judge smoothness on that, never on debug.
- **Swipe between tabs.** The tabs are a `HorizontalPager` (only the visible page composed). The tab bar's drop follows the pager's exact position (`GlassTabBar(position = …)`), with a tick when a swipe crosses into a new tab. Taps slide the pages there.
- **Bismillah on the page card.** On the card, the line step is short for its width, so the surah frame spilled below its line and the Bismillah touched it. The Bismillah now sits between the frame's ink and its line's foot, sized to fit (`PageLayouts`). Checked on the card (page 151) and in the reader, and on the phone.
- **Page card footer.** The owner found the floating "3 pages a day" pill confusing: nothing said it was the goal. The footer is now two parts: where you are (surah, page, the arrow), a hairline, then "⚑ Today's goal · <goal>", today's share and the marks, all on one left edge. Render: `quran-25-tab-heading`.
- **Page card, frosted.** The footer is a frosted-glass pane (Haze over the page itself), resting in the page's fade (kept at the owner's request). It's inset 8 dp with a 14 dp radius, so its corners run parallel to the card's. It has a soft gold lift and a white top edge. Inside: the surah and page on one line, a hairline, then Today's goal with the arrow beside it (48 dp, below the line).
- **Glass on trial: liquid vs frosted.** The owner asked to compare. The pane has both styles. *Liquid* (API 33+) redraws the page inside the pane, offset to line up, through an AGSL lens that bends it near the rim. It adds a 1.5 dp blur, a paper veil (0.55), a top sheen and a lit edge. *Frosted* is the Haze blur. Holding the pane switches between them (`Pane.liquid`, kept while the app runs). Remove the toggle and the loser once the owner picks.
  - First liquid try failed on the phone: the copy was the unfaded page, so dark sharp words showed behind the pane's text. Now the copy is the card as it looks (page plus fade), and the fade stops at 84% paper, so a faint trace of the page runs under the glass for it to bend.
- **Liquid glass chosen** by the owner. The toggle is removed. Frosted (Haze) stays only as the fallback below API 33.
- **Saved tab redone.** It's grouped under each surah (Latin name left, Arabic right). `SavedCard` matches the search's `FoundCard`: a ref tag, the page, a bookmark, the Arabic right to left (2 lines), and the meaning (2 lines). Render: `quran-26-tab-saved`.
- **Surah of the moment on Home** (the owner: al-Mulk on the Qur'an tab made no sense; it belongs where the after-salah adhkaar show). `SunnahSurahs.due` (pure, tested):
  - al-Mulk from Isha until Fajr ("Tonight around <al-Mulk's time>" before its time, then "Before you sleep"). The night belongs to the day it began on.
  - al-Kahf on Friday, Fajr to Maghrib.
  - Each card goes once its pages are read (`MULK_PAGES`, `KAHF_PAGES`).
  - `SurahMomentCard` sits with the moment cards on Home, and a tap opens the reader, counting.
  - Removed from the Qur'an tab (`SunnahCard` deleted). The "Surahs of the day" setting still switches it.
- **Bug: the page card's arrow didn't open the page.** The liquid glass's copy of the page swallowed taps (empty handlers). It now opens the page, and the arrow has its own press response.
- Cards drop the mushaf's ۞ mark (`cardText`).
- **Thin text fixed.** On the owner's Android 16 phone, every Inter label rendered at 400. The weights were set through `FontVariation` on one variable font, which newer Android ignores; Robolectric renders hid it.
  - Inter and Noto Sans Arabic are now one static file per weight (400/500/600/700), and Noto Serif Display is a static file at 82% width (`noto_serif_display_condensed`).
  - All were cut with fontTools and subset to the app's languages (Latin + Ext-A/B + IPA bits + Ext Additional + combining marks + punctuation; Arabic blocks for Arabic/Urdu), keeping kern/liga/mark/tnum/case/frac.
  - Fonts went from 1,991 KB to 1,198 KB. A scan of strings, code and assets found no characters lost.
- **Reminder for today card.**
  - Everything is centred on one axis: the heading "Reminder for today" and the Hijri date in sentence case, no tracking; the quote; the ornament; and the source in gold, with the credited site on its own quieter line.
  - The corners balance: the kind (a quote for a hadith, the mushaf for an ayah, a bulb for a fact) top-left, and Share top-right, in matching 36 dp glass.
  - `ReminderReading` changed, so the sheet's source line matches too.
- **No tracking, no forced capitals** anywhere: `Type.overline` is 12 sp sentence case with no letter-spacing, and the `.uppercase()` and positive tracking are removed across the UI and the share images. Arabic's explicit 0 spacing is kept.
- **Qur'an on Home:** `QuranTodayCard` shows the goal, today's count with a ring, and where to go on from. A tap reads on, counting. The mushaf loads off the main thread.
- **Qur'an in Insights:** an "Adhkaar" heading, then a "Qur'an" section with the reading streak, pages this month, through the Qur'an %, and the last 30 days as bars plus the best run (`QuranInsights`, tested).
- **Reader opening hint:** under the ring for 5 s, pointing at it: "Counting as reading · Just looking", or "Just looking · Count it". Renders `quran-27`/`28`.
- **Day reminders repeating** (fixed by a helper agent):
  - Event pools were used every event day (`epochDay % pool`), so Ramadan cycled 5 items. Event items are now placed once per Hijri year across their days, and other event days fall back to the everyday rotation.
  - 44 duplicates were removed via `tools/reminders/build.py` and `curation.json` (1231 → 1187 everyday items).
  - Ramadan 1448 now shows 29 different reminders, and the minimum gap is 350 days. `DayReminderRepeatsTest` covers it.
  - Open content questions are listed in the owner summary of 5 Dec.
- **R1 rewards and the reminder ladder: built 5 Dec** (the owner approved the plan: "implement it, we'll fix it as we go").
  - `data/Habit.kt` (tested): a day is *kept* when the enabled sessions are done and, if a Qur'an goal is set, some Qur'an that day (today: today's share). Keeping 7 days in a row earns a grace day (hold up to 2); a missed day uses one and the streak carries on. The streak everywhere (Home, Insights, widgets, session screen) uses it, through `rememberHabit`.
  - **"Your sky"** (the streak sheet): a star per kept day (graced days fainter), a moon that waxes with this Hijri month's Qur'an days, then tiles for Qur'an days and grace days, Today (Morning, Evening, Qur'an, "1 of 3 done"), and the next milestone, then the hadith of consistency (Bukhari 6464, Muslim 783). Render `quran-29-sky`.
    - The owner rejected the first version as congested. It was redone in three rounds: calm small stars that keep clear of the text and the moon, a true waxing moon, everything on one tile style, and the sky as the sheet's full-width header with the title in it (`GlassDialog(hero = …)`).
  - `session/HabitNudges.kt` (tested): 45 min before a session's time ends, if undone, "Keep your N-day streak" or "still open". At most 4 nudges a day, inexact alarms (request codes 150+). The morning after a missed day, the morning reminder says "Start again today".
  - **Comeback card** on Home after missed days. **Ramadan card** on Home from 9 Sha'ban to 3 Ramadan, if no Ramadan goal is set; it opens the goals.
  - The daily Qur'an notification says how far behind an even pace you are (`GoalMath.behind`) on goals with an end date.
- **Content (helper agent, 5 Dec):** every new item is verbatim from HadeethEnc/QuranEnc, sahih or hasan.
  - Friday 4 → 15 items, White days 3 → 4, Ramadan days 1–20 5 → 16, last ten 5 → 8, Dhul Hijjah 1–8 3 → 8.
  - Moved: hair and nails → 1 Dhul Hijjah; "when Ramadan comes" → day 1; "seek it in the odd nights" before those nights.
  - Open for the owner: raise the 400-character limit for event items (would add the core Friday hadith); 6 Sunan items without numbers; 62:10 and 2:198 allowed outside the rules; a scholar to review `tools/reminders/review.tsv` before launch.
- **Owner's review on the phone (5 Dec, night):**
  - Home's cards had uneven gaps: the comeback card added space below and the next card above. All the day's cards now sit in one column with one gap (`spacedBy(Space.m)`), and no card adds its own.
  - The streak pill hid at 0, so "Your sky" couldn't be found after a slip. It's always shown now (grey at 0), and the comeback card opens the sky too.
  - "Your sky" title uses the display serif, like the other headers. Faint uncounted stars keep the sky from being bare at 0.
  - The al-Mulk/al-Kahf card is now shaped like the moment card: the surah's Arabic name as its badge, and one line ("3 pages · a sunnah each night").
  - The Qur'an card's glass was milky on the night page. On a dark page it's now smoked glass, with a dim rim and gold at its foot (render `quran-30-tab-night`).
  - Session card before its window: the greyed-out "Opens tomorrow at 6:00 AM" button (with its clock jammed at the edge) and the "Best read from…" sentence said 6:00 three times. It's now one row: a clock badge, "Opens tomorrow at 6:00 AM", and "Best read until 8:30 AM". The button shows only when it can be pressed.
- **Loopholes (owner, 5 Dec night):**
  - Full screen could be closed with the X at once. A session the reminder opened (and a collection it holds) now asks "Leave your adhkaar?" with the streak and the hadith, and leaving takes a 5 s hold (`HoldConfirmDialog`, shared with the pause). Sessions opened by hand still close freely.
  - **Hidden skip** (owner: "so it doesn't feel like a jail"): hold the counter 1.5 s on a repeated dhikr, once said at least once. It skips the rest of that count, and the session still completes and records.
  - An audit agent found 19 issues. Fixed:
    - **Test kit replaced a live session.** A test never replaces what the reminder holds.
    - **Editing the end time or prayer times closed the window.** The closing time is fixed in `PendingSession` at start.
    - **Changing a collection's mode lifted Lockdown.** The mode is fixed at start.
    - **The collection X under Lockdown.** Now hidden, or hold-to-leave in Full screen.
    - **A manual start replaced a held collection.** It reopens the held one; Library's "waiting" now ignores collections and tests.
    - **Collections swapping each other.** A collection the reminder holds is busy.
    - **Stale screens recording later.** `complete` needs the matching pending session and records its date.
    - **Widget start carrying old counts.**
    - Pauses stay unlimited (the owner: a cap of 2 is too restrictive). Each still takes the 5 s hold.
    - **After a reboot, the window-end check is re-armed** (it was lost, so a session waited all day).
    - **Catch-up after a reboot** only starts a session whose time is still open.
    - **The install day** is neither missed nor a broken streak unless it was kept.
  - Still open from the audit:
    - split screen during Lockdown;
    - the clock-change trick around a break;
    - the streak recomputed from today's settings and goal for past days;
    - changing the date to fix a missed day;
    - lowering the Qur'an goal releasing its hold;
    - `commit()` on the main thread.
- **Adhkaar content (helper agent, 5 Dec).** Sources: the hisnmuslim.com API, HadeethEnc, the sunnah.com text (via the hadith-api) and QuranEnc, all verbatim. sunnah.com and dorar.net themselves were blocked.
  - Morning added: tahlil ×100 (Bukhari 3293, Muslim 2691) and istighfar ×100 (Bukhari 6307, Muslim 2702). Morning now has 21, evening 18.
  - 7 new collections: Night prayer 8, Ramadan 5 (includes Laylat al-Qadr), Dhul Hijjah 6, Travel 8, Worry and hardship 9, Rain and wind 7, Illness and healing 5. Everyday duas went from 14 to 10 (5 moved into the new collections, istikharah added).
  - **Owner's decision: include Hisn 80, 81, 89 and 98.** They were added with honest grading lines:
    - ushhiduka ×4 (Abu Dawud 5069; Ibn Baz hasan, al-Albani da'if);
    - ma_asbaha_bi (Abu Dawud 5073);
    - asbahna_fathahu (Abu Dawud 5084; the Arna'uts hasan, al-Albani da'if);
    - salawat ×10 (at-Tabarani, al-Haythami: one chain jayyid; Sahih at-Targhib).
  - Morning now has 25 items, evening 22. The evening vowels of Hisn 89 were added by the helper to match the morning, so they need proofreading.
  - For the owner:
    - The transliterations need proofreading.
    - Some translations use Thee/Thou.
    - The new titles aren't translated into ar/ha/ig/ur/yo.
- **Share cards redone (owner, 6 Dec):** the arch-and-crescent cards and their 3 looks are replaced by one card in the look of Today's "Reminder for today" (the owner's choice):
  - night glass lit warm from the top, with a fine rim;
  - a centred glass badge (a quote for a dhikr, the mushaf for an ayah), then the name, and in gold the count or "The Noble Qur'an";
  - the Arabic as the hero (up to 46 sp for short texts, the mushaf's script for an ayah), the meaning in the serif with balanced lines;
  - the gold ornament, the source in gold with the credited site on its own line, and "Adhkaar" at the foot.
  - The ayah share uses it too. Renders: `new-share-card-*`.
  - **Long texts** (Arabic plus meaning over 480 letters, e.g. Ayat al-Kursi) get a tall 9:16 story card, so the words stay readable (Arabic up to 30 sp, meaning at least 11.5 sp). It's shown at 80% width in the share preview.
- **Notifications list** given to the owner. Proposed additions, awaiting the owner's choice: milestones, Qur'an goal halfway/done, Ramadan and Laylat al-Qadr nights, Dhul Hijjah, a weekly summary.
- Still open from the reward plan: a short "essentials" version for comebacks (the owner picks which adhkaar), and a Ramadan look for the sky.
- **Goal:** Play Store test launch before Ramadan (about 8 Feb 2027).
- **Release 0.1.8 (6 Dec):** the owner asked to commit, put the new APK on the site and push. Commit on `quran-engine`, `main` fast-forwarded to it and pushed (the site and the update notice read from `main`).


**Builds:** use `./gradlew :app:installDebug` for quick checks (~1–2.5 min); the optimised `installBenchmarkRelease` (R8) took ~9 min at a 2.5 GB Gradle heap (raised to 4 GB, 5 Dec); use it only before a release or to judge smoothness. The owner finds 9 min too slow: check UI with installDebug.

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
