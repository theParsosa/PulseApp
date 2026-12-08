# Pulse Android — UI/UX Audit & 10x Plan

- Date: 2026-12-08 · Base commit: `2cdcd15`
- Scope: every screen in `app/src/main/kotlin/com/pulse/**` + design system
- Progress tracking: tick `[x]` as each step lands (resume point after a disconnect)

---

## 0. The 10x thesis

The app has a strong visual base (pastel M3E, Estedad, RTL, morph shapes) but **interaction semantics are inconsistent**: the same gesture/tap means different things on different surfaces, destructive actions have no undo, and the most important screen (Today) mixes "start timer", "complete" and "open options" on overlapping targets. 10x better = **every tap is predictable, every mistake is reversible, every screen answers one question in < 2 seconds.**

Principles applied everywhere:
1. **One target = one meaning.** Row: ◯ checkbox = complete · body = details · ▶ = focus.
2. **Reversible by default.** Complete / move / delete / pull-backlog → snackbar with «بازگردانی».
3. **Swipes belong to content, taps belong to navigation.** Dock switches tabs; pager swipe disabled.
4. **Show state, don't announce it.** Sync, timer, permissions are visible chips, not toasts.
5. **Accessible by construction.** Every clickable has semantics, label and ≥48dp target.

---

## 1. Bugs found (P0 — fix first)

