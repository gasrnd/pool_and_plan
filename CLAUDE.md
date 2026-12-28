# Pool & Plan: handoff for the next session

Read this first. It is what a new Claude session needs to keep working on Pool & Plan without the old chat (archived 2026-12-22).

## Who and how

- **User:** Gas, writes in Spanish or English. **Answer in the language of their latest message.** Timezone Europe/Madrid (sometimes Atlantic/Canary).
- **Phone:** GrapheneOS (no Google services, no Google voice input). **Computer:** Firefox (no Web Speech API).
- **Push after every change.** The user allowed it once and for all: build, test, commit, push to `main`, then say what changed and the version.
- Keep replies short: what changed, the version, what was tested, what couldn't be tested (real phone, real Todoist).
- When a request is ambiguous and cheap, do the reasonable thing and say which reading you took. Ask only when it changes what gets built.

## Hard rules (security and scope)

- **Never read the user's Todoist through the Todoist MCP connector** in a coding session. "I don't want you reading all my Todoist data here. Only the tool reads it and displays it." Test with fake data only.
- Todoist tokens live **only** in the user's browser/app storage (`localStorage` key `poolplan.todoist.accounts`). Never put tokens or secrets in the repo.
- Android signing key lives only in GitHub secrets: `PP_KEYSTORE_B64`, `PP_KEYSTORE_PASSWORD`, `PP_KEY_PASSWORD`, `PP_KEY_ALIAS=poolplan`. The user added them by hand (this environment can't set Actions secrets). `*.jks`/`*.keystore` are gitignored.
- The user does **not** edit tasks in Todoist anymore ("ya que tengo la app no voy a editar tareas en Todoist. Está decidido"). Don't build Todoist-side watchers.

## What it is

A personal GTD planner. Todoist is the backend (two accounts):
- **gas_rm**: personal, the main account (its Inbox and boards).
- **gas_rnd**: automation account; holds a `pool` project. **Claude's Todoist connector is signed in to gas_rnd.**

Layout: a pool of tasks (boards → lists) on the left, a 06:00–23:00 calendar for time blocking on the right, Routine zones shaded behind the calendar.

- Repo: `gasrnd/pool_and_plan` (formerly pool_and_week). Web: https://gasrnd.github.io/pool_and_plan/ (GitHub Pages from `main`).
- Android wrapper app: built by GitHub Actions, released as `android-N` (version 1.0.N), installed by the user with **Obtainium**. Latest: android-25 (1.0.25).

## Files

- `src/app.html`: the whole web app (HTML+CSS+JS in one file, ~3,900 lines). Edit this.
- `build.py`: builds `index.html` and `version.txt` from `src/app.html`; stamps the version (UTC build time, shown in the app menu). **Run after every change.** Never edit `index.html` by hand.
- `todoist-mapping.js` (`PPMap`): pure mapping Todoist ↔ boards/lists/tasks. `MAPPING.md` documents it. `node test/mapping.test.js`.
- `android/`: Kotlin WebView wrapper + two home-screen widgets.
- `test/e2e/`: browser tests against a fake Todoist (see Testing).

## Architecture notes (web)

- State: `items` Map (kinds: project, task, session = time block, zonegrid…), `byKind(kind)`.
- Writes: `put()` → `tdPut` → `tdMarkDirty` → `tdFlushDirty` → `tdTaskPair` → `PPMap.diffTask` → `tdSend` queue (Todoist Sync API v1 commands). New tasks get temp ids; `TD.tempMap[temp]` gives the real id once synced. Things that need the real id (manual order, attachments) poll for it: `placeNewTask`, `attAfterCreate`.
- Accounts: `TD.accounts[ai]`; `TD.taskAcc.get(id)` = account index; section keys are `"ai|sectionId"`. Tasks can't move between accounts.
- Views: `st.view` = `board` | `plan` | `zones` (Routine). Phones also have **Calendar** = `plan` + `st.calOnly` (`calView()`; CSS class `calonly`, `body[data-view=cal]`). Lists: `st.proj` = `@today`, `@days` (Upcoming: Overdue, 14 days, Later), `@periodic`, `@labels`, `b:BOARD`.
- Header: `placeRailOpts()` puts the round green **+** (New task) and the green rounded-square **mic** (both 26 px) after the board drop-down in Plan, after the tabs in Board/Routine/Calendar. Routine is in the app menu (`#m-routine`), not in the tabs.
- `ppOpen(kind,id,from,list)` / `ppView(from,list)`: entry points used by the Android app/widgets. `from='list'` → Board on that list; `from='cal'` → Calendar view (phones).

## Rules already agreed (don't undo)

- **Calendar shows only events and time blocks.** Events = labels `ev`, `evS`, `evC`, `evH` (type colour unless P1). Tasks without a time are not on any calendar view, including Month (changed 2026-12-22). Completed events stay on the calendar; past/completed events are archived into NOTES › Archive (one task per month, JSON lines).
- **Upcoming/Later:** a repeating task shows once, on its real Todoist date (the pending occurrence). If overdue, it's in Overdue. User likes Later as is. Timed repeating tasks are blocks and show on every occurrence.
- **Durations** (free Todoist plan): stored in the description as `↔ 1h 30 min`.
- **Priority by placement:** block before 14:00 → P2, from 14:00 → P3, date without time or no date → P4; P1 never changed; events untouched. Setting `Auto priority`.
- `p1`–`p4` as a word in any title sets the priority and is removed.
- **persistent** label: ticking sends the task back to its template (no date, not completed); a persistent sub-task gets the parent's name + a free number. (Offered, not decided: dropping the number. Same-name sub-tasks are fine in Todoist.)
- Settings (Pomodoros, Alerts, Alert schedule, Auto priority, Layout…) live in NOTES › Config of the account that holds them.
- Links `[text](url)` are clickable everywhere, also in alerts.
- Right-click menu on tasks (Todoist-style): add above/below, edit, dates, priority flags, complete, Move to… (filterable, scrolls), duplicate, delete (two clicks).
- Blocks resize from both the top and bottom edge.
- **New task (+, also from the widget):** the cursor waits in the name; on Android `PPAndroid.showKeyboard()` brings up the keyboard. Enter saves; **Save & add another** (or Shift+Enter) saves and opens a fresh one with the same preset. The name is read like quick add on save (`quickFd` → `parseQuick`, English words): dates (today, tomorrow, friday, 15/1…), `8:00`/`8am`, durations (`1h`, `30m`, `1h30`, `for 1h`), p1–p4, `@label`, `#Board`, `/List` (also matched by one word of a list's name), `every …` (custom repeat). The user wants fewer clicks everywhere; for other flows, **propose first, change only once approved**. Declined for now: Spanish date words.
- **Multi-select (Todoist-style):** hold a card on the phone (holding then dragging still moves it), Ctrl/Shift+click on the computer; taps then add/remove; a top bar `#selbar` acts on all (complete, today, tomorrow, ⋯ = the right-click menu in multi mode, `bulkCtx`). Esc or ✕ clears. Calendar blocks are not selectable.
- **Inbox view shows every account's Inbox** (so tasks Claude adds to gas_rnd's Inbox appear). New tasks made in the app's Inbox go to the main account.
- **Attachments:** Attach file, **Paste image** button, or Ctrl+V in the task window; new tasks hold them until Todoist has the task. Pasted images are named `Pasted YYYY-MM-DD HH.MM.SS.png`.

## Voice input (current design)

GrapheneOS has no speech service and Firefox has no Web Speech API, so **the mic opens Claude** in a new chat (Android: the Claude app, `com.anthropic.claude`, via `https://claude.ai/new?q=…`, then its launcher, then the website; web: a new tab). The link prefills `CLAUDE_PROMPT` (in `src/app.html` and `MainActivity.kt`, keep both in step): a Spanish instruction to create the dictated task in gas_rnd's Inbox, today by default, ending in "Tarea: " so the user dictates right after it; if Claude sends it alone, it asks "¿Qué tarea?". Claude can't delete its own chat or close the app: incognito is the way to leave no chat behind. The user dictates there; Claude creates the task with the Todoist connector (gas_rnd Inbox, today if no date). A skill `pool-plan-voice-task` was proposed for this (gas_rnd Inbox, today by default, time, `↔` duration, p1–p4, one-line reply). Suggested flow: mic → Claude → incognito (ghost) → Claude's mic → task created → close.
The old in-app dictation code (`openDictated`, `dictateSave` via Todoist quick add, native `SpeechRecognizer`/`RecognizerIntent` in `MainActivity`) is still there but not wired to the mic. Offline alternatives if wanted later: FUTO Voice Input or Marmalade STT (F-Droid) on the phone; Whisper in the page for Firefox.

## Android app and widgets

- `MainActivity.kt`: WebView on `https://gasrnd.github.io/pool_and_plan/?app=1`, JS bridge `PPAndroid` (`PPBridge.kt`: `setSnapshot`, `snapshotDone`, `dictate` → opens Claude, `showKeyboard`, `clipImage` → clipboard picture as `{name,type,b64}`), `openIntent(kind,id,from,list)`, file chooser, `onPermissionRequest` for its own pages.
- Widgets read a JSON "snapshot" the page pushes (`androidSnap`, `snapLists`, `snapDays`); WorkManager refresh every 30 min loads `?snapshot=1` in a hidden WebView; coming back to the app also pushes a fresh one. **No refresh buttons** (user's choice).
- **List widget** (`ListWidget.kt`, `ListWidgetService.kt`): chosen list; header with mic (→ Claude) and a filled green **+** at top right; rows styled like calendar blocks with a ring. Taps open the app in **Board** on that list. Tapping a row's **ring completes the task** without opening the app: all row taps go through `WidgetAction` (invisible trampoline; a widget list has one tap template); the ring drops the task from the stored picture (`Store.dropTask`) and `CompleteWorker` opens the page invisibly with `?snapshot=1&complete=ID`, which completes it like the app and pushes a new picture.
- **Calendar widget** (`CalWidget.kt`, `GridRenderer.kt` bitmap for day views): views 1·3·5·W·M; month view has **‹ ›** (one month back to six ahead; tapping the month name returns to now; `Store.calMonth`). Month is drawn as one picture (`MonthRenderer`) under a static 6×7 tap grid (`mr*`/`mt*`): built from rows of small views added at run time it showed "can't load widget" on the phone, though it passed every local test. Taps open the app in **Calendar** view. Background 45 % in system (Material You) colours.
- **RemoteViews only accept a few view types** (LinearLayout, FrameLayout, RelativeLayout, TextView, ImageView, ListView, …). A plain `<View>` broke the widget once ("can't load widget"); use a TextView as a spacer.
- Build: compileSdk 35, targetSdk 34, minSdk 26, AGP 8.7.3, Kotlin 2.0.21, Gradle 8.11.1. Workflow `.github/workflows/android.yml` signs with the secrets and publishes the release. Check with `gh run list -R gasrnd/pool_and_plan` and the releases API.

## Testing

- Browser tests: `test/e2e/*.js` with Playwright 1.49.1 and system Chrome (`CHROME=/usr/bin/google-chrome`; Playwright's own browser download may be blocked). `npm i playwright@1.49.1`, then `node test/e2e/ctx_test.js` etc. They load the built `index.html` against `test/e2e/fakeTD.js`, a small stateful fake of the Todoist API v1 (sync commands incl. item_reorder, completed endpoints, a rough `/tasks/quick`). Uploads and multiple accounts are faked inside the tests that need them (`paste_test.js`, `inbox2_test.js`). Every test prints `errors []` when the page threw nothing.
- Can't be tested here: the real Todoist API, the real phone (widgets, Claude app link, clipboard on GrapheneOS). Say so in replies.

- Widget tests: `android/app/src/test/.../CalWidgetTest.kt` (Robolectric) builds the calendar widget in every view, sends it through a parcel and applies it; workflow `widget-test.yml` runs them on each push to `main` that touches `android/`.

## Open threads

- Upcoming: the user may later want overdue repeating tasks to hint their next date ("siguiente: lun 28") or a "Skip to next" action. Not requested yet.
- Calendar view: interpreted as phone-only. If the user meant the desktop too, show `#tab-cal` there.
- Waiting for real-device feedback on: calendar widget month view, redrawn as a picture (1.0.25), mic → Claude flow, Paste image on the phone.
