# Design direction

Reading this as: a single-purpose local tool for Moon, used repeatedly on his own
Windows machine, with a calm workbench language, leaning toward native HTML/CSS/JS
plus a zero-dependency Python server. VARIANCE 5 / MOTION 3 / DENSITY 6.
Antislop dials: ENERGY 2 / RHYTHM 2 / MOTION 1.

## Decisions, with the reason for each (R-31)

- Palette: stone neutrals on near-white, one burnt-orange accent (#9a3412).
  Reason: the preview pane is the focal point; a single warm accent marks the one
  primary action and nothing else competes with the video itself.
- Type: system sans (Segoe UI stack) for prose, system mono (Consolas stack) only
  for numbers and metadata. Reason: zero downloads on a local tool, and tabular
  figures make before/after sizes scannable at a glance.
- Layout: two columns on desktop (preview left, settings right), one column under
  900px. Reason: the decision on this screen is "which target height, then go";
  preview and controls must both be visible while deciding.
- Shape lock: 12px panels, 8px controls, no pills except preset segments share
  the 8px control radius. Reason: one radius scale reads as intentional.
- Motion: hover/active states and the encode progress bar only.
  Reason: progress communicates a real state (bytes encoded so far), nothing
  moves for decoration. Disabled under prefers-reduced-motion.
- Empty-state motif: three shrinking frame outlines.
  Reason: it is the product drawn literally (frame getting smaller) instead of a
  stock illustration; it also fills the preview pane before a file exists.
- No icons library. Reason: buttons carry plain verb labels; a glyph set would be
  decoration, and every control already says what it does.
- No stats, testimonials, or logo wall. Reason: there is no real data to show and
  the tool has exactly one screen.

- Two shrink modes: "Lower resolution" (target height + CRF) and "Hit a target
  size" (maximum MB). Reason: a byte cap is a hard external constraint for many
  uploads, while a height alone says nothing about the final file size. In
  target-size mode the server derives the video bitrate from duration and cap,
  picks the highest rung whose bits-per-pixel stays readable, then re-encodes
  up to 3 times until the output is at or under the cap. CRF hides in this mode
  so two controls never fight over the same output.
- Theme follows the operating system (light/dark via prefers-color-scheme, plus
  color-scheme for native controls). Reason: the tool lives on one personal
  machine; matching the OS theme costs no toggle UI and no stored preference.
- UI language is English. Reason: Moon asked for English; the server error
  strings were converted with the frontend so messages never switch languages
  mid-task.

Undone on purpose: accounts, history list, batch queue. Reason: one file at a
time is the whole job; a queue UI would be invented surface area.
