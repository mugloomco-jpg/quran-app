# State of the mushaf work - 15 Dec, night

Written after the typography session of 15 Dec. Read this before touching the page code.

**Read the last two sections (18:05 and 18:20) first. This file is a chronological record, and
three of its earlier parts are now known to be wrong:**

- the 17:35 section's claim that the residual 35px is "drawn ink overhanging the advance box" is
  disproved (18:05, and the run of 18:20 measures what it really is);
- the "Next job in detail: close each line on its measured ink" recipe is VOID: it is built on
  that claim, and its per-line shift would correct the symptom on the drawn line while the
  placement arithmetic stayed wrong;
- the "Where the page renderer stands" bullet that says words are placed by
  `TextLayoutResult.getBoundingBox` is stale: 1854404 reverted that and the page measures ink by
  rasterising the word (`WordInk`).

The state in one line: the line's ink span is inflated at its right end by about the first
word's advance, because the measured ink is in the wrong frame for a right-to-left word. The
18:20 section has the run's numbers and the arithmetic.

## Where the page renderer stands

- `MushafScreen.kt` draws the printed 15-row Madani table row by row from
  `assets/quran/pages.json` (604 pages, 8,820 rows, 77,429 words). Nothing re-flows text.
- The measure is the frame's innermost rule, 0.057 of the width, plus a 0.008 margin, so
  0.065 each side. The frame draws three rules (0.018, 0.051, 0.057); the opening is the
  innermost one, and measuring from the middle rule left the text 2.75px from the edge it
  was meant to clear.
- The ayah marker is the Uthmani ornate pair U+FD3E/U+FD3F with the number between the arcs,
  placed by ink, sized from its slot, and centred on its row's ink centre. The slot is 0.49
  of the row pitch, the print's own medallion share, measured on reference pages 120 and 144
  (52px medallion on a 106.5px pitch, inner field 37px).
- Words are placed by ink, and that ink is now read by painting the very `TextLayoutResult`
  the page hands to `drawText` and scanning its pixels (`WordInk.measure(layout, sizePx)`).
  Before that it was rasterised with `Paint.drawText`, and before that read from
  `TextLayoutResult.getBoundingBox`, which reported 206px of ink for a 71px word.
- `MUSHAF_SIZE_RATIO = 0.0390`. The typography test's measure, marker slot and gap floor are
  now derived from the page's own constants, and its optimum (0.03936, binding page 566 line
  1) is the same quantity the ceiling is measured on. The authority on whether the type fits
  is still `MushafPixelCheckTest`.

## The check

`MushafPixelCheckTest` renders all 604 pages twice, once as drawn and once with the Qur'an
text suppressed, and diffs them: any pixel that is ink in the page and not in its frame-only
twin is text, and its extent is asserted against the measure. This replaced an earlier
assertion that excluded the frame's columns from the ink scan, which made overflow into the
frame invisible - the fault the user named was reported green by it.

## Open, in order

1. Overflow. The diff test still reports text outside the measure. Buckets from the
   placement arithmetic on f0c0be6: 1 line at antialiasing distance, 7 lines that cannot be
   set to the measure at the gap floor (worst 19.9px, page 576 row 12), 6 outliers (worst
   70.7px, page 577 row 10, an 11-word line). That line needs looking at on its own: either
   the table really sets it that long, in which case it is a decision for the user and not a
   silent fix, or something in it is being added twice.
2. `MushafTypographyTest`'s hardcoded measure, as above.
3. Night mode. Page 585 has to be rendered in the night palette and looked at before it is
   claimed as working.

## Next job after the typography: playback stops when the phone locks

Reported by the user, and it predates this work. What the code does today:

- `AndroidManifest.xml` declares FOREGROUND_SERVICE, FOREGROUND_SERVICE_MEDIA_PLAYBACK and
  WAKE_LOCK, and `QuranPlaybackService` is a `MediaSessionService` with
  `foregroundServiceType="mediaPlayback"` and the MediaSessionService intent filter.
- `QuranPlayer` builds an ExoPlayer with `setWakeMode(C.WAKE_MODE_LOCAL)`, audio focus and
  `setHandleAudioBecomingNoisy(true)`, and builds a `MediaController` against the service's
  `SessionToken` in `ensurePlaybackService()`.

Read against media3 1.5.1's own source on 16 Dec, the earlier reading above was wrong and is
kept only so the mistake is not repeated. Playback being driven on the ExoPlayer directly is
*not* the fault: `MediaSession.Builder(this, forwarding)` wraps that same instance, so every
`play()` on it is a player event the session sees, and the foreground service is not something
the app asks for at all.

What the library actually does, from `MediaSessionService.java` and `MediaNotificationManager.java`
at 1.5.1:

- `MediaNotificationManager` builds its *own* MediaController per session (`controllerMap`,
  lines 87-99) and decides the foreground from it, not from any controller the app holds:
  `shouldRunInForeground` returns true when that controller has `playWhenReady` and the state is
  READY or BUFFERING (lines 187-194).
- On any `EVENT_PLAYBACK_STATE_CHANGED`, `EVENT_PLAY_WHEN_READY_CHANGED`,
  `EVENT_MEDIA_METADATA_CHANGED` or `EVENT_TIMELINE_CHANGED` it calls
  `onUpdateNotificationInternal`, which calls `startForeground` (lines 344-358, 218-219), and
  `startForeground` itself does `ContextCompat.startForegroundService(...)` (line 363).
- If that call is refused - Android 12+ when the app is in the background - it is caught and
  logged as "Failed to start foreground" and handed to `onForegroundServiceStartNotAllowedException`
  (lines 618-632). Playback then continues with no foreground service, and the app is frozen
  when the screen locks.

So on paper this app's wiring is enough, and the app cannot be blamed for the service not being
started: it never has to start it. What the app does have is a silent path - the controller it
builds in `ensurePlaybackService()` is never checked, never used and never logged, so nothing in
the app can tell a session that exists from one that does not.

That leaves three causes, and the code cannot separate them:

1. The foreground service is refused on the device. OEM battery policy is the common case, and
   Android 12+ refuses a foreground start from the background. Check: while the recitation
   plays, is there a media notification, and does
   `adb shell dumpsys activity services com.ahmed.quran` say `isForeground=true`?
2. Audio focus. The player is built with `setAudioAttributes(..., handleAudioFocus = true)`, so
   media3's own `AudioFocusManager` pauses on `AUDIOFOCUS_LOSS` and on a transient loss it may
   stay paused. Check: `adb logcat | grep -i audiofocus` around the lock, and whether playback
   resumes on its own.
3. The process is killed or frozen for another reason. Check the app's PID before and after the
   lock (`adb shell pidof com.ahmed.quran`).

The fix, in the order it should be tried, none of it touching the page:

- Start the service explicitly on the first play - `ContextCompat.startForegroundService(context,
  Intent(context, QuranPlaybackService::class.java))` - so the foreground no longer depends on
  media3 winning a race with an OEM policy, and register
  `MediaSessionService.Listener.onForegroundServiceStartNotAllowedException` so a refusal is
  logged instead of silent.
- Keep the MediaController the app builds and use it for play, pause and seek, so the app's
  commands travel the same path the notification's do, and log whether it connected.
