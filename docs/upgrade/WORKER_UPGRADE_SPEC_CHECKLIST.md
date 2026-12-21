# WORKER_UPGRADE_SPEC.md — Permanent Execution Checklist

> Master roadmap for upgrading **Pulse (`PulseApp`)** from `v0.9.0-beta.5` (`cdf82d6`) to `v1.0.0`.
> See `docs/upgrade/IMPLEMENTATION_STATUS.md` for detailed per-item verification records.

## Status Summary

### Phase P0 — Reliability, Correctness & Performance (Release Blockers)
- [x] **P0-01** Establish reproducible baseline (`56bec5d`)
- [x] **P0-02** Focus session interruption-safe recovery & idempotent logging (`11ca78b`)
- [x] **P0-03** Reminders & notifications hygiene + respect Review toggle (`f670dc2`)
- [~] **P0-04** Backup reliability: size guard, preview & post-restore sync (`65de86d`, `48133d3`) — *Remaining: attachment archive v3 (`ErrorAttachmentStore` + preferences)*
- [x] **P0-05** Temporal correctness & Jalali validation (`339eb86`)
- [x] **P0-06** Room/DataStore/MVI state ownership audit (`efbf617`)
- [x] **P0-07** Compose frame pacing: isolate 1Hz timer ticks from `TodayViewModel` (`efbf617`)
- [x] **P0-08** Domain regression coverage (`339eb86`, `11ca78b`)

### Phase P1 — Core UX & Daily Flow Upgrades
- [x] **P1-01** Today: Quiet “Next Action” (`NextActionSelector` + «عوض کن» cycling, `ded6f55`)
- [~] **P1-02** Fast, forgiving task capture (`TaskEditorSheet`: added double-tap submit guard)
- [x] **P1-03** Consistent Undo & destructive-action contract (`PlanViewModel`: `ShowBatchUndo` for batch & overdue moves; `TodayViewModel`: undo)
- [x] **P1-04** Plan triage & batch scheduling (`5c859d4`: multi-select bar in `PlanScreen` + `UndoBatchMove`)
- [x] **P1-05** Calendar planning surface (`be30e50` + direct `+` add task on selected date)
- [x] **P1-06** Focus completion safety (`893733d` + lightweight completion dialog in `FocusTimerScreen`) — *Remaining: reboot recovery UI sheet*
- [x] **P1-07** Widget & Quick Tile consistency (`563be4b`: widget auto-refresh, empty state, bidi, Quick Tile resume/sync + `NextActionSelector`)
- [x] **P1-08** Onboarding & contextual permission friction audit (skippable, optional permissions, universal friendly Persian copy)

### Phase P2 — Four High-Leverage Differentiators
- [x] **P2-01** Capacity-aware planning & gentle backlog recovery (`da29a98`)
- [~] **P2-02** Flexible recurring tasks (`skippedDates`, `skipOccurrence`/`unskipOccurrence` in `RecurrenceEngine` + tests) — *Remaining: «این بار رد کن» UI action*
- [x] **P2-03** Explainable Persian NLP (`4eb5f4f` + removable extraction chips in `TaskEditorSheet`) — *Remaining: optional ambiguity prompt for bare hours*
- [x] **P2-04** Actionable Weekly Reflection (`0306a93`, `8bf8c4f`)
- [~] **P2-05** BYOK context transparency (`09ce3bf`) — *Remaining: per-context toggle checkboxes if needed*

### Release Hardening & Gates
- [ ] **RC-01** Accessibility, RTL & 200% font-scale audit (*0 hardcoded `Color(0x` in `feature/` confirmed*)
- [x] **RC-02** Public flavor privacy & merged manifest audit (minimal permissions confirmed; no analytics SDKs or private integrations)
- [x] **RC-03** Update checker semver & prerelease filtering (`6927c55`)

### Anti-Scope (Do NOT Build for v1.0)
- Separate habit tracker tab, social feeds, streaks/gamification economy, mandatory cloud/account, floating AI chatbot on Today, remote NLP for ordinary capture, architecture/DI/navigation rewrites, decorative gradients/bento clutter, private study sync in `public` flavor.
