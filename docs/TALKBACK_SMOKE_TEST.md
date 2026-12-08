# Pulse: TalkBack smoke test (by hand)

Device: Redmi Note 9 Pro (LineageOS, Android 15). App: `com.pulse.study` (debug build installed).
Time needed: about 20–25 minutes. Areas: swipe actions, the Undo message, the focus screen, and the analytics charts in RTL.

Why by hand: TalkBack ignores taps and swipes sent from the computer over adb, so every gesture below has to be done on the phone.

---

## 0. Before you start

### 0.1 Turn TalkBack on and off
- **On:** Settings → Accessibility → TalkBack → turn on **Use TalkBack** → Allow. Or ask me and I'll turn it on over adb.
- **Off (while TalkBack is on):** go to Settings → Accessibility → TalkBack, touch the switch once, then **double-tap** it.
- **Emergency off:** hold **two fingers** on the screen for about 5 seconds. Or ask me.
- **Optional shortcut:** in Settings → Accessibility → TalkBack, turn on the **TalkBack shortcut** and pick "Hold volume keys". Then holding both volume keys for 3 seconds toggles TalkBack.

### 0.2 Persian speech (important)
The phone's language is English, but Pulse is in Persian. If the speech engine has no Persian voice, TalkBack may skip Persian text or read it badly.
1. Settings → System → Languages → **Text-to-speech output** → Preferred engine: **Speech Services by Google**.
2. Tap the gear icon → **Install voice data** → **Persian (فارسی)** → download.
3. Go back and press **Play** to check it works.

If Persian isn't available, still run the test and note "no Persian voice". Focus order, actions and timing can be checked without it.

### 0.3 TalkBack gestures you'll need
| Gesture | What it does |
|---|---|
| Touch an item once | Moves focus to it and reads it |
| Double-tap anywhere | Activates the focused item |
| Swipe right / left (one finger) | Next / previous item |
| Two-finger swipe up / down | Scroll |
| Three-finger tap (or swipe up then right) | TalkBack menu → **Actions** |
| Swipe down then left | Back |

The item with focus has a **green rectangle** around it.

### 0.4 Setup
1. Open Pulse on the **Today** (امروز) tab, in **portrait**.
2. Keep this file or a notes app open on the computer and write the result of each step as you go.

---

## 1. Today screen: reading order (warm-up, 3 min)

1. Touch the date at the top (۱۷ آذر ۱۴۰۵). Then swipe right one item at a time down to the bottom tab bar.
2. Record:
   - [ ] **1a** Order: does it go date → subtitle → offline chip → settings → week strip → summary card → tasks → tabs? Note anything that jumps around.
   - [ ] **1b** Subtitle "روز ۱۲ · 1 Hospital + Neuro": is the "1" read as an **English** number? (Expected: yes, a known bug.)
   - [ ] **1c** Week days: each should be read like "۱۷، شروع‌نشده، امروز".
   - [ ] **1d** Tabs at the bottom: are they read as "checked / not checked" (a known bug) or as "tab, 1 of 4"?
   - [ ] **1e** Is the selected tab name **امروز** read twice?
   - [ ] **1f** Is there an extra stop on the grey "Pulse" title bar at the very top?

---

## 2. Swipe actions, the Undo message (8 min)

Use the **"Imaging & Coma"** task card that has the round checkbox, not the "قدم بعدی پیشنهادی" card above it.

### 2.1 Actions on the card
1. Touch the card once.
   - [ ] **2a** What is read? It should be title + subtitle and end with "**Actions available**".
2. Three-finger tap → **Actions**.
   - [ ] **2b** Are **تکمیل** (complete) and **انتقال** (move) listed? Anything else?
3. Double-tap **تکمیل**.
   - [ ] **2c** Is the task marked done? Is anything announced?

### 2.2 Undo message
As soon as you do 2.1 step 3, a dark message with an **Undo** button appears at the bottom. **Start counting seconds.**
- [ ] **2d** Is the message read out on its own, without you touching it?
- [ ] **2e** Swipe right repeatedly to reach **Undo**. Did you get there before it disappeared? How many seconds did you have? (Expected: about 6 seconds, which is too short; a known bug.)
- [ ] **2f** If you reached it, double-tap Undo. Does the task come back unchecked? Is that announced?
- [ ] **2g** Is the message and the button read as **one** announcement or as two separate ones?

### 2.3 Move action
1. Focus the same card again → three-finger tap → Actions → **انتقال**.
   - [ ] **2h** Does the task move? Does an Undo message appear and get announced?
2. Undo it the same way as in 2.2 if you can reach the button in time.

