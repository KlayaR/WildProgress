# Wild Progress

Fabric 1.21.1 mod for the COBBLEVERSE pack: wild Pokémon follow your gym progress. Needs Cobblemon 1.8+ and Radical
Cobblemon Trainers (rctmod 0.19+), both in the pack. Server side: in multiplayer only the server needs it.

## Rules
- **Level**: wild Pokémon go up to the strongest Pokémon in your party + 5 (at least 10), never above the trainer level
  cap. Species that only exist above the limit don't spawn; nothing is scaled down.
- **Regions**: mostly the regions reached so far. Current region first, the one before less (×0.25), older ones
  rarely (×0.05). Regional forms count for their own region (Alola 7, Galar and Hisui 8, Paldea 9).
- **Regions ahead**: 3% of spawn attempts (generations 2 to 4 in Kanto, 3 and 4 in Johto, 4 in Hoenn); 0% hides them.
- **Generations 5 to 9**: one shared rate, from 3% to 45% of spawn attempts, rising with each of the 52 required
  trainers (+0.8 points each). In places where little else lives, they and the regions ahead stop at a small number around you.
- **After the Sinnoh champion**: every generation spawns freely; the level limit stays.
- **Catching**: balls bounce off wild Pokémon above the trainer level cap and drop back.
- Legendaries, mythicals, ultra beasts and raids are left to the pack. Covers walking, herds, alphas, fishing and Poké Snacks.

## In game
- **Mods > Wild Progress > settings**: every number above, with switches for levels, regions, catching and messages
  (needs Mod Menu and Cloth Config, both in the pack). Applies at once in singleplayer; a server uses its own file.
- `/wildprogress`: the current limits.
- `/wildprogress cleanup`: removes wild Pokémon within 256 blocks that don't fit the limits, such as those from before
  the mod. Leaves owned, legendary, shiny, named and leashed ones alone, and those in battle.
- `/wildprogress reload`: rereads `config/wildprogress.json`.

The last two are for operators and for the owner of a singleplayer world, with or without cheats.

## Build and test
Run with JDK 25; `pack_mods` in `gradle.properties` points at the pack's `mods` folder, whose jars it compiles against.

    gradlew build         the mod, in build/libs
    gradlew runGametest   headless server with the pack's spawns and trainers: thousands of spawns per stage of progress

## How it works
`ProgressInfluence` is a Cobblemon spawning influence, one per player. Each spawn pass rolls whether it is for
regions reached, regions ahead or generations 5 to 9, because weights alone would let them take over in biomes full of them. Two small mixins limit the
level a herd rolls. Cobblemon 1.8.4 has its own level-by-party step, but overwrites the result with the species' range.

## License
MIT, see `LICENSE`.
