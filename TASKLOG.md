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
- **Share export fixed (owner, 9–10 Dec, after testing 0.1.8):** the exported image looked cut from a page: a rounded card with its corners showing as a box. A first try put the card on a backdrop with a margin; the owner said no: no outer container at all. Now the image is the card alone, a flat rectangle (no rounded corners, no rim) with its night colour edge to edge and the text on it, like the day card's export.
  - **Arabic & English / Arabic / English:** a choice of three glass pills in the share sheet, shown when both languages are there. Arabic only drops the translation credit and sets the Arabic bigger; English only drops the Arabic. Renders: `new-share-card-ayah-arabic` and `new-share-card-english`.
  - Ayahs whose translation has footnotes still share in Arabic only (the reader passes no translation for those).
  - Not yet installed: the phone wasn't connected.
  - The renders now capture the card alone (test tag `shareCard`), so `docs/screenshots/new-share-card-*` show exactly the shared image.
  - Owner: the big ayah Arabic "looks somehow". Tried Amiri Quran for ayahs: worse, its marks float in a row above the letters on Uthmani text. Reverted to Uthmanic Hafs; asked the owner what looks off.
- **Share Arabic smaller (owner, 10 Dec):** it read too big beside the rest. Now at most 30 sp for a short line with its meaning, 34 sp alone, 28 sp otherwise (26 sp on tall cards); +3 sp for an ayah, as the mushaf's face draws small.
- **Streak: one good thing keeps the day (owner, 10 Dec).** `Habit.kept`: the morning or the evening adhkaar, or some Qur'an while a goal runs (2 pages of 3 count). Was: every switched-on session and the Qur'an share.
  - **Part of a session counts** once its time has ended: one dhikr said in full marks it (`SessionState.partialFlow`, prefs key `partial`, set from the session screen's progress and the skip). While the time is open the reminders still ask for the rest.
  - A session read in part isn't called missed (no missed note, no missed card).
  - Home's `rememberHabit` now leaves out the install day unless it was kept, like `Habit.of`.
  - Test: `HabitTest.oneGoodThingKeepsTheDay`.
- **Slipping notification (owner, 10 Dec):** what the owner meant: after 2 days with nothing done, a notification that they're slacking. Added `HabitNudges.onLapseCheck`: a daily alarm (`ACTION_LAPSE`, an hour into the morning's time, noon with mornings off) that speaks on the 2nd, 3rd, 5th and 7th day with nothing kept, then weekly; firmer as it goes on (the 7th day quotes "the most beloved deeds... even if small"). If the adhkaar are kept but the Qur'an goal is left 2+ days, it speaks of the goal instead. Once a day at most. Test: `LapseTest`.
- **Slipping note tailored (owner, 10 Dec):** the words follow the days (2, 3, 4–6, a week, two weeks, a month), what slipped (adhkaar, Qur'an goal, or both) and the streak (held by a grace day, or just ended); days with two wordings alternate. `HabitNudges.words`, tested in `LapseTest`. Notifications stay in the panel (owner: don't self-destruct).
- **Owner's direction for engagement (10 Dec):** "like Duolingo": adaptive adhkaar driven by an algorithm from behaviour (owner leaves the algorithm to us); onboarding without "20 minutes" framing; users pick their essentials later; study behaviour on the phone (pauses, opened without the notification, hard adhkaar from touches); a weekly recap as tap-through story cards (like WhatsApp status / YouTube recap), re-viewable until the next replaces it; reports showing improvement week on week. Phased plan sent to the owner:
  1. Your pace (adaptive adhkaar). 2. On-phone behaviour signals. 3. Weekly recap stories. 4. Milestones and more.
- **Phase 1 built (10 Dec): Your pace, the rest, mending.** Not installed (phone not connected), not committed.
  - `data/Pace.kt`: `Pace` (priority order, essentials floor of 7 protection adhkaar, pure `step`: full set grows +1, +2 after 3 in a row, +3 after 7, extras count; 2 slips in a row → max(floor, max(half, managed+1)); `select` keeps usual order) and `PaceStore` (prefs `pace`; evaluates each past day once from history + recorded done/extra counts; `always` switch; `begin(Start)`).
  - Sessions, Home's hero ("12 of 25 adhkaar · growing"), its minutes and the Lockdown cover use `PaceStore.sessionItems`. User duas always included.
  - Completion offers "Read the other N · about M min", quickest first (`Pace.rest`), leave any time; extras recorded and grow the pace.
  - The reminder text says when the set changed (`Notifications.paceNews`): grew, lighter, or the complete adhkaar reached.
  - Onboarding step 1 "How would you like to begin?" (complete, recommended / essentials first / in between), no "20 minutes"; same choices + "Never make them lighter" in Settings › Your pace.
  - **Mending a streak** (`Habit.mend`/`withMends`): a streak of 3+ broken by up to 3 empty days comes back when the next 2 days are kept in full (morning and evening); once per 30 days; mended days count like grace days. Home card `MendCard`; the day-2 lapse note for an ended streak says it can be mended.
  - Tests: `PaceTest`, `HabitTest.aBrokenStreakCanBeMendedByTwoFullDays`. Renders: `onboarding-step-1`, `complete-rest`, `mend-card`.
  - Known gap: the lapse note promises a mend even when one was used in the last 30 days.
