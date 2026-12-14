# Pre-Internship Study Plan Recovery & Re-Architecture — Frontier Brief

> **Purpose:** Give a Frontier reasoning model zero-prior-context visibility into the student's **exact current situation, psychological/energy state, remaining days, full curriculum dataset (`614` tasks / `319.0 h`), and technical app/web schemas** so the model can output a concrete, step-by-step **Recovery Strategy + Machine-Executable Implementation Spec (`WORKER_PLAN_SPEC.md`)** that the execution agent can apply directly to the Android app (`PulseAndroidAlpha`) and Web app (`study-tracker-app`) with zero guesswork.

---

## 1. Current Ground-Truth Snapshot (As of Monday, Dec 14, 2026 / ۲۳ آذر ۱۴۰۵)

- **Student Progress So Far:** **0 tasks completed (`0 / 614`)**. Days 1–18 (`Nov 27 – Dec 14`) were missed entirely.
- **Current Mental & Physical State:**
  - 3 consecutive days lying in bed doomscrolling with **near-zero energy**, helplessness/hopelessness, and broken sleep rhythm.
  - Feels overwhelmed by backlog + uncertainty; cannot realistically jump straight into a 7 h/day schedule tomorrow.
  - Needs a **burnout-safe physiological + behavioral ramp-up** (first 3–7 days ultra-low friction, rebuilding sleep & momentum without triggering freeze/shame), NOT toxic productivity or an impossible 7.5 h/day catch-up cram.
- **University Closures & Shifted Exam Timeline (Iran):**
  - Universities closed repeatedly due to electricity/grid outages.
  - **Neurology OSCE (was Dec 12) & Written (was Dec 14):** **CANCELLED / indefinitely postponed** — new date unknown.
  - **Psychiatry University Exam (was Dec 21):** Shifted to **likely 6 Dey 1405 (Sunday, Dec 27, 2026 — 13 days from today)**, *if* universities are not closed again.
  - **National Pre-Internship Exam (آزمون جامع پیش‌کارورزی, `15 Bahman 1405` / `2027-02-04`):** **52 calendar days remaining from today.** There are unconfirmed rumors it *might* be delayed, nothing official yet — the plan MUST assume `2027-02-04` (52 days left) as the hard deadline, while noting cleanly how extra days would be used as active QB/mock buffer if postponed.

---

## 2. Exact Mathematical Reality (Verified Directly from `initial_plan.json`)

The student feels "18 days behind on everything", **but the actual numbers show far less damage than it feels:**

- **Full Curriculum (`initial_plan.json`, 614 tasks):** `19,139 min` = **319.0 hours** (already speed-adjusted to `1.5x / 1.75x` for audio/video + zero-media reading + QB + Mocks).
- **What Actually Fell Inside Days 1–18 (`2026-11-27 .. 2026-12-14`):**
  - Only **33 tasks = 24.9 hours total** (`1,491 min`, of which `FLOOR = 8.4 h`).
  - Breakdown of missed Days 1–18:
    - **Neurology:** `31 tasks`, `24.6 h` (`FLOOR = 499 m = 8.3 h`), of which `~7.5 h` (`OSCE practice`, `University ref`, `Final OSCE run-through`, `Full written-exam prep`, `2 Uni Exam 0m placeholders`) were specifically tied to the now-cancelled university exams!
    - **Ophthalmology:** `2 tasks`, `16 m` (`Note 1`, `Note 2`).
- **Remaining Future Schedule (Dec 15, 2026 – Feb 4, 2027, 52 days):**
  - **581 tasks = 294.1 hours total**:
    - **`FLOOR` (Non-negotiable core):** `53 tasks` = **41.9 hours** (with missed Days 1–18: `~50.3 h` total across 52 days ≈ **< 1 h/day**!)
    - **`TARGET` (Full Pass 1 + Review):** `484 tasks` = **226.5 hours**
    - **`STRETCH` (Optional/Low-yield extras):** `45 tasks` = **25.7 hours**
- **Psychiatry Until 6 Dey (`Dec 27`, 13 days away):**
  - Total Psychiatry in entire plan: **15 tasks = 12.1 hours** (`FLOOR = 2.4 h`!). Even spread across 10–12 gentle days at **~1 hour/day**, Psychiatry finishes comfortably before `6 Dey` (`Dec 27`).

