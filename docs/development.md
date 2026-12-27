# WSL and Windows development

See the [1.0.0 testing checklist](1.0.0-test-plan.md) for the full session.

Run these commands from the checkout in WSL. The checkout needs JDK 11+, a populated Gradle wrapper and dependency cache, Python 3.9+ with jsonschema 4, WSL interop and Windows PowerShell. Windows needs java.exe and javaw.exe on PATH. The tested environment uses Linux JDK 11 and Windows JDK 17. The launcher uses the cached RuneLite dependency and prints its version.

| Command | Purpose |
|---|---|
| `./dev check` | Build once in WSL, check fictional data and readers, verify the copied jar, run Windows tests and a real file-lock check. No game launch. |
| `./dev launch` | Run check, then start that exact jar in an isolated Windows RuneLite developer window. Confirm registration, client-thread execution and the login screen. |
| `./dev watch` | Follow that window's run log and validate new exports. Start before login. Ctrl+C stops the watcher only. |
| `./dev watch --once` | Inspect the current run and prior recorded results without waiting or rebuilding. |
| `./dev verify` | Repeat check and require live evidence for the same jar. Run while watching or after closing the window. |

Exit codes are 0 for command success, 1 for an error and 2 for missing evidence. A successful launch proves startup only. Gradle can reuse up-to-date tasks. If game updates require a new client, refresh dependencies deliberately with `./gradlew build shadowJar --refresh-dependencies` before another launch. This refresh requires network access.

## Preview isolation

Run the launcher from this checkout. Its Windows profile, logs and staged
builds use `%USERPROFILE%\character-export-dev-1.0`. Keep earlier developer
sessions closed when comparing versions. Use fictional fixtures for reader
checks. Do not move sign-in data or character folders between installations.

## Sidebar checks

Confirm that all four sections start expanded in both settings and the sidebar.
Hover over the setting names for Local holdings API and Account overview.
Confirm that the descriptions explain how to use the files. In the sidebar,
check that the export button is visible above the sections and that existing files
say **Previous** before the first export. Expand and collapse each section without
exporting. After a bank export, hover over the schedule for the core count and over Saved for a timestamp.
Close the bank, export again and confirm the bank row says **Previous**.
In **Files & Tools**, copy the folder path, change the dropdown and confirm
the clipboard still contains the folder path. Copy the selected file path,
then use **Copy Item File Path**. The last path should end in `holdings.json`
without changing the dropdown. Keep account paths private.

## Manual login and live checklist