- **Phase 2 built (10 Dec): learning from behaviour, on the phone only.** Not installed, not committed.
  - `data/Behaviour.kt`: `SessionRecord` per morning/evening per day (prefs `behaviour`, ~120 days): opened by the reminder or by hand, minute the reminder rang (`SessionLauncher.begin`), minute reading began (first count), minute finished, breaks, done/total, where it stopped, skips, the person's word (`Feel`). Never taps or touch patterns.
  - `Behaviour.hard`: stopped at or skipped on 3+ days in 2 weeks → comes later as a set grows (`Pace.select(later)`), essentials excepted.
  - `Behaviour.reminderShift`: median gap ring→start over ≥5 of the last 10, ≥30 min and 70% one way → suggestion to move the reminder (offset in Prayer mode, time in Fixed).
  - `Behaviour.pausesOften`: breaks in 3 of the last 5 → suggestion "Lighter for a while?".
  - Home `SuggestionCard`: one at a time, "Move it / Make it lighter" or "Not now", then quiet 14 days.
  - Weekly check-in on the completion screen, "How was this morning? Easy / Just right / Too much": too much → next set a quarter lighter; easy → +2. Its reply says what will happen. The completion header shrinks when there's more below, so Done stays on screen.
  - Tests: `BehaviourTest`. Renders: `complete-check-in`, `suggestions`.
  - These records feed Phase 3 (weekly recap, Fridays after Jumu'ah, owner confirmed).
- **Phase 2 revised with the owner (10 Dec):**
  - The completion screen is completion only. Before it, a pop-up over the finished set (`AfterSetDialog`): a lit hero ("Your morning set is done · 8 adhkaar in 4 min"), "How did it feel?" as three icon tiles (after every session, owner's ask), and "Keep going?" listing the next 3 adhkaar by name with "Read these 3 · about N min", "All 13 · …", "Done for now". The rest is read 3 at a time, with the same offer between batches.
  - An answer is only noted. `Behaviour.verdict`: over the past week, answers plus sessions left halfway or missed (as "too much"); with 5+ signals and 60% agreeing → suggestion "Lighter … for a while?" or "Ready for more …?" (+2). Weekly check-in and immediate pace change removed.
  - Suggestion card redesigned: "For you" overline, serif question, a cross to turn it down, the change as one line of large numbers ("6:00 AM → 6:40 AM", "22 → 17 adhkaar · about 8 min, instead of 13") with a track of how far into the complete set, one button ("Ring at 6:40 AM", "Make it lighter", "Add them").
  - Renders: `after-set`, `suggestions`, `complete` (pure again).
  - Redesign after feedback ("misaligned", "too long", "feel tiles don't look like buttons"): everything centred; hero smaller (84 dp burst, 38 dp orb); the extra hint line dropped; the next three shown by their Arabic opening words (first 4 words, right-aligned) with a gold ×N, in a slim bordered box; feel tiles are raised glass (`GlassSurface` level 2, 64 dp, gold edge when chosen); "All 13 · 26 min" and "Done for now" sit side by side as glass buttons (`rest_offer_short`). Suggestion card reordered: title → numbers (from → to) + track → short reason → gold pill.
  - Then made two steps (user: "it should be multi-step"): step 1 "How did it feel?" + glass tiles + Next (disabled until chosen) / Skip; step 2 "Keep going?" + Arabic list + Read these 3 / All 13 / Done for now. Step dots under the hero, horizontal slide between steps. Steps adapt: no question in a test → straight to step 2; nothing left → step 1's button says Continue. Renders `after-set`, `after-set-chosen`, `after-set-next`.
  - Step 2 reworded (user didn't understand "Read these 3 / All 13"): title "Want to read a little more?"; hint "You read 8 today, and your day counts. 13 more are left from the full morning adhkaar, quickest first." (`rest_hint_morning/evening` plurals); an "Up next" label over the list; buttons "Read 3 more · about 1 min", "Finish all 13 · about 26 min", "I'm done for today". After 3 more, the same step returns with the next 3 and what's left.
- **Owner idea (10 Dec): "Screenshot detected, share instead"** on adhkaar and Qur'an pages. Possible on Android 14+ (`Activity.ScreenCaptureCallback`, permission `DETECT_SCREEN_CAPTURE`, no prompt). Queued after Phase 1.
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

## Phase 3: the Friday recap (2026-12-10)
- `data/Recap.kt`: `WeekRecap` (Friday→Thursday: days kept/graced/missed, last week's kept, mornings/evenings, adhkaar read incl. extras after a set, minutes from timed records, Qur'an pages vs last week, usual times, the dhikr paused on/skipped most ≥2×, streak + next milestone). `Recap.build` is pure; `Recap.friday` turns the week over at Friday's Dhuhr congregation + 60 min (Jumu'ah over); `current()` returns null for an empty week or one before the app.
- Notification: `ACTION_RECAP` alarm (scheduled from `AlarmScheduler.scheduleAll`), once per Friday, gentle channel, "Your week is here — 5 of 7 days kept · 12 pages of Qur'an. Jumu'ah mubarak." Opens `RecapActivity`; opening marks seen and clears the note.
- `ui/recap/RecapScreen.kt`: stories — bars across the top, tap right/left, hold to pause, 6 s a page, last page waits. Pages: cover, days, adhkaar, Qur'an, time, held, streak, close (hadith + Share my week → flat 4:5 `RecapShareCard`). Pages with nothing to say are skipped.
- Home: `RecapCard` first in the stack while new; `RecapRing` beside the streak pill all week (turning gold ring when new, quiet once seen) to open it again until next Friday replaces it.
- Strings `strings_recap.xml` (English only; other languages fall back). Tests `RecapTest` (turnover, build, pre-app week). Renders `recap-*`.
- Not yet: a settings switch to turn the recap note off; translations.
- Redesign (user: "basic", wants YouTube-recap polish, more stats, share to status): each page its own colour world with drifting glows and fine stars (`PageLight`); every element arrives in turn (`Rise`), numbers count up with a spring (`Count`), drawings drawn by a clock (`drawn`). Pictures: cover = the sun rising with the seven days as lights on its arc; days = ring of seven segments lit in turn; adhkaar = tasbih of 33 beads lit to the week's sets; Qur'an = a column per day rising, daily goal as a dashed line + goal bar (daily: met N of 7; other goals: % before → after); time = 24h dial, noon at top, sun/moon markers and the day's arc; NEW beyond = full days, adhkaar of the moment (collections), read past your set (extras); held = words arriving one by one in a halo; streak = breathing flame + road to the next milestone; close = ornament + hadith.
- Sharing: every page has a Share pill (captures the page with its light and a quiet "Adhkaar · dates" foot, no controls); "Share my week" sends a 9:16 status-shaped card (ring of days, three numbers, hadith).
- `WeekRecap` gained `pagesByDay`, `fullDays`, `collections`, `extras`, `goal: GoalWeek`. Renders: `recap-*`, `recap-share-card`.
- Months and years (user: Hijri months so Ramadan is its own; a year at the end of the Hijri year; "improvement over time, consistency"): `RecapKind { WEEK, MONTH, YEAR }`, `PeriodRecap` (was WeekRecap) with `buckets` (weeks of a month / months of a year), `longest` run, `hijriMonth/Year`. Hijri from `MoonSighting.hijriFor` (moon sighting or offset). Month told from 9:00 on the 1st of the next Hijri month (Ramadan's on Eid: "Eid mubarak"); year from 9:00 on 1 Muharram, through Muharram. New TREND page (month/year): line of each part's share of days kept, "You grew steadier / held steady / it dipped", "From 3 to 7 days a week" or "From 30% to 79% of days", longest run. Days: ring (week), calendar (month), twelve columns with Ramadan green (year). Qur'an columns per day (week, month) or per month (year). Share card per kind.
- Entry: the ring became `RecapPill` (same 28dp glass as the streak; gold + pulsing dot when new). First open after a recap arrives: `RecapArrival` dialog (glimpse of the days, Watch now / Later), once per recap (`announced_*`); Later shows `RecapTip`, a bubble pointing at the pill for 4.5 s. More than one waiting → `RecapChooser`. Home card removed. One alarm: the next of Friday-after-Jumu'ah or 9:00; one note per kind (`told_*`, `seen_*`). Tests: RecapTest month/year boundaries + trend.

## UX round: Ramadan mode, milestones, and more (2026-12-10)
- Owner approved: Ramadan mode, Friday al-Kahf, pick your essentials, milestone moments, eyes-free counting, one-time tips, smart re-entry. NOT the free tasbih. Owner: Ramadan mode must work every Ramadan, not only 2027. Al-Kahf should be from Friday morning, not Thursday night (already so: Home card Fajr–Maghrib Friday, reminder Friday morning).
- **Moon-sighting workflow:** every run fails in ~2 s with "The job was not started because your account is locked due to a billing issue" (GitHub Actions billing on the owner's account). Not a code bug; the app falls back to the calculated date + the user's Hijri offset. Owner to fix billing or disable the workflow.
- **Ramadan mode (done):** `data/Ramadan.kt` (phases EVE/SUHOOR/FASTING/IFTAR/NIGHT from the Hijri date, so every year; night of the last ten counted from the Maghrib before; Fajr/Maghrib calculated for the location when set, else the person's own times, said on the card). `ui/home/RamadanToday.kt`: first card on Home in Ramadan, a drawn scene (sky per phase, stars, swaying lanterns, mosque silhouette, sun/moon), the month as 30 lights, the countdown, both times with the next lit, the dua of the moment (iftar near Maghrib; Laylat al-Qadr in the last ten nights) opening `RamadanDuaDialog` (from the existing `ramadan` collection; share as card). Notes: suhoor 40 min before Fajr and the iftar dua at Maghrib (`ACTION_RAMADAN`, set from `scheduleCalendar`, switch `ramadanReminders` in Settings under Islamic calendar). First version was rejected by the owner as plain (dashed arc, repeated Home's sun arc); redesigned. Tests `RamadanTest`; renders `ramadan-cards*`, `today-ramadan`, `ramadan-dua`.
- **Ramadan card, second pass (owner: "can be less distracting"; check renders for flaws before showing):** stars few/faint and kept off the text; no moon over the words; no daytime sun (Home's sky already has it; sunset kept for iftar); lanterns smaller with short cords so they hang above the headline; only the prayer hall's windows lit; a faint horizon light at night so the mosque reads; the 30-dot row replaced by "Ramadan · day N" (no "of 30": a month can be 29); headline full width; shorter scene. Dua dialog: night melts into the dialog (no hard edge), one lantern, even spacing.
- **Third pass (owner):** lanterns back at their first (lower) positions; the problem was the dome, which looked flattened. Domes are now drawn as a mosque dome (taller than wide, swelling a little past the drum, rising to a point, finial and crescent) on a drum with a ledge; side and house domes the same shape. Domes are separate shapes (in one path their winding cut light seams). Headline kept to 70% width, clear of the lanterns.
- **Today page:** the collections grid is removed (owner: collections have their own tab, it made Today long). Today keeps only the collection the moment asks for (after salah, al-Mulk, al-Kahf).
- **Milestones (done):** `data/Milestones.kt` is now the one list (recap road and streak sheet use it). Moments: streak 7/30/40/100/200/365/each year (shown only while fresh, within 2 days), distinct Qur'an pages 50…500 and the khatm (604). First run marks everything already passed as seen. `ui/home/MilestoneMoment.kt`: full screen, number counts up inside a ring (a light per day / 30 juz arcs), meaning line, hadith, Share (picture without the buttons) / Alhamdulillah. Shown on Home after any recap arrival. Tests `MilestonesTest`; renders `milestone-streak`, `milestone-khatm`.
- **Your essentials (done):** Settings → "Your essentials" (`ui/settings/EssentialsScreen.kt`): tick the adhkaar that always stay in a session, even on a short day; "Recommended" chip on the defaults, "Use recommended" to go back. `Pace.floor/select` take the person's set (`PaceStore.essentials`, pref `essentials`); essentials rank first and are never cut. Test `PaceTest.yourOwnEssentialsComeFirstAndAlwaysStay`; renders `essentials`, `essentials-chosen`.
- **Eyes-free counting (done):** a stronger haptic every 33 (on counts of 99+) / every 25 (on 100+), never on the last count (that has its own); optional "Count with volume keys" (Settings and the session's reading sheet, off by default; `CountKeys` in `SessionScreen`, keys consumed in `SessionActivity` only while a session is counting). Test `CountMarkerTest`.
- **One-time tips (done):** `ui/components/Tips.kt` (`TipBubble`, `TipAbove` popup, `rememberTip`; each shown once, 5.5 s, tap to dismiss). Session: "Share any dhikr as a clean card" under the share icon (from the second dhikr); "Lost count? Hold the circle to move on" above the orb, only after the share tip has been seen, so two never show together. Reader: "Tap an ayah to see its meaning or share it" at the foot, below the page number. Recap bubble reuses `TipBubble`. Renders `session-tips`, `quran-27-reader-ayah-tip`.
- **Smart re-entry (done):** the pace already makes the set lighter after missed days, and the hero card already shows it, so the comeback card doesn't repeat a Begin button. After 3+ days away (`WELCOME_BACK_DAYS`) it becomes "Welcome back": no catching up, the adhkaar lighter for now and growing as they're kept, and al-Bukhari 43 ("Take on what you can keep; Allah does not tire until you do"; 6464 is already on the sky and the 7-day milestone). The morning reminder after a gap names the short set ("7 adhkaar this morning, about 4 min"). Render `comeback-cards`.
- **Al-Kahf Fridays in the recap (done):** `PeriodRecap.kahf` (each Friday in the stretch, al-Kahf read in full that day). Qur'an page: a row under the goal: week "Read", month a light per Friday, year "37 of 50 Fridays". Only shown when read at least once (never a count of misses). Test `RecapTest.alKahfIsCountedOnFridaysReadInFull`; renders `recap-quran`, `recap-month-quran`, `recap-year-quran`.
- **Owner's fixes:** essentials rows: uneven spacing and too-round corners → 20 dp corners, even 14 dp padding, a fixed title-row height, one Arabic line height (30 sp, centred), 10 dp between rows. Skip tip: the counter can't lose count, so it now says "To skip this one, hold the circle". Welcome back card "looked wrong" (hadith indented under the title with a hollow gap under the icon and a divider starting mid-card) → the hadith now runs full width as a quote with a gold rule down its side.
- **Small items (done):** the "streak ended" notification no longer promises a mend when one was used in the last 30 days (`Habit.canMend`, `lapse_ended_text_no_mend`). Settings → "Recap notes" switch (`recapNotes`, pref `recap_notes`; recaps stay in the app either way). Essentials Arabic cut at a whole word with "…" (letters counted without vowel marks). Settings render screen made taller (4600 dp): the language/reading captures had been failing since the page grew.
- **Translations (done, to be reviewed by native speakers):** all ~495 missing entries per language written for ar, ur, ha, yo, ig (one agent each). Hausa had 19 entries of Urdu from a shared scratch folder: caught by a script check, redone. Arabic break plurals given all six forms. Agents' "unsure" lists are for the reviewers (Hausa gender agreement in recap "%s na/ta baya", Igbo/Yoruba new terms, Arabic "حصاد" for recap, etc.). Renders `lang-<code>-essentials|comeback|recap-quran`.
- **Language polish from the owner ("still English words and letters"):** every number drawn on its own now uses the language's digits (`ui/components/Digits.kt`: counter orb, streak, milestone, recap numbers and chart labels, ×N). Recap dates in the app's language with its digits; date ranges isolated and the footer split into pieces so right-to-left text keeps its order. Non-Latin hero digits drawn in the language's UI font (the display face has no Arabic digits). Arabic UI lines no longer trimmed at the foot (Trim.Both cut ي/م/ع). Recap pages scroll rather than squeezing their last row when they can't fit.
- **Adhkaar content translated (owner: "titles and meanings, for review"):** `assets/i18n/{ar,ur,ha,yo,ig}.json`, 107 entries + 11 collections each, marked "Draft (AI-assisted), pending review" with `reviewedBy` empty. Arabic: titles and virtues only, meanings left empty (the words are the meaning); every screen that shows a meaning now hides an empty one (session, library, Ramadan dua and its note; share already did). Hadith in Arabic quoted in the original where sure, paraphrased ones listed for the scholar.
- **Fixes found on the way:** (1) the translation format had no evening meaning, so evenings would have shown the morning one: `translationEvening` added and used only where the evening words differ. (2) The English `ma_asbaha_bi` had evening Arabic (أمسى) but the morning meaning ("risen upon"): evening meaning added, in all languages. (3) Content language was read from the context a store holds, which on Android 12 and below (and after a switch) keeps the phone's language: now the language chosen in the app (`Languages.current`) comes first. (4) Essentials in Arabic: a title that is the dhikr's opening words no longer repeats them.
- **For the scholar/reviewers, from the agents:** long Qur'an passages written from memory (al-Imran at night, end of al-Baqarah, Ayat al-Kursi in Yoruba); English "evil and those who do evil" (toilet) vs الخبث والخبائث (male/female devils); English waking-at-night virtue says "forgiven", the hadith (al-Bukhari 1154) says answered; Qunut عافني as "pardon" vs well-being; Igbo "àjà" for the Eid sacrifice may sound like a traditional offering; virtues carry no hadith sources in any language.
- (old) **Translations gap:** ar/ha/ig/ur/yo have none of strings_essentials, habit, milestone, pace, quran*, ramadan, recap, shot (~600 strings each), plus a few missing in others. Asked the owner how to handle it.
- All seven approved features are built. Left: translations of the new strings; a Settings switch for recap notifications; the mend-text gap; trying it all on the phone.

## Screenshot → share a card (2026-12-10)
- Owner: when someone screenshots a dhikr or a Qur'an page, offer the clean share card instead. Asked "how do we know what they want to share / where?": Android only says *that* a screenshot was taken, never what of or for which app. So: a dhikr screen shares the dhikr on screen; a Qur'an page asks which ayah (tap one); the destination (WhatsApp status etc.) is chosen in Android's own share menu as before.
- `ui/share/ScreenshotNudge.kt`: `OnScreenshot` (Android 14+ `Activity.ScreenCaptureCallback`, permission `DETECT_SCREEN_CAPTURE`, install-time, no prompt; older phones: nothing happens), `rememberScreenshots()`, `ScreenshotNudge` (dark glass bar that drops in from the top 0.7 s after the capture so it doesn't clash with the system thumbnail bottom-left; tick haptic; gold Share; gone after 6.5 s). `ScreenshotPreview` flags for renders.
- Session (`DhikrSession`): Share opens `ShareSheet` for the current page's dhikr. Not shown on the completion screen.
- Reader: Share → pick mode ("Tap an ayah to share it" pill at the foot, ✕ or back or tapping the margin cancels); the ayah tapped opens its sheet with the share card already open (`AyahSheet(startSharing)`). Not shown while the ayah sheet is open.
- Strings `strings_shot.xml`. Renders `session-screenshot`, `quran-25-reader-screenshot`, `quran-26-reader-pick-ayah`.
- Not yet: on a real Android 14+ phone (needs the phone connected); the ayahs themselves don't glow during pick mode (the pill asks instead).

## Notifications, Ramadan sky, goal history (2026-12-10)
- **Owner's decisions:** build every proposed notification, the Ramadan look for Your sky, and goal history. Keep the current mushaf printing (1421). "Go to surah" on the 18 surahs whose heading sits at the foot of the page before: "whatever works" — kept as is (opens the first ayah's page, like Quran.com). Owner asked about Qur'an memorisation (it was on the "Later" list: memorising short surahs, hide-the-words review) — plan given, not built.
- **Last ten nights:** `Ramadan.Note.NIGHT`, 30 min after Isha (calculated, else the person's) on each evening that begins nights 21–30; the alarm carries which note it is (`EXTRA_NOTE`). Night 21 "The last ten nights begin" (Muslim 1175), odd nights "Night N: it may be Laylat al-Qadr" (al-Bukhari 2017), even nights (al-Bukhari 1901); each with the Laylat al-Qadr dua. Under Ramadan reminders.
- **Dhul Hijjah:** the 20:00 eve check now speaks the evening before 1 Dhul Hijjah: the best days, takbir/tahlil/tahmid, and hair and nails for those who will sacrifice (al-Bukhari 969, Muslim 1977).
- **Milestones and goals** (`session/ProgressNotes.kt`, Settings › "Milestones and goals", on by default): silent notes, each told once. A milestone reached and not yet seen, after a session is finished and at the 20:00 check (cleared when the moment is seen on Home). A Qur'an goal (not the daily habit, ≥4 pages) half read and done, as pages are counted.
- **Weekly summary:** already the Friday recap note; nothing new.
- **Bug fixed:** Ramadan notes used notification id 1009, the same as the habit nudges, so one replaced the other. Now 1013.
- **Your sky in Ramadan:** a teal night, two lanterns swaying between the title and the moon, Ramadan's kept days as gold stars, "Ramadan · day N" under the title, the hadith becomes al-Bukhari 38. Sky numbers now in the language's digits. Render `quran-31-sky-ramadan`.
- **Goal history** (`ui/quran/GoalHistory.kt`), redone twice after the owner's feedback ("very bad", then "a lot of space wasting"): totals on one line in the card's head, then a thread through every past goal: gold seal = finished, open ring = ended; name and dates on the left, pages (gold) or "38/60" on the right; four shown, "Show all N". Render `quran-30-goal-history`.
- Translations (ar, ur, ha, yo, ig) of every new string drafted, for review with the rest.
- Tests: `RamadanTest.theLastTenNightsHaveANoteAfterIsha`, `IslamicCalendarTest` (Dhul Hijjah eve), `ProgressNotesTest`. Not installed, not committed.

## Memorisation (hifz), 2026-12-10
- **Owner:** build memorisation, with its own system so what's memorised isn't forgotten, and a page with an archive of the surahs memorised.
- `data/quran/Hifz.kt`: `HifzSurah` (ayahs learned in order, memorised date, stage, due, reviews, lapses) and `Hifz` (pure): learn an ayah at a time; the last makes the surah memorised, due tomorrow; reviews climb INTERVALS 1, 3, 7, 14, 30, 60, 120 days when held ("Held it"), a stage down and back tomorrow with slips, from the start when forgotten (still memorised, never taken away); "I know it already" starts at stage 1 (review in 3 days); `strength` fades when a review is left. `HifzStore` (prefs `hifz`) with a review-reminder switch. Tests `HifzTest`.
- `ui/quran/HifzPage.kt`: totals, "To review today" (gold Review), "Learning" (progress, Continue), "Memorised" archive (two-column tiles: name in Uthmani, five strength marks, "Back in N days"; tap: memorised date, reviews, next review, Review now / Read it in the mushaf / Remove), Add a surah (picker, short surahs first; Learn it / I know it already), review reminder switch; empty state with four starter surahs and How it works. `HifzEntry` card on the Qur'an tab (after today's page). MainActivity hosts it like Your reading.
- `ui/quran/HifzSession.kt`: `HifzLearn` (Read with meaning → half the words → first letters (for ٱل words, through the letter after the lam) → from memory; blanks show their word for 1.6 s when tapped; I had it / Not yet; after each ayah from the 2nd, the last three recited together; the gold seal when the surah is whole) and `HifzReview` (every ayah with first letters, tap to check; Forgot / Some slips / Held it; says when it comes back).
- `session/HifzNotes.kt`: in the 20:00 evening check, one quiet note naming surahs due and not reviewed today; opens memorisation (`EXTRA_OPEN_COLLECTION` = "hifz"). Notification id 1014.
- Renders `hifz-01`…`hifz-09`. Strings `strings_hifz.xml`; translations drafted (ar, ur, ha, yo, ig) for review. Not installed, not committed.
- Later: memorised surahs in Your sky / milestones, memorising part of a long surah by page.

## Memorisation: recite aloud, buttons that look like buttons, 2026-12-10
- **Owner:** the starter surahs and blanks didn't look like buttons; wanted the user to recite and have it compared with the text (like Tarteel). Then: the review's bottom "is not nice"; what are the plus signs for?
- `data/quran/RecitationCheck.kt` (pure): `matched(expected, heard)` walks the ayah's words in order against what was heard (lookahead 3), comparing plain skeletons (marks, alif/hamza forms, tatweel stripped; ى→ي, ة→ه) with a small Levenshtein allowance. Tests `RecitationCheckTest`.
- `ui/quran/Listening.kt`: the phone's own speech recognition (no download): on-device on Android 12+ where there is one, otherwise the standard recogniser (may send audio to its provider and need a connection); ar-SA, partial results, restarts after pauses until every word is heard. Manifest `<queries>` for RecognitionService; RECORD_AUDIO asked on first tap.
- `HifzSession.kt`: `ReciteMic`, a full-width card (gold mic, "Recite aloud" / "Stop listening", a line with words heard), in the from-memory step and in review. Heard words turn green, the rest red once listening stops; success haptic when every word is heard. Hidden on phones with no recogniser. Blanks are raised and edged. Recall answers are tinted keys with marks (Forgot ↺ red, Some slips ◎ amber, Held it ✓ green).
- `HifzPage.kt`: starter tiles raised with a gold edge and a "Learn it" pill (replacing the plus sign).
- Renders `hifz-10`, `hifz-11`; translations drafted for the new strings. Not installed, not committed.

## Memorisation: recite in your prayers, goals and their report, 2026-12-10
- **Owner:** build "recite in your prayers" (our own angle, not Tarteel's); memorisation should be a goal with a report at the end.
- `Hifz.kt`: `HifzSurah` gains `prayed`, `prayers`, `held` (older records still read). `Hifz.prayed`: once a day; when a review has come it counts as one held. `Hifz.forPrayer`: two memorised surahs not due and not al-Fatihah, longest since a prayer first, then least firmly held (`HifzStore.forPrayer` keeps the day's picks still). `Hifz.Target` (the last ten, Juz 'Amma, Juz Tabarak), `HifzGoal` (target, started, optional finish date), `progress`, `nextFor` (learned from the last surah back), `pace` (ayahs a day), `report` → `HifzReport` (dates, days, surahs, ayahs, reviews, held, in salah). Store keeps the goal and goals reached. Tests in `HifzTest`.
- `ui/quran/HifzGoals.kt`: goal invite, goal card (progress, pace, next surah with Learn it/Continue), report card (seal, six figures, Set the next goal), goal dialog (target, finish in none/3/6/12 months, end goal), "In your prayers today" card (al-Bukhari 5033), goals-reached list (tap for its report). Due rows on the page get "Recited it in salah today". Surah details add Learned in and Recited in salah; the Memorised seal says how long it took; after a review, "Recite it in a prayer soon".
- Renders `hifz-12`…`hifz-15`. Translations drafted (ar, ur, ha, yo, ig); words to check by a native speaker: "goal", "reviews held", the hadith paraphrases, Urdu پارہ for juz. Not installed, not committed.


## Recitation checking experiment (Al-Ikhlas), 2026-12-10
- **Owner:** wants vowels and elongations checked, not only words; proposed comparing the user's sound to a reciter's within a "safety rail". No teacher flow (users often have none).
- Scratch experiment (scratchpad `recite/`, not in the app): 11 everyayah reciters aligned (DTW on self-normalised MFCC) to Alafasy with quran.com word timings; owner's recordings: correct (own voice, thin voice) and one with deliberate vowel changes and wrong elongations.
- **Sound rail (vowels):** correct recitations stay inside (no false alarms), but a vowel-only mistake (yalid in place of yūlad) is not caught; pairwise yalid/yūlad 22/26, margins 1–8%. Own-voice comparison flagged 2 words in the mistake take (yalid, yakun); ayah 1's vowel change missed. Vowels need a trained phoneme model (server or optional download); not tested yet. Chart `docs/experiments/recitation-rail.png`.
- **Timing rail (elongations):** each word's share of the ayah's sounded time against the reciters' spread. Correct takes in both voices all within |z| < 1.5; the mistake take flagged too long: as-samad (z 3.6), yūlad (3.9), lahu (5.9). "Too short" flags are mostly side effects of a neighbour being too long. Promising: light, on-device, independent of voice.

## Listen first, the length check (built, switched off), the vowel model test, 2026-12-10
- **Owner:** go ahead with "listen first" + the elongation check, and the vowel model test.
- **Listen to al-Husary** (on): `data/quran/ReciterAudio.kt` fetches al-Husary 64 kbps per ayah from everyayah.com (mirror fallback), cache in `cacheDir/recite`, 30 MB cap; MediaCodec decode to 16 kHz. `ui/quran/Reciting.kt` `ListenToReciter`: in learning steps before "From memory"; the word he is on lights gold (word timings from quran.com recitation 6, in the asset). Render `hifz-16`. Licence of the everyayah recordings still to confirm before release.
- **Timing rail asset** `assets/quran/recite.txt` (90 KB, 1,002 ayahs: al-Fatihah, al-Mulk to an-Nas): al-Husary word timings + each word's share of the ayah from 11 reciters. Built by scratch `recite/build_rail.py`. Reciter-against-others false alarms: 0.42% too long, 0.45% too short at z 2.5 (53,391 words).
- **Length check engine** `data/quran/Elongation.kt` (MFCC, banded DTW with free start and half-rate pooling for long ones, per-word shares vs rail, neighbour rule) + `Listening.keepSound` (Android 13+: our AudioRecord piped into the recogniser, recording kept in memory). Tests `ElongationTest` (7, synthetic formant voices). **Switched off (`Elongation.ENABLED = false`)**: on the owner's real recordings, aligned to al-Husary the stretch of yūlad lands on the word before (Python gives the same numbers, so it's the method, not the port), one false alarm on the thin voice, and the whole surah after a basmala lines up badly. The Alafasy-anchored experiment had caught as-samad, yūlad, lahu. Next: align to several reciters and combine, more recordings.
- **Vowel model test** (scratch, `facebook/wav2vec2-xlsr-53-espeak-cv-ft`, 1.26 GB, ~2.5× slower than real time on this laptop CPU): yalid/yūlad pairwise 26/26 (MFCC 22/26); spliced mistakes above every correct score in 10/13 voices (MFCC 0/13); owner's correct takes never above 0.93; ~3.6% of professional reciters' correct words over the edge; owner's real ayah-3 change missed. Server-only for now. Chart `docs/experiments/recitation-vowels-model.png`.


## Learning step redesign (Read it / Half / First letters / From memory)
- Content now starts under the session bar instead of floating mid-screen (only the "memorised" seal stays centred).
- Step header: title + "n / 4" + four step bars; one line of instruction; then one card holding the ayah (32 sp, centred), the meaning (Read it), and the reciter bar (play circle + word track) anchored in the card.
- Blanks are slim keys drawn round the letters' body, not full-line blocks; first-letter keys are taller so vowel marks stay inside. Line height 1.6 at the large size.
- Reciter label no longer flips to "Stop" (it turns gold while playing; the button says Stop for TalkBack).
- Renders: hifz-03…06, 10, 16.

## Lockdown: the last call, 2026-12-11
- Breaks aren't counted; one is offered only if it ends before the window closes. In the last minutes the screen still showed "Take a break", and tapping it opened a near-empty dialog ("Not enough time left").
- Now, once no break fits (checked every 15 s), the pill becomes a "Last call for today · No time is left for a break. Finish by 8:52 AM" card, faded in. No dialog. `break_no_time` removed; `break_last_title/text` and `session_lockdown_toast_last` added in all six languages.
- The back-button toast under Lockdown no longer points to a break when none is left.
- Renders: session-last-call, session-break-last.
- The Lockdown cover (BlockOverlay, over other apps) now shows the same last-call card when no break is left (`EnforcementService.lastCall()`); render lockdown-last-call.
- The Qur'an reminder's Pause with no pause left: a titled "Last call for today" dialog with Keep reading, instead of a bare line; render quran-pause-none.
- Owner: the extra card was bad UI. Now no container: on the cover the title becomes "Last call for today" and the caption "No time is left for a break. Finish by 8:52 AM, and other apps are yours again." (`block_last_body`, six languages); in the session the pill and caption become "Last call for today" (accent) and "…Finish by 9:07 AM."
