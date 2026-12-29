# Account overview v1

Enable **Account overview** in Character Export, then use **Export All Data**.
The optional account_overview.json in the character folder indexes available datasets.
It defaults to off. Existing files stay on disk when settings are disabled.
Run `python3 examples/overview.py ACCOUNT_DIRECTORY` to inspect the index.

A reader should check [the schema](account-overview.schema.json), published_at
and login_ended. A running client can stop without writing a final update.
A snapshot alone cannot establish that a character is online. Treat every
entry from an ended login as historical, including partial data.

| Status | Meaning |
|---|---|
| observed | Successfully saved or confirmed for this login. An item_count of zero is an empty list. |
| cached | Earlier data, such as a closed bank or an ended login. |
| unknown | No confirmed publication for this source yet. An older file may exist. |
| disabled | The setting is off. Ignore older files. |
| partial | Limited coverage. Check individual sections, journal tasks or collection pages. |
| failed | The last attempted publication failed. An older copy may remain. |

Wait while pending is true. Follow refresh_hint if needed. Direct reads come
from client state, observed data includes interface observations and derived
data combines sources. A collection log can contain entries from prior logins.
Diary tier totals can be available when named tasks are incomplete.

## Matching revisions

Each login has a new login_id, including after a hop. The existing session_id
still describes a plugin instance. For separate files require the login_id
and match exported_at to file_exported_at. Follow the fixed file names in
the account folder. Slayer task uses the plugin-data/character-export
character folder. Earlier exports without these fields need a new capture.

last_observed records a saved observation or an explicit successful recheck.
last_changed records when the current published content was first saved in
this login. Unchanged automatic events can be skipped. In particular, repeated
checks do not require rewriting large files. item_count counts rows in items. The 1.0 bank file
keeps layout slots in a separate placeholders array. Older files can
include placeholders inside items. Use owned_quantity for ownership.

Holdings v1 keeps its own login identity. Match holdings_login_id and capture_id
to the [holdings pair](holdings.md) and check each container's own timestamps.
A snapshot describes the last full run. A personal item event in Auto,
a changed reading on bank reopen or individual export, or a change to the
enabled personal sources can set `changes_after_tick` and mark the existing
holdings entry partial. Treat the pair as historical in this case. The
rune pouch and seed vault are separate from the three holdings sources.
A new full capture clears the warning. Its absence cannot guarantee freshness.
Logout can mark an existing index ended without rereading the account.
Separate files can have newer data. Wait for another complete observation
before calculating synchronized totals. The overview is an index, not an
atomic transaction across files. Retry a mismatched revision and keep the
last known copy marked stale. See [the Python example](../examples/overview.py).

### Empty banks on first open

If RuneLite has not supplied a bank container this login, the exporter waits
for three consecutive game ticks with the bank visible, no visible PIN keypad,
zero occupied slots and positive capacity. It labels this fallback
`source: visible_bank_counter` in bank.json and `observed` provenance in the
overview. Missing or ambiguous counters cannot establish emptiness. A real
container takes priority. If one disappears, the fallback cannot replace its
contents during that login.