- Only if those leave playback stopping: take audio focus out of media3's hands
  (`setAudioAttributes(attrs, false)`) and handle gain and loss in the app, so a transient loss
  ducks and resumes instead of pausing for good.

The device check is what decides it. Nothing here should be changed until one of the three is
confirmed, because two of the three fixes would not touch the fault.

## 16 Dec, morning: the measure comes from the print, not from our frame

Measured off the reference images (`SakinaDevGroup/mushaf-madani-cdn`, light, 1080x2160)
across pages 2, 3, 4, 50, 100, 144, 200, 300, 400, 500, 570, 577, 600, 604:

- The reference pages carry NO vertical frame rules. No column is non-background for more
  than half the page height at thresholds 200/220/240. The only furniture is the surah band
  and the ayah medallions.
- The print's text block: leftmost ink 0.0472 of the width (median of the fourteen pages),
  rightmost 0.9593. Outliers are single lines: page 577 at 0.0361, page 50 at 0.9648. The
  display page 2 is centred at 0.080..0.915 by design. So the print's measure is 0.912 of
  the width.
- Vertical: topmost ink 0.128-0.132 of the page height on ordinary pages, bottom 0.866-0.870.
  Ours starts at about 0.11. NOT changed: one change at a time.
- The print's tightest word gap on a dense line is 6-7px at 1080 width against a row pitch of
  110-140px, i.e. about 0.05-0.06 of the pitch, with common gaps at 0.08-0.14. Our gap floor
  is 0.09. Not changed.

What changed: the measure is now 0.0472..0.9593 of the width instead of the frame's inner
rule plus a margin (0.057 + 0.008), which was 28px per side narrower than the print and cost
every line 53px. The frame keeps three rules and all of them now sit outside the text: the
outer rule at 0.018, the band and its two edge rules between 0.020 and 0.040.

MUSHAF_SIZE_RATIO 0.03815 and WORD_GAP_FLOOR 0.09 are untouched.

Also fixed the same morning, and the reason the left end of the measure was crossed:
placeLine tiled each line by the words' INK widths, so every final letter's overhang into the
space between two words was counted as extra width and every word after it was pushed left.
Lines are now set by their advances and closed on the measure by the ink of their two END
words only (placeLineByInk). Before: 900+ rows with ink left of the measure, worst 45.14px.
After: 0 rows, worst 1.86px.

## 16 Dec, 12:30: the real frame fault, found

On page 585, 10 of the 16 text lines have ink past the measure's right edge (1182.8) and
several reach the page edge at 1232, clipped, 49px past the measure and 34px past the rule.
The ink is text: a letterform with its sweeping tail crosses the ornamental band.
Cause: placeLineByInk sets shift = left - lo, pinning the line's LEFT ink to the measure's
left and never clamping the right end, so a line whose natural span exceeds the measure
spills rightwards through the frame. On an RTL page that is the start of the line.
Why the harness never saw it: textInk() skips every column that is dark for nearly the whole
page (frameCol), and the page's right edge is such a column, so the worst crossings are
excluded before the max is taken. That is why worstRuleOverhangPx has been 35 on page 3 at
every size and every face while the render carried 49px lines on page 585 throughout.

Chosen ratio after the face and floor work: 0.03549 with Amiri and WORD_GAP_FLOOR 0.0559
(9627c17), the heaviest type the print's own spacing allows. Main has ruled: ship it, no
more tuning, then word-by-word verification, then the APK.

## 16 Dec, 13:20: the kashida over-fill, and where the ceiling stands

The lines that walked off the page were over-filled by the kashida step, not by the fit. It
computed the deficit, then asked each word for elongation coerced to at least one tatweel and
up to three per site, so a nearly full line could be filled tens of pixels past the measure.
With the old left anchor that overflow left through the right band and off the paper on 585.
Fixed in 186b3cd (cap by the deficit) and 970de6b (a tatweel can grow a word by more than one
tatweel, so the request is stepped down until the actual growth fits; a word that would
overshoot is left alone).

Effect, 186b3cd vs cce031c, ratio 0.03549, floor 0.0559: cannotFit 1,093 -> 272, outliers
10 -> 1, unclosable rows 2,023 -> still ~2,023 with the worst at page 2 row 3 needing a gap of
minus 14.7px and over by 93px. Those rows carry two or three ayah markers, and a marker slot
is rosetteSlot = 0.49 of the row pitch, about 65px each, which does not shrink with the type.
That is the current hypothesis for what still binds; it is not yet measured.

Placement is now anchored on the measure's RIGHT for RTL (placeLineByInk: shift = right -
inkMax) with a per-line close on the line's own gaps down to HARD_WORD_GAP_FLOOR 0.03, counted
in LineFit and written into the harness JSON as linesSqueezed / tightestSqueezeGapPx /
unplaceableLines. The ink scan no longer skips the page-edge column.

eb4270d puts the type back to 0.03674 to measure the ceiling on a clean page.

CI: runs from 13:15 to 13:22 (970de6b, its retry, eb4270d, and eb4270d's retry) all completed
in 2-3 seconds with no steps and no runner. The same workflow built and tested normally at
13:02-13:12. This is GitHub failing to start jobs, not the build.

## 16 Dec, 13:40: parked on GitHub billing

GitHub will not start jobs on this account: the check-run annotation says recent account
payments failed or the spending limit needs raising. Main has put two routes to the user -
make the repo public (public repos get free Actions minutes) or fix Billing - and told me to
stop retrying and park. No wake is set; work resumes on main's word.

State of the tree, ready to run the moment a job starts: eb4270d, Amiri, MUSHAF_SIZE_RATIO
0.03674, WORD_GAP_FLOOR 0.0559, HARD_WORD_GAP_FLOOR 0.03, right-anchored lines, kashida
over-fill stepped down, page-edge column scanned. The first run on it answers two questions at
once: whether the unclosable rows are gone, and what the ceiling is (0.03674 * typeScaleNeeded
if they are not, a step up if they are).

## 16 Dec, 17:35: the repo is public, CI runs again, and the size is not what binds

Repo flipped to public at 17:20 on the user's word (main relayed it): no keystore, .env,
google-services or key material in the tree or in any of the 225 commits; signing only ever
through Actions secrets. History untouched. Public repos get free Actions minutes, which is
what unblocked the runs - GitHub had refused to start jobs on the billing limit.

With the kashida over-fill fixed (186b3cd, 970de6b) the harness fit test is clean at last:
at ratio 0.03674 and again at 0.0325 it reports typeScaleNeeded 1, cannotFit 0, outliers 0,
antialias 0. But the renders still carry ink outside the measure: worstRuleOverhangPx 35 on
page 7 with ink at x=0, and page 585's line-end tail across the inner rule.

That 35px has not moved across 0.03815, 0.03674, 0.03549, 0.0325, two faces and both
anchors. A number that survives a 15 percent type change is not a fit number.

> **VOID, 16 Dec 18:05 and 18:20.** The sentence that stood here - that the 35px is "the drawn
> ink overhanging the advance box the line is anchored on" - is wrong. Nothing is drawn
> outside the measure: the line is PLACED outside it, because the ink bound it is placed by is
> inflated at the right end by about the first word's advance (131px on page 8 row 8, a row with
> no marker). Page 7's ink at x=0 is the same fault seen at the other end, not a separate thing.
> See the last section.

