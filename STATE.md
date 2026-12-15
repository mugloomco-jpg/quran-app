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
