# Farming observations v1

Enable **Additional Data → Farming observations**. The account file farming.json holds
the latest readings from this login. A hop, logout or disabling clears the
in-memory map. Old files may survive. Check the overview login before use.
This reveals which farming areas were visited. No exact coordinates or
movement history are saved.

* contract contains raw discussed, complete, level, type and count signals.
  contract_raw is the packed variable. contract_crop_signal uses the 51
  recognised type codes when the completion flag is clear. Confirm it at the
  guild. A cached signal does not establish an active assignment.
* areas maps each supported location to observed_at and patches. Each integer
  is the patch variable for that region. Names and IDs are defined in
  [PatchAreas](../src/main/java/com/dzwnk/exporter/PatchAreas.java). Numbered
  suffixes distinguish signals in catalogue order. Wait two game ticks on
  the ground floor outside instances. Other areas and ambiguous boundaries
  are skipped, including Catherby, Falador allotments and Fossil hardwoods.
  The load guard reduces stale reads but cannot prove a server update.
* seaweed north and south and birdhouses meadow_north, meadow_south,
  valley_northeast and valley_southwest store raw, state and first_seen_at
  per distinct reading. Map entries are absent until observed. An unchanged
  code after an unseen replant can retain the older time.
* estimated_ready_at is optional. Seaweed growth codes 4 through 7 have
  4 through 1 nominal ten-minute cycles left. Disease, skipped cycles and
  unknown phase affect the result. Seeded houses use first sighting plus
  50 minutes. Already seeded houses can be ready much earlier. Compare
  timestamps externally. The plugin saves readings during manual or scheduled exports.
  Expiry never changes an observed state into a confirmed harvest.

Reviewed 2026-12-26 against RuneLite 1.13.10. Sources include
[FarmingWorld](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/timetracking/farming/FarmingWorld.java),
[Produce](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/timetracking/farming/Produce.java),
[patch states](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/timetracking/farming/PatchImplementation.java)
and [BirdHouseTracker](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/timetracking/hunter/BirdHouseTracker.java).
Interface verification remains pending.