Next job, and the last real defect before the pages go to main's eyes: close each line on its
measured ink instead of its advance box (the per-line ink correction main chose on 15 Dec),
then measure the ceiling upward from 0.03674 rather than downward, then the page 585 crops,
the page 3 panel beside the print, and only then the word-by-word check.

b52015b (0.0325) is a measurement build, not a candidate.

### Next job in detail: close each line on its measured ink

> **VOID - do not do this.** Written on the disproved premise that the drawn ink overhangs the
> advance box by a few px. The real inflation is in the measured ink bound itself (18:05, 18:20),
> so shifting each line by its own overhang would move the drawing to hide a placement that is
> still computed from a wrong width, and the next page would carry the same fault. The
> replacement is in the last section.

Where: `MushafScreen.kt`, `DrawScope.drawLine`, right after `val placed = placeLineByInk(...)`
and before the `placed.forEachIndexed { i, word -> drawText(...) }` loop. Everything needed is
already in scope there: `inkRects` (WordInk.measure per word, the drawn ink), `inkLefts`,
`inkRights`, `slot`, `markers`, and the `placed` list whose entries carry `left` and `width`.

What to do: the line is placed so its advance boxes land on the measure. The drawn ink of the
end words overhangs those boxes by a few px, which is what still crosses the rule. So measure
the line's real ink after placement, and shift the whole line by the amount it sticks out:

  first = placed.first()  // rightmost word, RTL
  last  = placed.last()
  inkRight = first.left + inkRights[placed.indexOf(first)]
  inkLeft  = last.left + inkLefts[placed.indexOf(last)]
  overRight = inkRight - right
  overLeft  = left - inkLeft
  correction = when {
      overRight > 0f -> -overRight          // pull the line left, back inside the measure
      overLeft  > 0f -> overLeft            // push it right
      else -> 0f
  }
then add `correction` to every word's `left` (and to `markerCenterX`) as they are drawn, the
same way the existing `val shift = 0f` is applied.

Then, in `MushafPixelCheckTest`, keep the page-edge column scan as it is (it must stay on),
and read `worstRuleOverhangPx`: it should fall to 0 or 1. If it does not, the correction is
being computed from Paint ink that Compose disagrees with, and the next step is to bake the
per-line correction from the diff mask the harness already produces (one number per line,
measured off the render, not a constant).

After that passes on all 604 pages: raise MUSHAF_SIZE_RATIO from 0.03674 in 2 percent steps
until the rendered overhang leaves 0 again, and report that size as the ceiling. Then the page
585 crops at 6x on both edges, the page 3 panel beside /downloads/panel-ref-p3.png, and only
then the word-by-word check.

Runs: the workflow is `screens.yml`, dispatch it with
  curl -X POST -H "Authorization: token $T" -d '{"ref":"main"}'
  https://api.github.com/repos/mugloomco-jpg/quran-app/actions/workflows/screens.yml/dispatches
The artifact is `screens`; the report JSON is inside
`reports/tests/testDebugUnitTest/classes/com.ahmed.quran.MushafPixelCheckTest.html`, starting
at `{ "pages"` after HTML unescaping. First cold run on a fresh runner can fail resolving the
KSP plugin; a rerun clears it.

## 16 Dec, 18:05: the premise in the section above is wrong, and here is the proof

The 35px is not drawn ink overhanging an advance box, and it is not a fitting
failure that a per-line shift could correct. It is the line's right-end ink bound
being inflated, which sets the line wider than the measure and then throws its
left end off the paper.

The page now prints its own placement arithmetic for four named rows (label
`INKDBG` in the test report). Run 49839225651, three of them:

| row | words | markers | advance sum | span at zero gap | needGap | gap used | span | measure |
|-----|-------|---------|-------------|------------------|---------|----------|------|---------|
| p7 r14 | 11 | 1 | 978 | 1172.2 | -4.76 | 3.93 | 1211.5 | 1124.6 |
| p8 r8 | 8 | 0 | 1066 | 1201.0 | -10.9 | 3.93 | 1228.5 | 1124.6 |
| p19 r4 | 10 | 0 | 1053 | 1177.0 | -5.82 | 3.93 | 1212.4 | 1124.6 |

Page 8 row 8 carries no ayah marker, so its span at zero gap must equal the
advance sum, 1066. It came out 1201: 135px too wide, all of it at the right end.
That drives needGap negative, pins the gap to HARD_WORD_GAP_FLOOR and places the
line 104px wider than the measure. All 900 left overflows have this shape, and
`shortLines` (6770 of 8820, worst 531px) is the same arithmetic seen from the
other side, not a separate cosmetic fault.

Where the inflation came from: `TextLayoutResult.getBoundingBox`, tried in
62963ab. It is not the glyph ink - it reported 206px of ink for a 71px word - so
it must not be used for the end anchoring. 1854404 reverts it and anchors on the
rasterised ink (WordInk) again, which is the only figure that has matched the
render: p7 r1 measured 1.9px of left bearing against 2.5px drawn, p7 r9 measured
-4.1 against -3.2 drawn.

Also worth knowing before the next pass: `TextLayoutResult.size.width` is what
the line is tiled by and it is an Int, so per-word rounding is at most 1px; the
ink arrays are the ends' correction and nothing else. `placedSpanPx` in
MushafLineMeasure is the width the placement computed, `drawn` in the report's
overflow rows is the width the pixels show - compare those two first on any row
that misbehaves.

Nothing is shippable: page 7 row 14 has its last word sliced off at the paper
edge (ink from x=0, word placed at x=-24.7) and page 7 row 15 is drawn centred,
690px wide on a 1124px measure, on a page whose print runs mid-sentence.

Next: read run 49840451557 (1854404). If worstRuleOverhangPx is 0 or 1, go to
the ceiling step; if it is still 35, the remaining inflation is not the ink bound
and the INKDBG lines say which figure moved.

## 16 Dec, 18:20: run 49840451557 (1854404) - the revert did not move the inflation

1854404 reverts the getBoundingBox ink and anchors on WordInk, the rasterised ink. Its run
(49840451557, run 236) finished at 16:08:18Z with BUILD FAILED, and it is a failed assertion,
not a compile failure: 41 tests, 2 failed,
`MushafPixelCheckTest.everyPageOfTheMushafIsSetToTheMeasure` at line 762 (edge or gap
violations) and `MushafTypographyTest` at line 194.

The four numbers, read together:

| number | value |
|---|---|
| worstRuleOverhangPx | 35, page 7 (ink x 0..1182, rules 34..1198) |
| unplaceableLineCount | 2512 |
| linesSqueezed | 1346 |
| shortLines | 3511 of 8820, on all 604 pages, worst shortfall 531.8px (page 2 row 8) |

35 is not 0 or 1, so the end anchoring is not honest yet. Everything else that was clean stays
clean: 6236 markers, worst offset 0, none off their row; page 1's lines still come apart.

The placement-derived buckets are all 0 (antialias 0, cannotFit 0, outliers 0, typeScaleNeeded
1) and they are not evidence of anything here: they are computed from the same inflated span.

### The inflation survived the revert

INKDBG from this run, beside the same rows on 658db78 (getBoundingBox):