### Complete Subject Breakdown (All 614 Tasks in `initial_plan.json`)
- **Pass 1 vs Pass 2 Split:**
  - **Pass 1 (Days `1..49`):** `474` tasks = `12,593 min` (**209.9 h**; `FLOOR = 19.8 h`, `TARGET = 179.8 h`, `STRETCH = 10.2 h`)
  - **Pass 2 (Days `50..70`):** `140` tasks = `6,546 min` (**109.1 h**; `FLOOR = 30.5 h` incl. `3 × 6 h` Mocks, `TARGET = 61.1 h`, `STRETCH = 17.5 h`)
  - Note: All `614` tasks currently have `deps = []` in `initial_plan.json`. `study-tracker-app/data.js` currently has `607` tasks (`initial_plan.json` also adds IDs `607..613` for Radiology Ch16–21 & Infectious QA).

| Subject (Key) | Tasks | Total (min / h) | FLOOR (m) | TARGET (m) | STRETCH (m) | Notes |
|---|---:|---:|---:|---:|---:|---|
| Surgery | 83 | 1963m (32.7h) | 210m | 1713m | 40m | High weight in Pre-Internship |
| OB/GYN | 47 | 1608m (26.8h) | 43m | 1565m | 0m | Major clinical ("Big 4") |
| All (Mocks, Error Blitz, Exam) | 11 | 1595m (26.6h) | 1200m | 285m | 110m | 3×200Q Mocks (days 50, 62, 67) + Eve + Final Exam |
| Neurology | 31 | 1535m (25.6h) | 499m | 856m | 180m | Was packed in Days 1–18; Uni exam cancelled |
| Pediatrics | 73 | 1444m (24.1h) | 0m | 1314m | 130m | Major clinical ("Big 4") |
| IM - GI | 23 | 882m (14.7h) | 0m | 782m | 100m | Internal Medicine ("Big 4") |
| Pharmacology | 30 | 852m (14.2h) | 254m | 538m | 60m | Includes daily ~28m commute audio drip chunks |
| IM - Endocrinology | 20 | 828m (13.8h) | 0m | 828m | 0m | Internal Medicine ("Big 4") |
| Radiology | 25 | 828m (13.8h) | 55m | 558m | 215m | Note: `initial_plan.json` has IDs `607..612` |
| IM - Nephrology | 16 | 762m (12.7h) | 0m | 762m | 0m | Internal Medicine ("Big 4") |
| Psychiatry | 15 | 725m (12.1h) | 145m | 545m | 35m | **Target Uni Exam: ~6 Dey (Dec 27)** |
| IM - Hematology | 13 | 593m (9.9h) | 0m | 593m | 0m | Internal Medicine ("Big 4") |
| IM - Rheumatology | 16 | 562m (9.4h) | 0m | 537m | 25m | Internal Medicine ("Big 4") |
| IM - Cardiology | 13 | 505m (8.4h) | 0m | 380m | 125m | Internal Medicine ("Big 4") |
| Pathology | 22 | 501m (8.3h) | 2m | 499m | 0m | Core basic science (high yield) |
| Infectious Diseases | 7 | 480m (8.0h) | 85m | 320m | 75m | Zero-media text + QB + ID `613` |
| Dermatology | 27 | 435m (7.2h) | 60m | 375m | 0m | Clinical minor |
| Spaced Retrieval | 31 | 425m (7.1h) | 0m | 160m | 265m | Medofast / Past-exam spaced QB blocks |
| IM - Pulmonology | 13 | 410m (6.8h) | 0m | 370m | 40m | Internal Medicine ("Big 4") |
| ENT | 15 | 383m (6.4h) | 0m | 383m | 0m | Clinical minor |
| Biostatistics | 7 | 305m (5.1h) | 85m | 220m | 0m | Minor basic |
| Orthopedics | 9 | 258m (4.3h) | 40m | 218m | 0m | Clinical minor |
| Urology | 20 | 252m (4.2h) | 189m | 63m | 0m | Clinical minor |
| Genetics | 11 | 247m (4.1h) | 20m | 157m | 70m | Minor basic |
| Ophthalmology | 21 | 201m (3.4h) | 11m | 136m | 54m | Clinical minor |
| Nutrition | 7 | 190m (3.2h) | 48m | 107m | 35m | Minor basic |
| Ethics | 2 | 150m (2.5h) | 45m | 0m | 105m | Minor |
| IM (mixed QB) | 3 | 140m (2.3h) | 0m | 140m | 0m | Mixed IM timed QB |
| Physics | 3 | 80m (1.3h) | 28m | 52m | 0m | Minor basic |