1. Wait for the Jagex Accounts sidebar. If it is closed, click the white angular X with the **Jagex Accounts** tooltip. **Existing User** can display a download prompt in this window. Use **Add Jagex Account** in the sidebar and complete the official sign-in yourself. Select the character, then **Play Now**. On subsequent launches select a listed character. See [RuneLite's account guide](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).
2. Enable **Local holdings API**, character, bank, equipment and inventory in Character Export settings. Keep Manual only selected. Click **Export All Data** now and after each action in steps 3–5, once the source loads. Wait for each watcher result. Stay on one character for the entire run.
3. Open the bank and check **Item snapshot: 3/3 saved** against a real singleton, a placeholder and a stack. Have one ordinary equippable item in inventory. Close the bank and wait for **closed**.
4. Equip or remove an unstacked item with the bank closed. Keep other inventory contents unchanged. The watcher checks that equipment changed and combined inventory and equipment quantities stayed constant.
5. Reopen the bank and wait for **reopen**. Hop worlds manually and click **Export All Data** after loading. Wait for a new holdings login ID and the **hop** result.
6. Log out to the game login screen. Leave the window running until **logout** passes. The watcher compares the last observed inventory and equipment against the saved individual files, including exporter session and version. Events that happen between observations can be missed. Repeat a missed action with the watcher running.

No automated game input, login, credential copying or production imports. A live client still connects to RuneLite and game services. The developer command requests disabled RuneLite telemetry. Real sessions write private account files and logs under the dedicated Windows user's directory. Keep them local.

## Files and recovery

The root is `%USERPROFILE%\character-export-dev-1.0`. The script copies only the all-in-one test jar and its Windows helpers to `builds\<sha256>`. It uses `home\.runelite` for this developer profile and its exports, and `logs\<run-id>` for the startup probe, stdout, stderr, launcher output and report.json. The process ID is recorded separately. Never copy credentials or session files from the installed client.

The local WSL build/dev directory holds checked.json and latest.json. A clean build that removes these records requires another tracked launch. A changed jar needs a new launch. A second launch while the client is alive is refused. Close only the development window before starting a new build. Check launcher.log and the probe on startup failures. If a previously active client has exited, watch reports recorded observations and cannot collect new ones. A file timestamp alone is insufficient proof of a live export.

Use [the API reference](holdings.md) for document semantics and synthetic preview checks.

## Account overview tests

Run `./dev logout-test` to replay fast logout offline with fictional data and
a fixed clock. This needs only the WSL build cache. Tests hold the writer,
transfer arrows, deliver rapid stat and quest updates, and check both sides
of the final game tick. No live keybind or timed input is needed.

For live checks launch and watch as above. Enable **Account overview** and
**Local holdings API** along with character, quests, inventory, equipment and
bank. Click **Export All Data** before opening the bank. Run `./dev overview`
after exporting each change. Check the unknown bank, open and close it, disable and
restore equipment, sync again, make a small XP gain, hop, sync and log out
at a normal pace. Confirm the final overview marks the login ended. Use
the next character to check a different login and separate directory.
The overview check validates file revisions. The original `verify` command
still requires the full holdings sequence including a swap and reopen.

## Offline checks for the combined preview

Run from the plugin root. Use a cached Gradle dependency set and JDK 11,
Python with jsonschema, and the [reader dependencies](consumers.md).
No account, network service, credentials or client launch are needed.

```bash
./dev offline
./dev readers
./dev diagnose build/account-preview
./gradlew --offline --no-daemon publicationSoak -PsoakSeconds=60
git diff --check
```

The first command builds the jars, runs Java, reader and watcher tests,
checks the signal reference and validates output against schemas. The
second exercises identical positive and negative cases across languages.
The soak publishes synthetic transfers into a new ignored build directory
and checks matching concurrent reads, alternating accounts and final login
markers. It finishes the current ten-capture batch before stopping. It does
not measure live game performance. Run ./dev check for the additional
Windows lock and recovery checks in WSL. Run ./dev logout-test for the
instant logout cases. No timed input from the player is necessary.

Review the staged filenames and scan for private data before any commit.
Keep integration and release separate. Reconcile the local clipboard
changes with the contributor branch and confirm the current Hub review
before a separately authorised push or submission.

## One owner session for stages 3 through 7

1. Build with ./dev check, then launch the isolated developer client with
   ./dev launch. The owner handles all login, gameplay and logout input.
   Keep character export and Account overview on. Use a normal world.
2. Before enabling the new switches, click **Export All Data** and run ./dev review --defaults. This
   checks all nine settings against the current overview. On a reused
   profile record the existing choices before deliberately switching them
   off. A reset checks disabled behavior only.
3. Enable the nine switches in the README table and use Export All Data.
   Run ./dev review. Check character combat level, quest points and account
   type against visible values. Compare Slayer points, streaks, blocks,
   toggles, prayer and Auto-weed ownership where available.
4. Visit an accessible patch and wait two game ticks. Check a familiar
   reward, tool or boss counter. Review the overview, copied file path,
   optional re-enable, hop and final logout with ./dev review after each
   transition. Click **Export All Data** before each logged-in check. Use ./dev overview for the wider file check if the original
   holdings sources are enabled. The owner can log out at a normal pace.
5. Record inaccessible panels, unobserved slots and untested timers separately.
   Never require a purchase, trade, exact timing, subscription or a scan
   of the bank. Matching revisions establish file consistency only.

Both review commands require the tracked jar and a matching login. Exit 2
means wait or correct settings. Exit 1 indicates a failed check. No new
game input is generated by either command.

## Simulated resource checks

Run `./gradlew --offline --no-daemon previewBenchmark`. This headless test
exercises the game event handlers, sidebar and single writer on a stub
client. It uses a 1,000-row bank and simulated item lookups. Each phase
warms up for 20 ticks then measures 100 ticks at a simulated interval of
600 ms. Reopen alternates closing and opening, inventory and bank change
one quantity each tick, signals changes Slayer points. The automatic mode uses the default change-driven updates. The combined mode
enables the nine additional datasets, overview and holdings. Legacy and
holdings use the same stub settings with the additional switches off.
The stub disables the rune pouch and has no live item, widget or network
lookups.

Capture measures elapsed time on the calling thread through the tick.
Drain measures the additional wait for a writer barrier. CPU is mean
calling-thread time when the JVM supports it. Writes and bytes are logical
file replacements in the account folder, determined from file metadata.
GC and peak sampled heap cover the entire test JVM, including the harness
and earlier phases. The writer drains between samples. In automatic mode each inventory
and bank burst changes one container every tick. Expect 100 replacements
per 100 ticks in each burst. Idle, unchanged reopen and unrelated signals
produce zero. The three manual modes wait for explicit export steps.
See HoldingsIntegrationTest for changes arriving during blocked writes.
The numbers are not live frame times, disk traffic or memory retained by
RuneLite. Profile matched real sessions separately with owner consent.

## Existing reader playtest

1. Use an isolated character folder, Auto and enabled original files.
   Check the saved frequency first. Start with a ready login, open the bank
   and check that bank.json appears after loading without a manual save.
2. Equip and remove one item quickly. Wait for the next game tick and
   file save. Reopen the final inventory and equipment files. Confirm the
   last position, including when there are no further changes.
3. Compare a placeholder and an actual single item in bank.json. Check that
   the owned stack appears once and the layout row keeps its slot separately.
4. Enable the API and overview and export with the bank open. After a gear
   change, verify that the legacy files update, the planner becomes cached
   and the capture ID stays fixed. Export again to renew the pair.
5. Switch to Manual only for the planner test below. Confirm that changing
   gear alone no longer changes the separate files. Restore the intended
   frequency after testing.

## 1.0 planner playtest

With setup and all categories expanded, open the planner. Confirm the export menu disappears, results grow with window height and **Back to exports** restores the previous section choices. Confirm the export menu scrolls in a short window.

Use the isolated developer client and a single character. Keep the watcher running through the bank, equipment, world hop and logout sequence above. For [planner coverage](planner.md), also check the following.

1. Leave history off. With Local holdings API off, open the planner and verify setup guidance. Enable the API and include character, quests, diaries and all three personal item sources. Export with the bank loaded.
2. Verify the saved time. Search for a stack, an equipped item and a placeholder. Compare the counts to the actual bank, inventory and worn gear. A placeholder alone must contribute nothing.
3. In Next steps compare Song of the Elves gaps, Barrows gloves progress, Fire cape doses and base skill targets to the account. Search quest entries and open a diary journal page before another export.
4. Change Activities from one to three island trips. Consumables should triple and tools stay at one. Compare gold XP and two potion batches to the ingredient counts. Check Quest prep against a completed quest and an unfinished one.
5. Compare Gear candidates for two stats. Check the weapon and shield combination. Review Bank insights and check a duplicate stack. Do not consume or sell anything for this test.
6. If testing history, enable Planner history in the isolated profile. Export twice on the same day and check for one daily sample. Supplies should request more samples. Turn history off and export again. Verify the history file remains unchanged.
7. Note the Current time and item totals. Close the bank and export. Verify Cached, the original timestamp and unchanged combined counts. Equip or remove one item and export again. Verify the change under Latest items while the plan retains its original locations. Reopen and export to return to Current. An individual export leaves the planner timestamp unchanged. Hop and verify Cached before opening the bank again. Log out and verify that the active plan clears. Restart and sign into the same character to check restoration without a new export.
8. Record any clipped text, slow searches, unexpected item variants or inaccurate recommendations. The file watcher checks published data. The sidebar still requires visual review.

## Measure local storage

Run `./gradlew --offline previewBenchmark` and then
`python3 examples/footprint.py` from the plugin root. The benchmark uses
fictional accounts and a 1,000-slot bank. Compare file replacements and
logical bytes written during a workload separately from retained file sizes.
The report also models the same bank document with two-space indentation.
Only sources available to the fixture are represented. Sizes depend on names,
item counts and loaded pages. For a private size summary, pass an account
directory to footprint.py. It counts top-level regular JSON files only.
It does not print their contents. Run `./dev readers` for the cross-language
fixture suite and `./dev check` for the release checks.