### 2.4 Normal swipe with TalkBack on (optional)
- [ ] **2i** Swipe the card with **two fingers** left or right. Does the swipe still work, or does it only scroll? Just note the result; either is acceptable.

### 2.5 Task sheet
1. Focus a task card and double-tap it. A bottom sheet opens.
   - [ ] **2j** Where does focus land first? (Expected: the **drag handle**; a known bug. It should be the task title.)
   - [ ] **2k** Are the buttons read clearly: "۲۵ پومودورو" and "انتقال به فردا"?
   - [ ] **2l** Does **back** (swipe down then left) close the sheet and return focus to the card?

---

## 3. Focus screen (6 min)

1. On a task card, find the play button "**شروع تمرکز**" (start focus) and double-tap it. You can also use the "۲۵ پومودورو" button in the sheet.
   - [ ] **3a** When the focus screen opens, is anything announced (screen name or task name)? Where is focus?
2. Swipe right through every item on the screen.
   - [ ] **3b** Is the **remaining time** read in Persian digits and in a sensible way (for example "۲۴ دقیقه و ۳۰ ثانیه", not "24:30")?
   - [ ] **3c** Does TalkBack keep announcing **every second** while the timer runs? (That would be noisy and bad.)
   - [ ] **3d** Are the **pause / resume / stop** buttons labeled? Does the label change after you press pause, for example to "ادامه"?
   - [ ] **3e** Any buttons read as just "button" with no name? Write down where they are.
3. Let it run for 1 minute.
   - [ ] **3f** Is progress announced at all, for example at each minute? Note "none" if so; this is fine as long as it's quiet.
4. Go back (swipe down then left).
   - [ ] **3g** Does it return to Today with focus on the task you started? Does the timer keep running or stop? Is there a confirmation?

---

## 4. Analytics charts in RTL (6 min)

1. In the bottom tab bar, focus **آمار** (stats) and double-tap.
   - [ ] **4a** Is the switch to the new tab announced?
2. Swipe right through the whole screen; use a two-finger swipe up to scroll.
   - [ ] **4b** Is each chart read with a **summary** (title + what it shows), not silence or "image"?
   - [ ] **4c** Study-vs-distraction bars: is each bar read with **label + value** (for example "مطالعه، ۴۵ دقیقه")?
   - [ ] **4d** Score sparkline: is there a summary such as the trend or the last value?
   - [ ] **4e** Are all numbers read in **Persian** (no English digits, no "%" read oddly)?
   - [ ] **4f** **RTL order:** within a chart, does reading go from **right to left** (oldest → newest in Persian order) and match what you see?
   - [ ] **4g** Is any chart split into many tiny meaningless stops (each line segment, axis tick, etc.)?
3. Look at the screen with your eyes, too.
   - [ ] **4h** Do the bars and labels line up correctly in RTL? Are any labels overlapping, cut off, or mirrored the wrong way?

---

## 5. Settings and the offline chip (2 min, optional)

1. Focus the **آفلاین** chip.
   - [ ] **5a** Is it read as "به سرور متصل نیست؛ برای ورود به تنظیمات برو" **plus** "آفلاین" again (repeated)?
2. Double-tap it → Settings opens.
   - [ ] **5b** Is focus at the top of Settings? Does back return to Today?

---

## 6. Finish

1. Turn TalkBack **off** (section 0.1), or ask me to do it.
2. Send me your notes. A short format is fine:

```
1a ok | 1b yes English | 1d checked/not checked | 1f yes extra stop
2a ok, actions available | 2b both | 2c ok, said "done"
2d announced | 2e no, ~5 s, didn't reach Undo | 2g two announcements
2j drag handle first | 2l ok
3a nothing announced | 3b "24:30" in English | 3c no | 3d ok
4b ok | 4c bars no values | 4f order reversed | 4h ok
```

Anything unexpected is worth a line, even if it isn't on this list.

---

## Known issues (found before this test)

| ID | Where | Issue |
|---|---|---|
| T1 | Today subtitle | English "1" mixed with Persian digits |
| T2 | Bottom tabs | Read as checkboxes instead of tabs |
| T3 | Bottom tabs | Selected tab name read twice |
| T6 | Today header | Subtitle and past days have very low contrast |
| T7 | Top of app | Legacy "Pulse" title bar, extra TalkBack stop |
| U1 | Undo message | Disappears after a fixed 6 s, ignores "Time to take action" |
| U2 | Undo message | A queued Undo can be dropped when more than 3 messages pile up |
| U3 | Undo message | Message and button may be announced separately |
| S1 | Task sheet | Focus lands on the drag handle first |

These are only confirmed or ruled out by the test above; the fixes come after it.