*(Note: Because `Pediatrics` and most `IM` subspecialties have `FLOOR = 0m` in the original v1 classification, a re-balanced plan should also evaluate whether Tier assignments need fixing so "Floor Shield / روز خستگی" protects core high-yield clinical items in IM/Pediatrics rather than leaving them at `TARGET`!)*

### Exact Psychiatry Tasks (`15` tasks, `725 min = 12.1 h`)
- `id=136` (65m, Media): `PsychoMa 1: Foundations, Mood & Psychotic (Ch 1–5, 7, 9)` + `id=137` (20m, Text notes)
- `id=150` (65m, Media): `PsychoMa 2: Anxiety, Trauma, Somatic & Dissoc (Ch 8, 10, 12, 16, 17)` + `id=151` (20m, Text notes)
- `id=161` (65m, Media): `PsychoMa 3: Personality, Substance, Sleep & Sexual (Ch 6, 13–15)` + `id=162` (20m, Text notes)
- `id=167` (65m, Media): `PsychoMa 4: Neurocognitive, Child, Geriatric & Therapy (Ch 11, 18, 19, 22, 23)` + `id=168` (20m, Text notes)
- `id=177` (65m, Media): `PsychoMa 5: Psychiatric Emergencies & Psychopharmacology (Ch 20–21)` + `id=178` (20m, Text notes)
- `id=181` (35m, STRETCH, QB): `Medofast: Psych Topic QB (Part 1 · ~22 Qs)`
- `id=184` (145m, FLOOR, Text): `Full review + past university questions (protected eve)`
- `id=185` (60m, TARGET, QB): `Medofast: Psych Topic QB (Part 2 · DSM-5 & داروها · ~38/344 Qs)`
- `id=186` (0m, FLOOR, Exam): `University exam`
- `id=578` (60m, TARGET, Review): `Interleaved minor: one-pagers + QB` (Pass 2 final review)

### Exact Neurology Tasks (`31` tasks, `1,535 min = 25.6 h` — Uni Exam Cancelled)
- **Core Video/Media (`18` tasks, `621 m = 10.4 h`):** `18` (Exam P1, 36m, FLOOR), `19` (Exam P2, 27m), `22` (Imaging & Coma, 47m, FLOOR), `23` (Coma & Confusional, 52m), `25` (Dementia P1, 23m, FLOOR), `26` (Dementia P2, 37m), `36` (Headache & Facial Pain, 57m), `48` (Neuro-ophth, 79m), `54` (Balance/Ataxia P1, 23m), `55` (P2, 25m), `56` (Motor P1, 33m), `62` (P2, 24m), `63` (P3, 39m), `64` (P4, 17m), `66` (P5, 33m, FLOOR), `67` (Sensory, 36m), `68` (Movement P1, 19m), `74` (P2, 32m), `75` (Seizure & Syncope, 36m), `76` (Stroke, 20m) *(20 Media tasks total = `675 m = 11.25 h`)*
- **University Ref / OSCE / Exam Prep (`8` tasks, `710 m = 11.8 h`):** `88` (75m, TARGET), `96` (90m, STRETCH), `105` (OSCE peer exam, 75m, TARGET), `112` (90m, TARGET), `117` (OSCE eve, 150m, FLOOR), `118` (PRACTICAL exam, 0m, FLOOR), `119` (Written exam prep, 210m, FLOOR), `121` (WRITTEN exam, 0m, FLOOR)
- **Medofast QB & Pass 2 (`3` tasks, `150 m = 2.5 h`):** `114` (Topic QB P1, 30m, STRETCH), `120` (Topic QB P2, 60m, TARGET), `575` (Pass 2 review, 60m, STRETCH)

### Exact `All` Tasks (`11` tasks, `1,595 min = 26.6 h` — Mocks & Final Exam)
- `557` (d55, 360m, FLOOR, Mock): `Medofast By-Year Mock 1 (200 Qs timed + Top-50 misses)` + `558` (d56, 50m, TARGET)
- `584` (d63, 360m, FLOOR, Mock): `Medofast By-Year Mock 2 (200 Qs timed + Top-50 misses)` + `585` (d64, 45m, TARGET) + `596` (d66, 90m, TARGET) + `595` (d66, 55m, STRETCH)
- `599` (d67, 360m, FLOOR, Mock): `Medofast By-Year Mock 3 (200 Qs timed + Top-50 misses)` + `601` (d68, 100m, TARGET) + `600` (d68, 55m, STRETCH)
- `605` (d69, 120m, FLOOR, Review): `MAX 3 h: one-page sheets, exam logistics, sleep early`
- `606` (d70, 0m, FLOOR, Exam): `NATIONAL PRE-INTERNSHIP EXAM (200 MCQs)`

