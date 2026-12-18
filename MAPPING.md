# Pool & Plan ↔ Todoist mapping

How Pool & Plan reads and writes Todoist. Todoist is the only place data is stored; the website reads it in your browser and sends every edit back.

## Structure

| Todoist | Pool & Plan |
|---|---|
| Project **POOL**, section `ADMIN Tasks` | Board **ADMIN**, list **Tasks** |
| Project **MUSIC** (overflow of POOL), section `MUSIC Albums` | Board **MUSIC**, list **Albums** (same rule as POOL) |
| Project named `BOARD_Name`, e.g. `ADMIN_Example` | Board **ADMIN**, list **LCDLS**, marked *restricted editing* |
| **Inbox** project | Inbox view |
| Task in POOL or MUSIC with no section | Inbox view |
| Section `NOTES Config` | Pool & Plan's settings (hidden from all views) |
| Any other project | Its own board, named after the project; its sections are its lists |

### Section names: `BOARD List title`

- The **first space** separates board and list: the first word, written in capitals, is the board; everything after it is the list title.
  - `ADMIN Tasks` → board ADMIN, list "Tasks"
  - `ADMIN LCDLS` → board ADMIN, list "LCDLS" (list titles may be in capitals)
  - `ADMIN Buy & Sell` → board ADMIN, list "Buy & Sell"
  - `SELF-GROWING Reading` → board SELF-GROWING, list "Reading"
- A board name is one word. For two words use a hyphen (`SELF-GROWING`); the planner turns spaces in a new board name into hyphens.
- A section in POOL or MUSIC without a capitalised board word goes to an **Unsorted** board, so it is never hidden.
- Boards are shown in the order they first appear in POOL, unless the settings say otherwise. Lists keep Todoist's section order.

### Restricted lists (`BOARD_Name` projects)

These projects belong to another system (ADMIN_Example is synced with Notion by a separate routine).

- Shown with a *restricted editing* marker.
- Tasks inside can be edited and completed as usual; the Notion routine carries the change over.
- Tasks cannot be dragged into or out of the list, because that would move them between Todoist projects and break the Notion sync.

## Several Todoist accounts

Pool & Plan can read more than one Todoist account (⋯ menu → Todoist accounts). The first one connected is the **main** account.

- Each account is read with the same rules as above.
- **Boards with the same name are shown together.** ADMIN from one account and ADMIN from another become one ADMIN board holding the lists of both.
- **Every list stays in its own account.** Lists from other accounts carry the account's name, e.g. "LCDLS · gas_rnd". Tasks are saved back to the account they came from.
- **Every account's Inbox** is shown together in the Inbox view (tasks dictated through Claude land in gas_rnd's Inbox). Each task stays in its own account; new tasks made in the app's Inbox go to the main account. **Settings** come from the account that has a `NOTES Config` list (the main one if several do). Accounts → "Keep settings here" copies them to another account and deletes the old list. Other accounts contribute their lists only.
- **Moving a task between accounts is not possible**: Todoist can't move a task from one account to another, and copying would lose its comments, history and any Notion link. Dragging between lists of different accounts is blocked.
- **Placing a project from another account on a board:** a project like `LCDLS` that carries no board in its name shows as its own board. Dragging it onto another board (coming with write-back) records the placement in the `Layout` setting.

## Tasks

| Todoist field | Pool & Plan |
|---|---|
| `content` | Task name |
| `description` | Notes |
| `priority` 4 / 3 / 2 / 1 | P1 / P2 / P3 / P4 (Todoist stores P1 as 4) |
| `labels` | Labels |
| `parent_id` | Subtask of |
| `child_order` | Manual order inside a list, written back to Todoist, so its apps show the same order |
| `checked` | Done |
| `deadline` | Shown as a flag, read-only |
| `due` = `YYYY-MM-DD` | Date, no time (all-day) |
| `due` = `YYYY-MM-DDTHH:MM:SS` | Date and time = a time block |
| `duration` (minutes) | Block length |
| `due` = `YYYY-MM-DD` + `duration` (days) | Multi-day task without a time, from the due date over that many days |
| `due.is_recurring` + `due.string` | Repeat |

- **Fixed events are ordinary tasks.** There is no separate event type.
- **A block without a duration** in Todoist is shown as 60 minutes, but no duration is written back unless you change it.
- **Several blocks for one task** are made as subtasks, each with its own date and time.
- **Multi-day tasks without a time** (a trip, a 3-day workshop) use Todoist's due date as the first day and a duration in days. Todoist stores this faithfully, but its own apps don't display day durations, so in Todoist the task looks like a one-day task on its first day. In Pool & Plan it spans every day, in the all-day row and in Today and Upcoming.
- **Times are floating** (no timezone), i.e. in your local time, as Todoist does by default.

### Repeats

Todoist interprets every repeat; Pool & Plan never rewrites one on its own guess.

- **Changing the pattern:** pick a common repeat from the menu, or choose *Custom* and type exactly what you would type in Todoist (`every 2nd tue`, `every 3rd thu of the quarter`, …). The phrase goes to Todoist unchanged, and Todoist works out the dates.
- **Moving one occurrence** (dragging a repeating task to another day or time) sends the new date together with the unchanged phrase. Todoist moves that occurrence and keeps the pattern, like its own *reschedule*.
- **Completing** a repeating task completes that occurrence, exactly like ticking it in Todoist.
- **Drawing future occurrences** is the one thing Pool & Plan works out itself, to show a repeat across the week or month. It understands `every day`, `every 3 days`, `every weekday`, `every weekend`, `every week`, `every other week`, `every 2 weeks`, `every mon, wed, fri`, `every month`, `every 15th`, `every last day`, `every 2nd tue`, `every last friday`, `every year`, `every 2 years`, each optionally with `at 07:00`. For any other phrase it shows the next date only. That is a display limit; editing is never refused.