| row | words | markers | advSum | span0 now | span0 then |
|---|---|---|---|---|---|
| page 7 row 13 | 11 | 1 | 978 | 1171.18 | 1211.5 |
| page 8 row 8 | 8 | 0 | 1066 | 1197.0 | 1201.0 |
| page 19 row 3 | 10 | 0 | 1053 | 1176.0 | 1212.4 |

(The 18:05 table called these rows p7 r14 and p19 r4; the harness labels them row 13 and row 3.
Same rows, one row apart in the label - do not go looking for a missing line.)

Page 8 row 8 carries no marker, so its span at zero gap must be its advance sum plus the two end
bearings: a few px. It is 1197 against 1066, and it was 1201 under getBoundingBox. Four px of
change. So `TextLayoutResult.getBoundingBox` was not what inflated the span: both figures are
the same number read from the same wrong frame.

### What the arithmetic says the frame is

> **Superseded 18:35.** The frame error below is real as a description of what a right-aligned
> measurement would do, and it is not the fault: the page was already measuring in the frame it
> draws in, and the span was inflated by one word counted twice in the placement's step. Read the
> 18:35 section at the end of this file instead.

`span0 = inkMax(0) - inkMin(0)`. On page 8 row 8 the print gives `inkMax(0) = 204.93` and
`inkMin(0) = -992.07`. With the first word's pen at 0, `inkMax(0)` IS the first word's ink right
offset: 204.93px for a word whose advance is about 205. And `inkMin(0)` is exactly the last
word's pen, -992.07 = 1066 - 74, i.e. the last word's ink left offset contributes 0.

So every word's ink is being reported as [0, advance] instead of [-advance, 0]. That is what
`android.graphics.Canvas.drawText(String, x, y, paint)` does with a right-to-left word: with
`Paint.Align.LEFT`, the run is anchored at its LEFT edge, so the word occupies [x, x+advance]
and the ink the rasteriser sees lies to the RIGHT of the pen origin. `placeLineByInk` assumes the
opposite - a word's ink hangs to the LEFT of its pen origin, which is where it is on the page.

The same arithmetic closes on the other two rows:

- page 7 row 13: 169.0 (first word) + 978 - 40 (last word) + 64.18 (the marker slot) = 1171.2 = span0.
- page 19 row 3: 163.9 + 1053 - 40.9 = 1176.0 = span0.

That is the 135px the 18:05 section found at the right end of page 8 row 8. It is why `needGap`
comes out negative (-10.34 on that row), why the gap is pinned to the hard floor, why the line is
placed 100px wider than the measure (span 1224.5 against 1124.6) and why the drawn line, whose
real ink is narrower, then ends short at the left. The 3511 short lines and the 2512 unplaceable
lines are this one fault counted from its two sides.

`getBoundingBox`'s "206px of ink for a 71px word" is the same thing again: Compose reports a
word's box in the layout's own [0, width] space, which is the left-anchored frame too.

### Next, in this order

1. Measure the ink in the right-to-left frame: `paint.textAlign = Paint.Align.RIGHT` in
   `WordInk.measure` (or subtract the advance from both bounds), so a word's ink comes back as
   [-advance + bearing, +bearing].
2. Do not trust it on the strength of this arithmetic alone. Print, for the four INKDBG rows,
   each word's advance, inkLeft and inkRight. If the frame is right, inkLeft is near -advance and
   inkRight is a few px, `span0 - advSum` on page 8 row 8 falls from 131 to a few px, and needGap
   is positive.
3. Then the numbers that matter: worstRuleOverhangPx 0 or 1, unplaceableLineCount 0, shortLines
   down to the lines the print itself leaves short, linesSqueezed sane.
4. Then the ceiling. The tree is at MUSHAF_SIZE_RATIO 0.0325 (b52015b, a measurement build), not
   0.03674. At 0.0325 page 8 row 8's advances alone total 1066 against a measure of 1124.6, so
   that row cannot be set to the measure at any size above 0.0325 x 1124.6/1066 = 0.0343, however
   honest the ink bound becomes. A clean fit at 0.03674 must not be read as available room: this
   row puts the ceiling near 0.0343, and the ceiling step should find it from the advances.

## 16 Dec, 18:35: the ink frame was a red herring - the span counts one word twice

Two runs settle it, and the second one is mine, so it cost a cycle to learn.

Run 49842765370 (02abcc5) measured each word's ink RIGHT-aligned, so every rect came back as
[-advance, +bearing] instead of the box the page draws the word in. The result is a clean
whole-word shift: every line moved right by about its first word's advance and was clipped at
the page edge (ink x 0..1231 on page 2, rightOverflows on 8,820 rows, all at x=1231), while
every line came up short at the left (shortLines 8,820 of 8,820). `violation-page-2.png` from
that run shows it: the words of each line are correctly spaced among themselves and the whole
line is shoved right until the first word leaves the paper. A bearing cannot do that; one
advance can.

So the page draws a word into the box whose LEFT edge it is given, ink filling [x, x+advance],
and `placeLineByInk` was already reading the ink in that frame (inkLeft ~0, inkRight ~advance).
The ink was never the fault. What is wrong is the STEP: the line advanced by the PREVIOUS word's
advance instead of the current one's.

    boxLeft[i] = boxLeft[i-1] - advances[i-1]   // wrong, up to 02abcc5
    boxLeft[i] = boxLeft[i-1] - advances[i]     // fixed 16 Dec, 18:35

Each word is drawn at its box's left edge with its OWN advance, so stepping by the previous
word's advance leaves every neighbouring pair overlapping or gapped by
advances[i] - advances[i-1] and makes the line's span `advances[0] + advanceSum - advances[last]`.
On page 8 row 8 that is 206 + 1066 - 71 = 1201, against an advance sum of 1066: the 131-135px
"right-end inflation" three sessions chased through getBoundingBox, the ink measurement and the
size ratio. It is one word counted twice. That is also why the number did not move when the size
or the face changed by 15 percent, and why both ink APIs agreed with each other - they were
measuring the same boxes, and the arithmetic around them was wrong.

It explains the two-sided symptom exactly. A row whose first word is longer than its last gets
span0 > advanceSum, so its gap is squeezed to the hard floor and the drawn line runs off the
LEFT of the paper (the ~900 left overflows, page 7's ink at x=0). A row whose first word is
shorter gets span0 < advanceSum, so its gap is over-spread and the drawn line comes up SHORT at
the left (the 3,511 short lines). Same bug, both signs.

With the step fixed, at 0.0325, page 8 row 8 is 1066 of advances against a measure of 1124.6 and
needs a gap of 8.37px, above the 7.32px floor. The row that was quoted all evening as proof the
type was too big fits.

Ceiling, for the step after this: advances scale with the size ratio, so a row totalling 1066 of
1124.6 at 0.0325 cannot be set above 0.0325 x 1124.6/1066 = 0.0343, whatever the ink says. The
ceiling has to be found row by row from the advances.

`WordInkTest` now holds the box frame (ink within [0, advance]), so the next reader cannot
quietly re-measure in the pen frame.


## 16 Dec, 19:30: the type was set 16 percent too small, and the ceiling is measured

The ceiling is not an ink figure and not a post-kashida figure. Kashida fills a line to the
measure by design, so `advances.sum()` - and therefore `naturalAtFloor`, and the first version
of the fit-load field added at 19:25 - is always about the measure: it read 0.9934 of the
measure at 0.0325 and would read the same at any size. That is the number that made 0.040 look
unreachable, and it was wrong.

Measured from the fonts themselves instead: HarfBuzz shaping over the app's own page data
(natural advances, no kashida), against the page's geometry (measure 1124.6px, rowHeight
131.0, slot 64.2, floor gaps 0.0559 of the pitch):