---

## 3. Existing Codebase, Data Formats & Sync Contracts (For Exact Execution Spec)

If your strategy includes updating the user's Android & Web study tracker to match the new 52-day recovery plan, the execution worker controls all of the following files:

### A. Android App (`/Users/parsosa/Documents/PulseAndroidAlpha`)
- **Bundled Plan File:** `/Users/parsosa/Documents/PulseAndroidAlpha/app/src/main/assets/initial_plan.json`
- **Kotlin Domain Schema (`core/domain/src/main/kotlin/com/pulse/domain/model/PlanModels.kt`):**
  ```json
  {
    "version": 1,
    "phases": [
      { "id": "p1", "title": "...", "startDay": 1, "endDay": 18 }
    ],
    "days": [
      {
        "dayNumber": 1,
        "localDate": "2026-12-14",
        "capMinutes": 90,
        "phaseId": "p1",
        "isExamDay": false,
        "examTitle": null
      }
    ],
    "tasks": [
      {
        "id": 136,
        "dayNumber": 2,
        "subject": "Psychiatry",
        "title": "PsychoMa 1: Foundations, Mood & Psychotic (Ch 1–5, 7, 9)",
        "minutes": 65,
        "tier": "TARGET",
        "difficulty": 2,
        "deps": [],
        "tags": ["Media"],
        "sourceNote": null
      }
    ],
    "exams": [
      { "id": "exam-psych", "title": "امتحان روانپزشکی (احتمالی)", "localDate": "2026-12-27", "dayNumber": 14 }
    ],
    "checksum": "<16-char sha256 prefix>"
  }
  ```
- **Important Localization Rules in Android (`core/domain/.../text/`):**
  - `SubjectLocalization.kt` maps the 29 English subject keys (`Psychiatry`, `Neurology`, `Surgery`, `OB/GYN`, `IM - Cardiology`, etc.) to Persian labels (`روان‌پزشکی`, `نورولوژی`, `جراحی`, etc.). Keep English keys in JSON `subject`!
  - `TaskLocalization.kt` translates `237` exact templates from `i18n.js` (`Note #` -> `ویس #`, `PsychoMa #...` -> `سایکوما ...`, `Medofast: ...` -> `مدوفست: ...`). If new task titles are introduced or modified, they should either match existing templates or include a Persian localization mapping update in `TaskLocalization.kt`!
  - `PHASE_FA` in `TaskLocalization.kt` translates phase titles (`1 Hospital + Neuro`, etc.). If new phase titles are used, either write them directly in clean Persian OR add them to `PHASE_FA`.
- **Safe Migration Guarantee:** `PlanDao.replacePlanAtomically()` replaces `plan_*` tables cleanly whenever `manifest.version` increases (or `checksum` changes) WITHOUT wiping user progress, overrides, focus sessions, or error cards.
- **Note on Existing Backlog Feature:** Android `TodayViewModel` already computes `backlogTasks` (up to 14 days lookback) + `SmartBacklogPlanner`, AND if the plan resets Day 1 to `2026-12-14` (or `2026-12-15`) with clean future dates, the demoralizing "missed backlog banner" disappears immediately!

### B. Web App & Plan Generator (`/Users/parsosa/Documents/study-tracker-app` & `/Users/parsosa/Documents/study_tracker`)
- **Static Web Plan:** `/Users/parsosa/Documents/study-tracker-app/data.js` (`window.PLAN = { tracker, subjects, days, mocks, examDate, pass1End, contingency }`):
  - `days[]` items: `{ "day": 1, "date": "2026-11-27", "jalali": "6 Azar 1405", "wd": "Fri", "phase": "1 Hospital + Neuro", "focus": "..." }`
  - `mocks[]` items: `[{ "name": "Mock 1", "day": 52, "date": "2027-01-17" }, ...]`
  - `examDate`: `"2027-02-04"`, `pass1End`: `"2027-01-16"`
