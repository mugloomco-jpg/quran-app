# State of the mushaf work - 15 Dec, night

Written after the typography session of 15 Dec. Read this before touching the page code.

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
- Words are placed by the ink the drawing engine reports (`TextLayoutResult.getBoundingBox`),
  not by `android.graphics.Paint`: the two disagreed by a few pixels wherever Amiri's glyphs
  overhang, and the page drew wider than it was placed on 522 of 604 pages.
- `MUSHAF_SIZE_RATIO = 0.03815`. `MushafTypographyTest` still carries a hardcoded measure
  (0.053/0.947) that no longer matches the page's 0.065/0.935, so its reported optimum is for
  a measure the page does not use. It needs deriving from the same constants. The authority
  on whether the type fits is `MushafPixelCheckTest`, not that test.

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

The parts are all there, so the fault is in how they are used. The one thing visibly wrong:
playback is driven on the ExoPlayer directly (`exoPlayer.setMediaItems`, `exoPlayer.play()` in
`QuranPlayer`) while the MediaController that would make the session the thing being told to
play is built and then not used for playback. The session exists without ever being the player
that was asked to play, so the service has no reason to hold the foreground.

First checks on a device, in this order:
1. While the recitation plays, is there a media notification? No notification means the
   service never went to the foreground, which is the whole fault.
2. `adb shell dumpsys activity services com.ahmed.quran` - is the service running and
   foreground, `isForeground=true`?
3. Logcat around the screen lock for `MediaSessionService`, `ForegroundService`, `AudioFocus`.

The fix, if those confirm it: drive playback through the MediaController rather than the
ExoPlayer, so the session owns the play command and the service promotes itself, then verify
the wake lock is held while playing. Do not change the manifest until the notification check
says whether the service goes foreground at all.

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
anchors. A number that survives a 15 percent type change is not a fit number. It is the drawn
ink overhanging the advance box the line is anchored on - the known Paint-versus-Compose
disagreement at a word's end - landing on the rule at the line's end. Page 7's ink at x=0 is
a separate thing, not yet identified.

Next job, and the last real defect before the pages go to main's eyes: close each line on its
measured ink instead of its advance box (the per-line ink correction main chose on 15 Dec),
then measure the ceiling upward from 0.03674 rather than downward, then the page 585 crops,
the page 3 panel beside the print, and only then the word-by-word check.

b52015b (0.0325) is a measurement build, not a candidate.

### Next job in detail: close each line on its measured ink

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