| # | Where | Problem | Impact |
|---|---|---|---|
| B1 | `TodayScreen.TaskRowCard` | Leading button shows **▶ Play icon** but `onClick = onToggleDone` → **marks task complete**. Tapping the row body instead **starts the focus timer** (FGS). Affordances are inverted. | Accidental completions + accidental timers on every mis-tap. #1 UX bug. |
| B2 | `MotionPrimitives.springClick` | `detectTapGestures(onPress)` fires haptic + 0.94 scale on **every touch-down, including the start of a scroll**. No click semantics (no `Role.Button`, invisible to TalkBack). | Haptic buzz while scrolling lists; task rows/cards not operable with TalkBack. |
| B3 | `FocusTimerScreen`, `ErrorsScreen` | `Button(onClick = X, modifier = springClick { X })` — duplicate handlers on the same control (incl. «پایان و ثبت» → `FinishTimer` + `onBack`). | Double haptic; risk of double-fire on Finish (duplicate session). |
| B4 | `MainActivity` hideOnScroll | Dock hides on scroll but is only restored on dock tap. Swiping the pager to a short page leaves the dock hidden with nothing to scroll. | User stranded without navigation. |
| B5 | `MainActivity` pager vs `SwipeRow` | `SwipeRow` consumes horizontal drags → swipes on rows act on the task, swipes in margins switch tabs. Same gesture, two meanings. | Unpredictable; accidental tab switches / accidental completes. |
| B6 | `TodayViewModel.PullBacklogToToday` | Moves only `take(5)` but reports «تسک‌های عقب‌افتاده به امروز منتقل شدند»; backlog computed vs `selectedDate` (browsing a future day counts today's tasks as backlog); hard-coded `"2026-12-08"` cutoff. | Silent partial action; wrong counts. |
| B7 | `ErrorsScreen.FlipErrorCard` | One-tap **Delete** sits next to Flip, no confirm, no undo. | Irreversible data loss on a mis-tap. |

## 2. UX / design gaps

### Today (highest traffic)
- G1 Floor-shield chip label flips meaning («حالت بدون عذاب وجدان» ↔ «سپر کف فعال») — the label should describe the mode, the selected state shows on/off.
- G2 Hero packs date, nav arrows, sync, settings, minutes, countdown, morph blob, wavy bar, floor stats and shield → 9 elements in one card. Split: **header row** (date + day nav + today-chip) and **progress card**.
- G3 Day navigation: arrows only, no «امروز» return chip, no week strip with per-day completion dots.
- G4 Empty state conflates «all done» (should celebrate) with «rest/empty day».
- G5 No undo after complete/move (`OrionMessage` already supports `actionLabel` but it's never used).
- G6 Sync icon has no progress / last-synced state; result only as toast.
- G7 Timer silently coerces task minutes to ≥15.
- G8 No `POST_NOTIFICATIONS` request before starting the FGS on Android 13+ → silent timer with no lockscreen controls.
- G9 Task rows don't show tier visually (only a text suffix «· کف ضروری»); no dependency/blocked badge.

### Focus timer
- G10 Only screen with a `TopAppBar` → inconsistent chrome. Should be immersive, full-bleed, large ring, keep-screen-on, with the shared element actually wired (currently inactive: `animatedScope = null`).

### Plan
- G11 Timeline chips `D12 · date ★` carry no progress / overload signal.
- G12 Cap editing via tiny «-۱۵ / +۱۵» text buttons; no visible over-capacity warning.
- G13 Move sheet only offers next 6 days; no date picker.
- G14 `reveal(task.id % 8)` → stagger order is random, not top-to-bottom.

### Errors (SM-2)
- G15 Review is a list of flip cards; a **one-card-at-a-time review session** is the real workflow.
- G16 Capture dialog = cramped `AlertDialog` with 3 fields; subject is free text (should be chips of known subjects); no camera capture.

### Analytics
- G17 Text-only: «مطالعه: x | حواس‌پرتی: y» and `•` bullet lists. Needs a comparison bar, Medofast sparkline, subject progress bars.

### Settings & shell
- G18 Theme-mode (system/light/dark) has no UI though `setDarkMode` exists; no permission status rows; password field lacks show/hide & IME action.
- G19 Settings entry duplicated on 3 tabs, missing on Errors; overlay isn't on the back stack (no predictive back animation).
- G20 Snackbar is a single `String?` — messages overwrite each other, not announced to TalkBack, no action.

### Accessibility & engineering
- G21 15× `contentDescription = null`, including the **unlabeled complete button**; zero `semantics {}` usages; `SwipeRow` has no custom actions → swipe-only actions unreachable for TalkBack.
- G22 `SwipeRow` reads `offset.value` in composition (background color) → recomposes every drag frame (violates the spec's 60/120fps rule) and launches a coroutine per drag event.
- G23 SwipeRow drag multiplier 0.65 → 135dp finger travel needed for an 88dp trip; feels heavy.
- G24 139 hard-coded Persian literals, 2 in `strings.xml` (low priority — single-locale app).

---

## 3. Execution plan (incremental, each step = build + commit)

### Phase P0 — correctness & trust
- [x] S1 `springClick` → `clickable(interactionSource, indication)` + `Role.Button` + scale driven by `collectIsPressedAsState` (no haptic on scroll). Remove duplicate `springClick` on Buttons. (B2, B3)
- [x] S2 `TaskRowCard` redesign: ◯/✓ checkbox (labelled), body → details sheet, trailing ▶ start-focus; tier color stripe. (B1, G9, G21)
- [x] S3 Shell: `userScrollEnabled = false` on pager; restore dock on page change. (B4, B5)
- [x] S4 Snackbar host: queued messages + action (Undo) + `liveRegion`. Undo for complete / move / delete error card. (B7, G5, G20)
- [x] S5 Backlog: relative to *real today*, start date from manifest, move all with count in message + undo. (B6)
- [x] S6 `SwipeRow`: draw-phase background, single drag state, 0.9 multiplier, TalkBack custom actions. (G22, G23, G21)
- [x] S7 Notification permission request before timer; honour real task minutes. (G7, G8)

### Phase P1 — core UX
- [x] S8 Today header split + week strip with completion dots + «امروز» chip; shield chip label fix; celebratory vs empty states. (G1–G4)
- [x] S9 Sync status chip (idle / syncing / synced Xm ago / error). (G6)
- [x] S10 Immersive focus screen + wired shared element. (G10)
- [x] S11 Plan: progress/overload chips, cap stepper with warning bar, date picker move. (G11–G14)
- [x] S12 Errors: review session mode; capture bottom sheet with subject chips + camera. (G15, G16)
- [x] S13 Settings: theme mode segmented button, permission rows, password toggle. (G18, G19)

### Phase P2 — delight
- [x] S14 Analytics visuals: study-vs-distraction bar, Medofast sparkline, subject bars. (G17)
- [x] S15 Strings extraction & a11y sweep. (G24)
  - Done: 23 system-surfaced strings (notifications, channels, quick tile, widgets, dock, Undo) moved to `strings.xml`; a11y sweep of all 20 `contentDescription = null` (17 decorative beside text labels, 3 fixed).
  - Follow-up (low priority, single-locale): ~190 in-screen Compose literals remain; extract per screen with `stringResource` when a second locale is planned.

Verification per step: `./gradlew :core:domain:test :app:testDebugUnitTest :app:assembleDebug --console=plain`