- **Hardcoded 70-Day Constants That Must Also Be Updated When Re-indexing Days to `1..52/53`:**
  - `study-tracker-app/js/core.js`: `START = '2026-11-27'`, `EXAM_DAY_SET = new Set([16, 18, 25, 70])`, `EVE_DAY_SET = new Set([15, 17, 24])`, `PHASES` (`1..5`), `dayCap(day)`, `for (let d = 1; d <= 70; d++)` in `planCarryover` / `simLoad`.
  - `study-tracker-app/js/plan.js`: hardcoded phase band ranges `bands = [[1, 18, ...], ... [70, 70, ...]]` and `"70-day"` title.
  - `study-tracker-app/js/today.js`: hardcoded `69` cap in carryover day selector (`Math.min(69, startDay + 14)`).
  - Android `PlanScreen.kt`: UI header string `"نقشه راه ۷۰ روزه"` (change to dynamic day count `${days.size.toPersianDigits()} روزه`).
- **Original Generator:** `/Users/parsosa/Documents/study_tracker/plan_data.py` & `build_tracker.py`.
- **Cloudflare Deployment:** `study-tracker-app/build_public.py` builds `./public/`, served via `worker.js` + `wrangler.jsonc` (`pulse-study-private`).

---

## 4. What We Need From the Frontier Model (Exact Output Structure)

Please analyze the gap between the original 319 h / 70-day plan and the student's **current reality (0 done, Dec 14 start, 52 days to `15 Bahman`, Psych ~`6 Dey`, Neuro suspended, current burnout/sleep crash/doomscrolling)** and produce a response in **two clear sections**:

### Section 1: Human-Centered Recovery & 52-Day Study Plan (In Clear, Grounded Persian for the Student)
1. **72-Hour Physiological & Behavioral Reboot:** Exact tiny steps to fix sleep timing, break doomscrolling without willpower wars, and survive low-energy Days 1–3 (`30–90 min/day` max).
2. **Psychiatry (`6 Dey` / `Dec 27`) Micro-Plan:** Exact day-by-day plan for the `12.1 h` of Psychiatry across the next 13 days alongside gentle ramp-up, plus what happens if university closes again.
3. **Neurology Handling Strategy:** How to deal with the `24.6 h` of Neurology while its uni exam is suspended — what core concepts are essential for `15 Bahman`, what OSCE/uni-specific hours can be safely dropped/deferred, and what triggers if a new Neurology date gets announced mid-January.
4. **Honest 52-Day Time Budget & Triage Matrix (`24 Azar -> 15 Bahman`):**
   - Realistic sustainable daily hours (e.g., ramping `1.5h -> 3h -> 4.5–5.5h/day` instead of `7.5h/day`, keeping sleep >= 7h and true rest blocks).
   - **Concrete Cut / Compression Rules** (`294 h + Neuro core = ~310 h` vs realistic `~210–240 h` budget if averaging ~4.5h/day): explicitly state *which* subjects/tasks remain full pass, *which* switch to `QB-only` / high-yield notes / speed-up (`STRETCH` & low-ROI media cuts), and how `Tier` (`FLOOR` / `TARGET` / `STRETCH`) should be reclassified (including fixing `Pediatrics` & `IM` having `0m FLOOR`!).
   - Contingency toggle: what changes if Pre-Internship (`15 Bahman`) gets postponed by 2–4 weeks.

### Section 2: `WORKER_PLAN_SPEC.md` (Step-by-Step Machine-Executable Spec for the Coding Agent)
Provide an exact, unambiguous transformation specification so the coding agent acts purely as an execution worker:
1. Exact **Day-by-Day Calendar Mapping** (`dayNumber 1..52` or `1..53`, `localDate`, `capMinutes`, `phaseId`, `isExamDay`, `examTitle`) from `2026-12-14` (or `2026-12-15`) to `2027-02-04`.
2. Exact **Deterministic Rules / Python Re-packing Script Spec** mapping the `614` tasks (by `id`, `subject`, `tags`, `tier`, or explicit drops/merges/tier-promotions/cap scaling) onto the new days without violating dependencies or exceeding new realistic daily caps (`capMinutes`).
3. Explicit handling of **Pass 2 Review Window** + **3 Mock Exams** + **Psychiatry Exam (`2026-12-27`)**.
4. Explicit instructions on updating:
   - `/Users/parsosa/Documents/PulseAndroidAlpha/app/src/main/assets/initial_plan.json` (bump `version` to `2`, recompute 16-char sha256 `checksum`)
   - `TaskLocalization.kt` (if any phase names or task titles are added/changed)
   - `/Users/parsosa/Documents/study-tracker-app/data.js` & `js/core.js` (`START`) so web & mobile stay 100% synced
   - Exact test & build verification commands (`./gradlew :core:domain:test :app:testDebugUnitTest :app:assemblePreview --no-configuration-cache`).