| face and size | fullest row | binding row | rows over the measure |
|---|---|---|---|
| Amiri 0.0325 | 0.860 | page 577 row 10 (11 words, 3 markers) | 0 |
| Amiri 0.0400 | 1.013 | page 566 row 1 (11 words, 1 marker) | 2 of 8,820 |
| KFGQPC Hafs 0.0400 | 1.032 | page 123 row 8 (10 words, 1 marker) | 2 of 8,820 |

Largest ratio at which every row still fits: Amiri 0.0394, KFGQPC Hafs 0.0386.

So the page had 16 percent of headroom that nothing was using, and the old 0.0325 was the fit
measured with the placement counting one word twice.

Main's decision, 16 Dec 19:30: Amiri stays; `MUSHAF_SIZE_RATIO` 0.0325 -> 0.0390, one percent
inside the 0.0394 ceiling so a device that rasterises differently cannot tip the fullest line
over; and `MushafTypographyTest`'s optimum is re-derived from the natural width so it stops
recommending 0.0325.

How small the page has been reading: measured off the print's own images for pages 3 and 585,
its line ink is 0.083 of the page width against our 0.067 at 0.0325, so his page reads about
19 percent larger. At 0.0390 ours is 0.081: the print's size.

### The face question, answered and closed

The repo already bundles KFGQPC HAFS Uthmanic Script v2.2
(`app/src/main/res/font/uthmanic_hafs.ttf`), which is the print's own family. Its licence
travels inside the font (name table, ELECTRONIC END-USER LICENSE AGREEMENT): permission, free
of cost, to use, copy and distribute, on condition that the font is not sold, modified,
altered, translated, reverse engineered, decompiled, disassembled or reproduced, and it comes
AS IS. Shipping it in a free APK is use and distribution, not sale; the practical obligations
are not to subset or convert the file, and to ship the licence, which the font carries itself.

It is missing one character of the 72 the page data uses: U+0622 (alef with madda above), in
three words, pages 568, 587 and 602. The face has U+0653 (madda above), so those words can be
written as alef plus madda at draw time; left alone they fall back to a system font.

Not adopted. Amiri is OFL 1.1, complete for the text, and fits slightly larger (0.0394 against
0.0386), so switching would buy the print's letterforms at a cost in size and in three words
that need normalising.

`MushafTypographyTest` was also carrying two stale numbers of its own: a marker slot of 0.67 of
the pitch where the page uses 0.49, and no gap floor in its room. Both are fixed; its optimum
is now the same quantity the ceiling above is measured on.

## 16 Dec, 21:00: the block lands where the print's ink lands, the ink model changes nothing, and the text is zero

### The block now starts where the print's ink starts

Two steps. The first put the block at the print's 0.130 of the height minus the median rise
from baseline to ink top (0.767 of the type size) minus 0.78 of a row: it moved the block
16.4px and landed the ink at 0.1126-0.1238 of the height, still 3 to 42px high. The second
added the mean 21.7px (0.0081 of the height) by which our tallest ink overshoots that median
ascent, measured against six print pages with no surah cartouche (25, 84, 200, 280, 454, 585).

Measured after both (run 49873490626): first line's ink top 0.1208-0.1313 of the height
against the print's 0.1231-0.1319, i.e. inside the print's own 40px spread. Foot: our last
line's ink ends at 0.8462-0.8578, the print's at 0.8634-0.8704. The 38-45px difference is two
thirds page shape - our ink band is 0.0367 of the height against the print's 0.0440, because
the type is sized from the width of a proportionally narrower page - and one third the tallest
glyph differing page to page. Not chased: Main's call, 16 Dec, is that a per-page correction
would make neighbouring pages differ in a way the print never does.

A trap worth writing down, because it made a crop look at the wrong row and a good page look
bad: the line index in `pages.json` is not the visual row. A page that opens with empty lines -
every page whose first row is a surah header, or whose text starts lower - has its text on a
later visual row than the index suggests. Page 585's block starts at 434.84 (0.163 of the
height) rather than 303.86, and its data line 8 is not its visual row 8. Always take the block
top from `perPage.inkTop` and count rows from there, and check a crop against the page's own
word list before reading anything into it.

Read `perPage.inkTop` in the report carefully: it is the BLOCK top (min over the page's rows of
baseline - 0.78 * rowHeight), not the top of the ink. The ink top is blockTop + 0.78 *
rowHeight minus the rise of the tallest glyph on the line, about 67px at this size for a tall
alef with its marks. That is why the first attempt read as "no change" when the block had
already moved.

### The ink model was not the cause of the 513 short rows

`WordInk` now measures a word by painting the same layout the page paints (e46c6be). It changed
nothing measurable: `shortRowsOther` was 513 before and 513 after, and the row-level figures
behind it are identical to seven decimals (page 52 row 4: model places the last word's box at
58.28, the band reads the ink at 76, span 1122.6 against a drawn 1105). So Paint and Compose
agree about the ink, and the earlier diagnosis - that the two engines disagreed by 14-20px on
kashida-filled words - is wrong.

What the numbers pointed at was the check's own row band: `measureBand` scanned from 0.36 of a
row above the baseline to 0.12 of a row below it, so a waqf mark at the end of a row's leftmost
word - which sits higher than that - was invisible to it, and the row read short by that word's
width.

Settled on 16 Dec by dumping pages 52 and 115 and measuring the same rows both ways. Page 52
row 4: left ink at x=76 in the check's band, at x=58 over the full row, against a measure of
58.2. The only ink at x=58 in that row lies between 0.48 and 0.64 of a row above the baseline -
the waqf mark, and it is the leftmost thing on the line. Page 115 rows 3 and 5 are the same.
So the ink was on the measure all along and the instrument was looking below it.

The band now runs from 0.70 of a row above the baseline to 0.20 below (96ae47c): 0.70 clears the
row above's descenders, which reach about 0.75 of a row above this baseline. `shortRowsOther`
fell from 513 to 3 on the next run, and those three are rows 5, 6 and 7 of page 1 - the display
page, whose lines are centred on purpose. Nothing else moved: violations 0, unplaceable 0,
markers 6,236 at worst offset 0, worstRuleOverhangPx -14, minGapShare 0.0468 at page 84 row 10,
rowsBelowFloorShare 0.

That closes the last measurement question on the pages. There was never a page fault here; the
513 were the check reading the wrong slice of the row.

### The text is zero: every word on all 604 pages matches the canonical Uthmani Madani text

The word-by-word check compares the page data against the canonical text word for word, in
order, with the ayah markers as the verse boundaries. Result over the 604 pages: 6,236 markers,
every one present, in canonical order, none repeated, no verse out of place; 77,429 words on
the pages against 77,433 in the canonical text, and zero written-form differences after the fix
below. Nothing added, nothing missing, nothing substituted.

Fifteen words differed and are now set to the canonical form (5fa309e):

