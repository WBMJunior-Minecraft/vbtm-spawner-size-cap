# VBTM Spawner Size Cap

NeoForge 1.21.1. Mobs that come out of a **spawner or trial spawner are capped at 100% size**; everything else about
them (health, damage, gear, Apotheosis elite status, loot) is untouched.

Why: in the Vanilla But Then More pack, Apotheosis 8.9's elite system can turn a spawner mob into an elite with a large
`minecraft:generic.scale` modifier (Craig the goat is +300%), and Improved Mobs adds a random ±10% scale per mob. A giant
mob inside a spawner enclosure clips into the walls and Improved Mobs' block-breaking AI then eats the enclosure.

How: `FinalizeSpawnEvent` (LOWEST) remembers spawner/trial-spawner spawns in the mob's persistent data. On
`EntityJoinLevelEvent` the cap runs, and once more from a server task scheduled for after every join listener, so it
lands after Apotheosis (elite transform at LOWEST) and Improved Mobs (attributes at NORMAL) regardless of registration
order. Any `generic.scale` modifier with a positive amount is removed and the base is clamped to 1.0; shrinking
modifiers stay. The flag persists, so the mob is re-checked on every reload. One `INFO` line per capped mob names the
removed modifier ids. No mixins, no dependencies, same jar on client and server.

`-Dvbtm.sizecap.testAll=true` treats every spawn type as a spawner (test servers only).

Build: `gradle build` (ModDevGradle 2.0, Java 21).

## License

LGPL-3.0-only. See [LICENSE.md](LICENSE.md) and [COPYING](COPYING). By Wesley and Claude.
