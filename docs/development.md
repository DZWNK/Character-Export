# WSL and Windows development

Run these commands from the checkout in WSL. The checkout needs JDK 11+, a populated Gradle wrapper and dependency cache, Python 3.9+ with jsonschema 4, WSL interop and Windows PowerShell. Windows needs java.exe and javaw.exe on PATH. The tested environment uses Linux JDK 11 and Windows JDK 17. The launcher uses the cached RuneLite dependency and prints its version.

| Command | Purpose |
|---|---|
| `./dev check` | Build once in WSL, check fictional data and readers, verify the copied jar, run Windows tests and a real file-lock check. No game launch. |
| `./dev launch` | Run check, then start that exact jar in an isolated Windows RuneLite developer window. Confirm registration, client-thread execution and the login screen. |
| `./dev watch` | Follow that window's run log and validate new exports. Start before login. Ctrl+C stops the watcher only. |
| `./dev watch --once` | Inspect the current run and prior recorded results without waiting or rebuilding. |
| `./dev verify` | Repeat check and require live evidence for the same jar. Run while watching or after closing the window. |

Exit codes are 0 for command success, 1 for an error and 2 for missing evidence. A successful launch proves startup only. Gradle can reuse up-to-date tasks. If game updates require a new client, refresh dependencies deliberately with `./gradlew build shadowJar --refresh-dependencies` before another launch. This refresh requires network access.

## Manual login and live checklist

1. Wait for the Jagex Accounts sidebar. If it is closed, click the white angular X with the **Jagex Accounts** tooltip. **Existing User** can display a download prompt in this window. Use **Add Jagex Account** in the sidebar and complete the official sign-in yourself. Select the character, then **Play Now**. On subsequent launches select a listed character. See [RuneLite's account guide](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).
2. Enable **Local holdings API**, character, bank, equipment and inventory in Character Export settings. Allow a tick after each action and wait for the matching watcher result. Stay on one character for the entire run.
3. Open the bank and check **3/3 observed** against a real singleton, a placeholder and a stack. Have one ordinary equippable item in inventory. Close the bank and wait for **closed**.
4. Equip or remove an unstacked item with the bank closed. Keep other inventory contents unchanged. The watcher checks that equipment changed and combined inventory and equipment quantities stayed constant.
5. Reopen the bank and wait for **reopen**. Hop worlds manually. Wait for a new holdings login ID and the **hop** result. Use **Sync Available** after hopping to refresh the individual inventory and equipment files.
6. Log out to the game login screen. Leave the window running until **logout** passes. The watcher compares the last observed inventory and equipment against the saved individual files, including exporter session and version. Events that happen between observations can be missed. Repeat a missed action with the watcher running.

No automated game input, login, credential copying or production imports. A live client still connects to RuneLite and game services. The developer command requests disabled RuneLite telemetry. Real sessions write private account files and logs under the dedicated Windows user's directory. Keep them local.

## Files and recovery

The root is `%USERPROFILE%\character-export-dev`. The script copies only the all-in-one test jar and its Windows helpers to `builds\<sha256>`. It uses `home\.runelite` for this developer profile and its exports, and `logs\<run-id>` for the startup probe, stdout, stderr, launcher output and report.json. The process ID is recorded separately. Never copy credentials or session files from the installed client.

The local WSL build/dev directory holds checked.json and latest.json. A clean build that removes these records requires another tracked launch. A changed jar needs a new launch. A second launch while the client is alive is refused. Close only the development window before starting a new build. Check launcher.log and the probe on startup failures. If a previously active client has exited, watch reports recorded observations and cannot collect new ones. A file timestamp alone is insufficient proof of a live export.

Use [the API reference](holdings.md) for document semantics and synthetic preview checks.

## Account overview tests

Run `./dev logout-test` to replay fast logout offline with fictional data and
a fixed clock. This needs only the WSL build cache. Tests hold the writer,
transfer arrows, deliver rapid stat and quest updates, and check both sides
of the final game tick. No live keybind or timed input is needed.

For live checks launch and watch as above. Enable **Account overview** and
**Local holdings API** along with character, quests, inventory, equipment and
bank. Click **Sync Available** before opening the bank. Run `./dev overview`
between actions. Check the unknown bank, open and close it, disable and
restore equipment, sync again, make a small XP gain, hop, sync and log out
at a normal pace. Confirm the final overview marks the login ended. Use
the next character to check a different login and separate directory.
The overview check validates file revisions. The original `verify` command
still requires the full holdings sequence including a swap and reopen.