- 80:25, page 585: bare alef where the book has a hamza (the word anna).
- 11:13, page 223: bare alef for the wasla, and a plain alef for the alef maqsura with its
  superscript alef.
- 70:1, 82:1, 108:1, pages 568, 587 and 602: the precomposed alef-with-madda U+0622 where the
  canonical text has alef plus the combining madda U+0653. Same glyph, different encoding.
- Ten more differed only in the byte order of shadda and its vowel, which draws identically.

All fifteen were set to canonical, not only the five substantive ones: a mushaf should not
carry a difference that only a normalisation hides, and a future check should not flag five
words on a book that goes to people.

`tools/verify_quran_text.py` could never have caught these: it strips the diacritics and
unifies alef, yeh and teh-marbuta forms before comparing, which erases exactly the difference
between a bare alef and a hamza.

Known data shape, written down so it is not rediscovered: four tokens hold two words each with
a space inside the token - "بَعْدَ مَا" on pages 27, 177 and 254, and "إِلْ يَاسِينَ" on page
451. They draw correctly as two words, but they are one token to the layout, so the gap between
those two words is the token's own internal space rather than the page's word gap, and kashida
cannot fill it.

### The gap floor

The assertion is 0.046, below the tightest row the page sets, with the distribution counted
alongside it: rows below the print's own tightest 0.05 and below its usual 0.08. The five
tightest rows (0.0468 page 84 row 10, 0.0474 page 454 row 2, 0.0476 page 280 row 9, 0.0487 page
25 row 1, 0.0496 page 200 row 13) were looked at at 3x: no two words touch, and the gaps read as
the print's own spacing, with the line filled by kashida inside the words rather than by closing
the gaps. The 0.05 floor was ours and invented; five rows of 5,486 breaking it by 0.4px was the
floor being wrong, not the page.

## 16 Dec, 22:40: the block was never outside the frame - it was anchored at the top of its room

He looked at page 1 and page 221 and rejected both. Two of the three things he named turned out
to be one thing, and one turned out not to be a page fault at all.

### The vertical fit, measured on the pixels over all 604 pages

`MushafPixelCheckTest` now measures each page's text ink, isolated by the same diff against its
frame-only twin, against the frame's top and bottom rule centres, and counts a crossing as a
violation. Result on 604 pages: **no page puts ink outside either rule.** The worst top overhang
is -338px (page 17, ink top 373 against a top rule at 34) and the worst bottom -278px (page 587,
ink bottom 2359 against a bottom rule at 2638).

So the block was never taller than the frame. What he was reading as the top line crowding the
band and a void at the foot was the block being ANCHORED at the header band's foot, with every
spare pixel going to the bottom: page 221 ran 275px above its block and 343px below. The print
centres its block - on its page 84, 285px above and 293px below.

The block is now centred, in two steps: half the spare room above, then back up by 0.13 of a row
because the ink sits low in its grid (a row's ascenders start about 0.35 of a row below the top of
its box, and the last row's descenders hang about 0.22 below the bottom of it). Measured after
both: page 52 177/160, page 221 148/145, page 587 172/124, against 275/343 before. The block top
went from 303.9 to 357.8. Pitch, type and every horizontal figure are untouched.

The report's split of pages by shape - mid-page band against top cartouche - is NOT reliable and
should not be quoted: it classifies a page by whether an ayah-1 marker lands on row 0, and for
most surahs ayah 1 ends on a later row, so it reported 98 mid-page bands and no top cartouches.
The crossing counts do not depend on it.

### The cartouche

The surah name was centred on its panel by its layout BOX, which is taller than the letters and
holds them unevenly, so page 1's name sat low enough for its descenders to touch the pill's
bottom stroke while page 221's sat clear. It is centred by its INK now, so every cartouche has
the same relationship.

### Still open on page 1

Its ayah medallions sat above or below their lines instead of inline on the baseline, and the
display page's verses broke where the print's do but read as though they did not because the
medallions were not in the line. Fixed on 17 Dec; the account is below.

## 17 Dec, 10:05: the ayah marker was placed by its box, not by its ink

The reader rejected page 1 twice on the same two things: the ayah numbers sit off the baseline,
and the verses break across lines instead of each verse sitting on one line with its marker on
it. The second is the first: the display page's breaks are the print's own (see below), and with
the medallions hanging under their lines the eye cannot see where a verse ends.

`drawText` puts the top-left corner of a layout BOX on the page. A run's ink does not start
there: it starts one `firstBaseline` below it. The words have always been drawn as
`baseline - layout.firstBaseline`; the marker path drew each of its three parts (two ornate
arcs and the number between them) at `centreY - (rect.top + rect.bottom) / 2`, which is the
box's top, so every marker was drawn one firstBaseline too low.

Measured on the render before the fix, on page 1: the seven markers sat 43, 47, 51, 54, 58 and
66px BELOW their row's baseline, against a row ink centre about 20px above it. It also
displaced the three parts by different amounts - a smaller em has a smaller firstBaseline - so
the number sat about 15px above its own arcs. That is the "numbers under the line" the reader
was describing.

After the fix, measured the same way on the new render: every marker's ink centre lands on its
own row's ink centre, 0 to 1px. Per row, marker centre against row ink centre: 1048/1048.5,
1171.5/1171.5, 1313/1313 (two markers on that row), 1446.5/1445.5, 1572.5/1572.5, 1839.5/1839.5.
The horizontal placement is untouched: the marker still takes its own slot at the left of the
word it closes, with 11-15px to that word and 30-32px to the next. Page 221's markers moved up
31px with their x positions identical to the previous render.

The line-fit figures are unchanged, because the slot, the type size and the gap floors are:
violations 0, pagesOverTopRule 0, pagesOverBottomRule 0, worstRuleOverhangPx -14,
unplaceableLineCount 0, linesSqueezed 232, shortRowsOther 3, minGapShare 0.046755,
fitLoadMax 0.988241, ceilingRatio 0.03946.

### The verse breaks are the print's

Page 1's data breaks the Fatiha exactly where the Madani print does: verse 3 and verse 4 share
a line, verse 5 ends mid-line with verse 6 starting after it, verse 6 ends mid-line 5. Compared
line by line against the print's own page 1, the breaks and the marker positions match. So a
one-verse-per-line page would be a departure from the print, not a repair of it, and it is not
made here.

### Still open: the medallion itself is smaller than the print's

The print's medallion is a filled ornament 0.49 of the line pitch across, edge to edge of its
slot, with the number set inside it large enough to read. Ours is the ornate pair U+FD3E/FD3F,
sized to the room left in a slot that is 0.49 of the pitch less the word-gap clearance, so its
ink is about 0.38 of the pitch - three quarters of the print's. A one-digit number fills it;
a three-digit one is squeezed to a few pixels because the two arcs take most of the width.
Changing that means either drawing the medallion as the print's disc or widening the slot,
and widening the slot re-fits every line of all 604 pages. Both are Main's call.

## 17 Dec, 11:50: the release APK on an emulator, a recitation through a screen lock

The release APK is built and driven through its own UI by
`.github/workflows/release-audio.yml` + `scripts/release_audio_check.sh`, on an API 34
google_apis emulator. Run 50023786501 at ae1b588:

- installs ("Streamed Install / Success"), opens cold in 1410ms, no FATAL EXCEPTION;
- the mushaf screen renders page 1;
- Al-Fatiha and Al-Imran download from the app's own audio screen, and Al-Imran plays:
  `state=PLAYING(3)`, queue 200, metadata "سُورَةُ آلِ عِمْرَانَ · آية ٣";
- the media notification is in the shade: id 1001, category=transport,
  groupKey=media3_group_key, vis=PUBLIC;
- 25s after the screen goes off (the screencap is black, so the display really was off)
  it is still `PLAYING(3)` on آية ٤, and 30s after that still `PLAYING(3)` on آية ٦, with
  the notification in the shade both times; after unlocking it is still playing on آية ٧;
- `QuranPlaybackService` is running as a foreground service, `types=00000002`
  (mediaPlayback), `foregroundId=1001`, through the lock.

The check taps buttons by their exact content description. The first attempt tapped the
top bar's label "لم يبدأ التشغيل", which contains the word تشغيل and is not clickable, and
concluded nothing. It also read every media session on the device rather than ours, which
buried our session among YouTube Music's.

### The storage figure said 0.0 with a surah downloaded and playing

`AudioViewModel` read `totalBytesUsed()` once, in init, and that function summed the
download table's `bytes` column. A surah downloaded after the screen opened left the
figure reading 0.0 MB on a screen the reader looks at. It walks `files/audio` now, so it
reports what is on disk, and it is re-read whenever the set of downloaded surahs changes.
Checked on the emulator: "المساحة المستخدمة: 80.1 ميجابايت" with Al-Fatiha and Al-Imran
on disk.


## 17 Dec, 17:40: the lam-alef, the medallion on the line, and the Fatiha page filled

He found three faults in one pass. All three are in the drawing, not the text.

### The lam-alef was pulled apart by our own kashida

He saw two lams in every "فلا" and "إلا". The canonical text is right: every lam-alef in
pages.json is a plain lam, its marks and a plain alef, with no presentation forms anywhere
in the book and no ZWJ or ZWNJ, and the face shapes the ligature on its own.

`kashidaSites` offered an elongation site after ANY letter that joins forward, and a lam
joins forward, so it offered one between the lam and the alef. A tatweel inserted there
breaks the mandatory ligature: the drawn string is lam + tatweel + alef, which renders as a
stretched lam with a separate alef beside it. The same rule allowed a tatweel inside the
lam-lam-heh of the Divine name. No site is offered in either place now.

Counted over all 604 pages: 4,658 lam-alef ligatures in 4,653 words on 602 pages. 269 of
those words are written by the Uthmani text itself with a tatweel before the alef, as the
base for the small hamza (وَبِـٱلْـَٔاخِرَةِ on page 2); that is the text's own
decomposition and is counted separately.

`MushafKashidaTest.noElongationBreaksLamAlef` walks every word of every page (77,429
words), counts every lam-alef, asserts no site sits between a lam and an alef, and asserts
no drawn string can contain lam + tatweel + alef at any elongation count. Result:
sitesBetweenLamAndAlef=0, drawnWithLamAlef=0, sourceDecomposed=269. It proves the drawn
string, not the pixels; the render is the other half.

### The ayah medallion: bigger, and on the line

It fills its slot edge to edge now, where it used to leave a word-gap floor clear on each
side - the clearance either side of it is the line's own word gap, which is still kept - so
the ornament and the number inside it are about a third bigger. Its centre is the row's ink
centre raised by 0.18 of a normal pitch, the share the print's page 1 puts its medallion
above that centre (measured over its seven rows: 14 to 24px on a 106.5px pitch).

It is sized from a NORMAL page's pitch, not the page's own: the display page spreads seven
lines over the whole text area, and a medallion sized from that pitch came out half again
as tall as the print's and floated above its line.

The print draws the same medallion on every page - 52px on a 2160px page, 0.024 of the
height, which is 0.49 of a normal pitch. That is the rule now.

### Page 1: the band lifted, the Fatiha filling the page

The band sat at 0.306 of the page height, leaving a third of the paper empty above it. It
sits at the top of the frame like every other page now. The Fatiha's pitch is the text area
shared over its own seven rows, so the page is filled from the band to the foot, and the
display size grows until the widest line reaches the measure - about a third bigger than
before, and that is the ceiling, because a larger size runs the widest Fatiha line past the
margin. The block starts at the band's foot, placed from the ink of its first line (the
basmala is set at the body size, so its ink sits differently in its row).