## Settings (`NOTES Config`)

One task per setting. The task name is the setting; its description holds the data as JSON.

| Task name | Holds |
|---|---|
| `Zones` | Zone names and colours |
| `Zone grid` | Which zone each half hour of the week belongs to |
| `Rules` | Automation rules |
| `Sorting` | Sorting chosen for each board |
| `Layout` | Board order and colours |
| `Order` | Your manual order in views that mix lists: Today, each day in Upcoming, each label |
| `Pomodoros` | Length, rules, and the alert's title and message |
| `Alerts` | ntfy server, topic, and whether task names are shown. "Show on this computer" stays with each browser |
| `Alert schedule` | Reminders already handed to ntfy, so any browser or device can skip or cancel them |

These tasks are hidden in Pool & Plan. Editing them by hand in Todoist works but is not needed. Because they live in Todoist, a browser that forgets its data (or a new device) gets them back as soon as the account is connected.

## Syncing

- On opening, the planner loads everything once, then asks Todoist only for changes: every minute, and whenever the tab comes back into focus.
- Every edit is sent straight away. If the connection drops, edits wait in a queue and are sent when it returns.
- If the same task changes in two places between checks, the last change to reach Todoist wins.
- Todoist allows 1,000 change checks and 100 full loads per 15 minutes per user; one check a minute stays far below that.

## Limits, on purpose

- The website stores nothing on a server. Your Todoist token stays in the browser of each device you connect.
- Nothing about Notion is handled here; the separate routine keeps Notion and Todoist in step.

### Events

- A task with the label `ev`, `evS`, `evC` or `evH` is an **event**; every other task is a task.
- Events without a time show in the calendar row (multi-day ones as bars); events with a time show in the agenda.
- Events appear in the lists like tasks (Today, Upcoming, Overdue, their CALENDAR list…) and on the calendar.
- Completing an event takes it off the lists; it stays on the calendar, faded, on its own date.
- **Event archive.** Events that are completed, or that started before today, are moved out of Todoist's task lists into `NOTES Archive` (POOL project of the account that keeps the settings), so Todoist never shows them as overdue or reschedules them:
  - One task per month, `Events 2026-12` (more parts, `(2)`, if a month is very full), one event per line as JSON: `{"id":…,"src":<original task id>,"t":title,"c":"evS","d":"2026-12-04","tm":"10:00","m":90,"n":3,"p":2,"x":notes,"done":true}`.
  - The line is written first; only when Todoist has it is the original task completed (not deleted, so its comments and files stay in Todoist's completed tasks).
  - Pool & Plan shows archived events on the calendar (completed ones faded) and opens them in a "Past event" window: corrections are saved to the line. With a date from today on and not completed, the event goes back to the lists as a normal task.
  - Deleting an archived event, or putting it back in the lists, leaves a short `"gone":true` line, so the completed original in Todoist is not archived again.
  - Recurring events: each past occurrence gets its own line, and Todoist moves the task to its next date.
- Events never move by themselves: "Reschedule" for overdue tasks and the rules for overdue tasks leave them alone.
- A completed event stays on the calendar, faded and struck through; it leaves the lists.
- Todoist keeps at most 24 hours of length, so a multi-day duration is kept as a last line in the description: `↔ 3 days`.
- Task durations are a Todoist Pro feature. On a free account Todoist drops them, so a time block's length (other than 1 h) is kept the same way: `↔ 1h 30 min`. Pro accounts keep Todoist's own duration and get no extra line. If Todoist drops a duration on an account it reports as Pro, the app switches that account to the description line.
- In the calendar each type has its colour: ev purple, evS mustard-khaki, evC red (as P1), evH brown. A priority (P1–P3) replaces it. Lists are not coloured.
- In the calendar row and month view, events come before tasks, in the order evH, ev, evS, evC (all-day before timed, then by time). Tasks follow, by priority.
- Clicking an empty spot in the month view or the calendar row adds an event on that day; you must pick its type. Every task with an event label is moved into `CALENDAR <Type>` (Ev, EvS, EvC, EvH) automatically, and a task has one event type: choosing another replaces it, and its colour and list follow.
- **Import calendar** (Pool & Plan menu) copies an `.ics` file or calendar link once, for example a calendar from Proton, into the same lists. Only events from today onwards; repeats stay repeating when Todoist can say the same thing, otherwise they become separate dates for the next 12 months. Importing again skips what is already there and corrects durations and times.
- Earlier labels (event, eventS, eventC, eventH, eventH2, evSug, evCump, evHome) and their CALENDAR lists are renamed once, automatically.

## Priority follows the time of day

- P2 = morning, P3 = afternoon, P4 = not placed. P1 is the only priority chosen by hand and is never changed.
- When a task's placement changes (a block is added, moved or removed, or a date is set without a time), Pool & Plan sets its priority: a block starting before 14:00 → P2, from 14:00 → P3, a date without a time or no date → P4.
- Events are left out: they keep the colour of their type (ev, evS, evC, evH) unless they are P1.
- Applied once to every task with a date (remembered as the `Auto priority` setting in NOTES Config); tasks without a date were left as they were.

## Reminders

Kept as the last line of the task's description, so Todoist never fires them; Pool & Plan sends them through ntfy:
`⏰ 10m, 90m, 2h, 1d, 1d@18:00, 0d@08:30, 2026-12-12 09:00`

- `10m`, `2h`, `1d`, any number of minutes/hours/days: before the start (needs a time).
- `Nd@HH:MM`: N days before the task's date (`0d` = on the day) at that time; works for tasks without a time, and follows repeating tasks.
- `YYYY-MM-DD HH:MM`: at that date and time.

