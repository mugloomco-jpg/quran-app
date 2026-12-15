# Mushaf typography - state at ca8d8ce

Handover note. Read this before touching the page code.

## Where the work stands

The mushaf page renderer lives in
`app/src/main/java/com/ahmed/quran/presentation/mushaf/MushafScreen.kt`.
The page data in `app/src/main/assets/quran/pages.json` is the printed
15-row Madani table itself: 604 pages, 8,820 rows, 77,429 words. The
renderer draws `page.lines` row by row and never re-flows text. Do not
add wrapping or balancing code.

## Done and verified

- One glyph size for the whole mushaf, `MUSHAF_SIZE_RATIO = 0.03880` of
  the page width, held by `MushafTypographyTest`.
- Word-gap floor 0.09 of the row pitch on every gap (`WORD_GAP_FLOOR`),
  above the print's own minimum of 0.085-0.094 measured on pages 120
  and 144. A line that cannot fill at that floor stays short; if it is
  the row the table ends the page's text on, it is centred at natural
  spacing with no kashida.
- Kashida fills lines down to that floor, up to 3 stretches per site,
  render-time only (`MushafKashida.kt`). Stripping it returns the
  canonical text; `MushafKashidaTest` proves that over every word.
- Page 1 is a display page, as in the print: surah band at 0.306 of the
  page height, text ink 0.375 to 0.709, every line centred at its
  natural width, type at 0.60 of its line pitch. The type is smaller
  than the print's because Amiri's diacritic stacks are taller than the
  print's font; at 0.69 and 0.72 of the pitch the rows merged.
- `MushafPixelCheckTest` renders all 604 pages and measures each line:
  ink edges against the measure, ink fill, and the word gaps read back
  from the placement. It writes `build/screenshots/mushaf-pixel-check.json`.
  Last full green run before the measure changed: 604 pages, 8,820 lines,
  0 short lines, worst right edge 0.35px, worst left edge 1.35px, minimum
  gap 0.0900 of the pitch, 0 violations. Page 1's line separability fails
  by design and must stay failing until the rows truly come apart.

## Changed in this commit but not yet verified

- The measure is now derived from the frame: `left = w*0.051 + w*0.008`,
  `right = w - left` (0.883 of the width), so ink clears the frame's
  inner rule by 0.008 of the page width. Everything downstream follows it.
  Every justified line in the mushaf has therefore changed and the full
  harness has NOT been re-run since. Run it before trusting any edge number.
- The surah name and juz label are sized from their ink: 0.70 of the
  cartouche's height, measured with an android Paint on the real face,
  instead of 0.80 of the band height. The print measures 1.44 and 1.38
  panel-to-name on page 1's cartouche and page 585's band, with equal
  margins of 16-19px. Not yet checked on a render.
- The ayah marker is now the Uthmani ornate pair (U+FD3E / U+FD3F, both
  present in the bundled Amiri Quran) with the number between the arcs,
  drawn as three separate runs and placed by hand because the bidi
  algorithm reordered them when drawn as one string. Slot is now
  `1.02 * rowHeight` instead of the old star's `0.67 * rowHeight`.

## Known broken

On the render of ca8d8ce the pair reads correctly for markers in the
middle of a line, but at the LEFT END of a line the number sits outside
its arcs. Cause not yet found; the suspect is the marker's slot centre
against the measure's left edge. Fix this before sending any render.

## Not done

- The 604-page harness has not been re-run since the measure changed.
- The per-page assertion the parent asked for - no ink past either frame
  rule, none above the header band or below the footer - is NOT in the
  harness yet. Add it to `MushafPixelCheckTest`.
- `MUSHAF_SIZE_RATIO` may need re-deriving: the marker slot grew from
  0.67 to 1.02 of the row pitch, which takes width from every line.
  `MushafTypographyTest` reports the new optimum and fails if the
  constant no longer fits every line.
- No five-page render set has been sent for the current state.
- No APK. Nothing goes to the user without the parent's word.

## Reference numbers, measured from the KFGQPC page images

Source: `https://raw.githubusercontent.com/SakinaDevGroup/mushaf-madani-cdn/main/light/p{N}.png`,
1080x2160. Saved copies under `/downloads/ref/`.

- Print measure 0.913 of the page width (0.837 on page 1), pitch 0.049
  of the page height (0.05 on page 1).
- Print word gaps: minimum 9-10px on a 106px pitch, median 12-13.
- Ayah number ink height / medallion diameter: 0.632, over 13 medallions
  on pages 120 and 144 (43 in 68, and 47 in 75 and 49 in 80 for the
  two-digit ones).
- Page 1: cartouche 0.306-0.346, seven text lines from 0.378 to 0.714.
- The reference images carry no page frame and no juz band: our frame and
  our two-panel band are our own design by the parent's decision.