The size cap is closed on the line's INK span, not its advances: the first render put the
widest line's ink 21px past the right frame rule, because a centred line is placed by its
ink and a final letter overhangs its box.

Run 50090044912 at 9319d89: violations 0, pagesOverTopRule 0, pagesOverBottomRule 0,
worstRuleOverhangPx -14, unplaceableLineCount 0, linesSqueezed 214, shortRowsOther 3,
markers 6,236 worst offset 0, none off their row, minGapShare 0.0462, fitLoadMax 0.988241,
ceilingRatio 0.03946.

Still open, his call: a three-digit number inside the ornate pair is squatter than a
one-digit one, because the brackets take most of the slot's width and the number must fit
between them (page 1's medallions are 50px tall, page 221's 31px). Equal sizes need either
the print's disc-shaped medallion or a wider slot, and a wider slot re-fits every line of
all 604 pages.

### The medallion's raise, corrected the same evening

The 0.18-of-the-pitch raise above was the print's own placement, and at the size he approved
it put the brackets above the text: he asked for them "exactly in the middle of the words, on
the same line". MARKER_RAISE is 0 now and the optical centre is the ink centre of the row the
medallion closes. Measured on run 50093670648 at 686b43c: page 1's row ink centres 343.5,
629.0, 942.5, 1245.5, 1539.5, 1846.0, 2144.5 against medallion centres 342.5, 629, 943.5,
944.5 ... within 1-2px on every line; page 221 row 705.5 against 705, row 957.5 against 958.
The size was not touched. Every other figure is unchanged.

### A little bigger, paid for out of the word gap

He asked for the medallion "a bit bigger" with the centring kept. The room comes from the
clearance either side of its slot, not from the measure: `MARKER_INK_GROWTH = 1.12` draws the
ornament and its digits 12% larger than the slot the line reserved, so no line is re-fitted
and nothing is squeezed. Page 1's ornament goes from 50 to 56px tall with its digit from 26 to
29px; page 221's three-digit pair from 31 to 35px with digits from 13 to 15px. The cost is
real and was reported: the medallion's ink now comes within about 5px of the word beside it on
the tightest rows, where it left about 9px before. It does not touch.

Every fit figure is unchanged from the previous render - violations 0, unplaceable 0,
linesSqueezed 214, minGapShare 0.04617 at page 1 row 2, worstRuleOverhangPx -14 - which is the
point of paying for the growth this way. Run 50116183827 at f6f4b53.

### The number itself, bigger

He asked for the digits bigger with the bracket left alone. The cause of their smallness was in
how the number was drawn: as one string, on the face's own advances, whose gaps are as wide as
the digits are. A three-digit number therefore spent as much width on two gaps as on three
digits, and the pair was then cut down to whatever width the ornament left over. So when the
ornament grew 12%, the number lost exactly that width and came out at half its height - page 1's
digits fell from 26px tall to 13px. That was ours.

