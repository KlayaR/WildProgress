![Wild Progress](src/main/resources/assets/wildprogress/icon.png)

# Wild Progress

**The wild grows with your journey.** Wild Pokémon follow your team, your region and your gym wins, so every badge changes what you find in the grass.

## Why

I started a new COBBLEVERSE world and caught a level 50 Pokémon with one of my first Poké Balls, while my Charmander was level 5. The gyms were no longer a challenge before I had even met Brock.

The pack already has a great structure: four regions, a level cap for each gym, and a clear path from Kanto to Sinnoh. Wild Pokémon are the one part that doesn't follow it. Wild Progress connects them.

## What it does

**Wild levels that match your team.** Wild Pokémon go up to 5 levels above the strongest Pokémon in your party, and never above your current gym level cap. Species that only exist at higher levels wait until you are ready; nothing is scaled down to an impossible level.

**Regions that feel like regions.** In Kanto, you meet Kanto Pokémon. Reach Johto and Johto Pokémon take over, while Kanto's become less common. Regions still ahead give you an early glimpse now and then, about 3% of spawn attempts. Regional forms count for their own region.

**Every gym win opens the world a little more.** Generations 5 to 9 start as rare surprises, about 3% of spawn attempts, and climb with each of the 52 required trainers up to 45%. After the Sinnoh champion, every generation spawns freely.

**No more lucky level 50s.** Balls bounce off wild Pokémon above your gym level cap and drop back on the ground, so you don't lose them.

**Legendaries stay yours to design.** Legendaries, mythicals, ultra beasts and raids are never touched.

## For pack developers

- **No data pack changes.** It reads the current region, defeated trainers and level cap from Radical Cobblemon Trainers, and filters the spawns you already have.
- **Per player.** Each player gets spawns for their own progress.
- **Covers** regular spawns, herds, alphas, fishing and Poké Snacks.
- **Configurable.** Every number above has a setting in Mod Menu and in `config/wildprogress.json`, and levels, regions and catching can each be switched off.
- **Works with existing worlds.** `/wildprogress cleanup` removes wild Pokémon from before the mod that don't fit the player's limits. Owned, legendary, shiny and named ones stay.
- **Server side.** It adds no blocks, items or entities, so it can be added to or removed from an existing world.
- **Light touch.** It uses Cobblemon's own spawning influences, plus two small mixins for the shared level of a herd.

**Something you may want to know even without the mod:** Cobblemon 1.8.4 has a step that matches wild levels to the player's party (`PlayerLevelRangeInfluence`). From reading the code, it sets the level on the spawn's properties, but `PokemonSpawnAction.createEntity` then rolls a new one from the species' `levelRange`, so the step has no effect. In the pack's spawn data (DP v33), about 11% of entries start at level 40 or higher, and 74 of those are in the common bucket.

## Status

Version 0.3.1, an early version. Automated tests run thousands of spawns on a test server with the pack's spawn and trainer data, at several stages from the first steps in Kanto to the end of Sinnoh. No Pokémon appeared above the level limit, and regions ahead stayed at a few percent. Those tests cover plains only, without the rest of the pack's mods, and it still needs real play time.

## Requirements

Minecraft 1.21.1, Fabric, Cobblemon 1.8+, Radical Cobblemon Trainers 0.19+. All of them are already in COBBLEVERSE.

## License
MIT, see `LICENSE`.