The fix: each digit is placed by its own ink with a gap of 0.04 of the pair's height, and the
number is sized from the pair's height (tallest digit 0.46 of the pair's ink height) and cut only
by the room between the arcs' ink. `MARKER_DIGIT_SHARE`, `MARKER_DIGIT_GAP`, `MARKER_LENS_SHARE`.

Page 1: digits 13-16px tall and 8-12 wide become 17-21 tall and 11-14 wide. Page 221's ١٠٧: ١
12 to 15 tall, ٧ 9 to 15, and the run 28 to 24 wide, so it reads as one number.

The ornament is untouched, verified on the pixels: the medallion's ink is still 62-65px wide on
page 1 and 62-63 on page 221, the arcs the same size as the approved ones. This is the largest
number that keeps air: at 1.85x (digits 15 wide, 24 tall) page 1's ٢ ran into the ornament's ink,
so it was backed off. 1-2px of air is what is left at the render's scale (1.5x the print page).
There is no more room inside the pair: the hollow between the crescents is 9-10px wide at its
narrowest on page 1, and the number sits in that hollow.

Page 221 is capped differently: its brackets are 34px tall against 59 on page 1, because the
ornament is sized from the number's width and a third digit shrinks the brackets themselves. That
is why three-digit numbers were the squattest, and why they grow 1.25x here while page 1 grows
about 1.4. More would need bigger brackets on those rows or a wider slot, and a wider slot re-fits
every line of the book.

Nothing line-level moved: violations 0, unplaceable 0, linesSqueezed 214, minGapShare 0.04617 at
page 1 row 2, worstRuleOverhangPx -14, markers 6,236 worst offset 0. Commit 6940858, run
50121213556.

## Five page templates to choose between (17 Dec, 21:10)

He asked for five different Ottoman page templates ("عايز خمسه تمبلت عثماني مختلفين") straight
after v17. The five differ in page furniture only: the frame, the header and surah band, and the
verse medallion's ornament. The type is untouched - text, word positions and line breaks are the
same as the approved pages, nothing re-fitted - and each template's medallion sizes the number
from the slot the line leaves, not from the ornament, so a dense page gets the same digit size as
a light one.

`MushafTemplates.kt`: `enum PageFurniture { AsBuilt, Zahriye, Mistara, Lacquer, Revival, SurahHead }`
with `drawTemplateFrame`, `drawTemplateHeader`, `drawTemplateSurahBand`, `drawTemplatePageNumber`,
`drawTemplateMarker`, `drawLobedShamsa`, `drawInkedName`, `inset`. Wired in as
`MushafPageView(..., furniture: PageFurniture = PageFurniture.AsBuilt)`, so the book itself still
draws exactly what it drew at v17 until a template is chosen. The crescent pair is drawn only for
AsBuilt and Zahriye; the others carry a red ring (Mistara), a gold rosette (Lacquer), a gold
lozenge (Revival) or a pale pill (SurahHead). New constants `MARKER_TEMPLATE_DIGIT_ROOM = 0.70f`
and `MARKER_TEMPLATE_DIGIT_SHARE = 0.40f`.

The five, as delivered:
1. Zahriye - the illuminated frontispiece frame: gold band frame, square corner medallions, the
   surah name in a lobed gold shamsa.
2. Mistara - the red-ruled working mushaf: one red rule, a red surah line, red rings on the
   numbers, no illumination.
3. Lacquer - Ottoman lacquer binding: a dark ground band with gold vine work, heavy gold frame,
   the number in a gold rosette.
4. Revival - restrained modern Ottoman: two gold hairlines, a discreet surah line, the number in a
   small lozenge, the page number between two hairlines.
5. Surah head - the surah band taken seriously: a plain ruled frame and a wide decorated band with
   a bead row along its edges, the name in a lobed cartouche.

Two fixes after the first render: the surah name was set as one string and lost its position
inside the shamsa (3c8282f sets it by its ink), and the revival lozenge was cut to the crescent
pair's own height, which on page 221 is short, so a three-digit number poked out of its points
(9c24252 sizes the lozenge from the slot instead). Verified on the pixels: page 221's ١٠٧ sits
inside the lozenge with air all round, and page 1's ١ sits clean between its hairlines.

Full-book checks unchanged: violations 0, unplaceable 0, linesSqueezed 214, minGapShare 0.04617
at page 1 row 2, worstRuleOverhangPx -14, markers 6,236 worst offset 0. Run 50132284546 at
9c24252. Nothing enters the book until he picks a template.

## The book's page furniture is the surah-head template; 1.0.7 (17 Dec, 22:10)

He picked template 5 on both pages ("حلو التمبلت ده"). `MushafPageView`'s default furniture is
`PageFurniture.SurahHead` and the reader passes it explicitly, so all 604 pages are dressed in it;
`PageFurniture.AsBuilt` stays in the enum so the page can still be compared against what it was.
Version bumped to 1.0.7 (versionCode 8) so this build is distinguishable from 1.0.6.

The furniture change moves no word: the layout code and the page data are untouched, and the
full-book numbers are the ones v17 was approved on.

- Pixel check, every page rendered and measured: pages 604, lines 8820, violations 0,
  unplaceableLineCount 0, linesSqueezed 214, minGapShare 0.046165 at page 1 row 2, markers 6236
  with none off its row, page1LinesSeparable true. The frame the check finds on the new template
  is its outer rule at 37.5px; the ink stays 10.5px inside it (worstRuleOverhangPx -10.5), and no
  page has ink over its top or bottom rule.
- Line layout: pages 604, lines 8820, words 77429, markers 6236, every line right-to-left with
  every word and marker in place.
- Lam-alef over the whole book: words 77429, lamAlef 4658 in 4653 words on 602 pages,
  sitesBetweenLamAndAlef 0, drawnWithLamAlef 0.
- Canonical text against Tanzil Uthmani: 6236 ayat both sides, 0 missing, 6124 identical, 112
  differing only by the basmala the app prints separately, 0 differing for any other reason.
- Whole unit suite at d0b6f6a: 44 tests, 0 failures, 0 ignored, 4m53s.

Run 50145000078 (attempt 2; attempt 1 died on a KSP plugin-resolution error before compiling),
run 50145003258 (whole suite), run 50145004025 (APKs). Commit d0b6f6a.

The APK: release build, signed with the pinned keystore (CN=Mushafi, O=Mugloom, C=EG, SHA-256
1A:0A:98:95:64:44:FC:D2:BE:4C:18:DB:3F:69:C5:81:0A:EC:6F:C3:40:8C:F2:60:53:88:F6:81:1E:3D:AE:C2),
7,183,435 bytes, sha256 61cc49afff123c0a39d2acce06d221da95841d2447d6726fb378848ddc387f53,
no bundled recitation. Published as release v1.0.7 with the asset mushafi-1.0.7.apk, the way the
earlier versions were published; the public link
https://github.com/mugloomco-jpg/quran-app/releases/download/v1.0.7/mushafi-1.0.7.apk returns
exactly those bytes.

`release-smoke.yml` cannot run: its inline emulator script defines a shell function and the runner
splits it, so it dies on "Syntax error: end of file unexpected (expecting "}")" after the APK has
already installed. The device check is done by `release-audio.yml`, which uses a real script file.
