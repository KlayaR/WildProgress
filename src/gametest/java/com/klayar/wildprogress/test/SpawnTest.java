package com.klayar.wildprogress.test;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.CobblemonItems;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.pokeball.ThrownPokeballHitEvent;
import com.cobblemon.mod.common.api.pokeball.PokeBalls;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.spawning.SpawnCause;
import com.cobblemon.mod.common.api.spawning.detail.EntitySpawnResult;
import com.cobblemon.mod.common.api.spawning.spawner.FishingSpawnerFactory;
import com.cobblemon.mod.common.api.spawning.spawner.PlayerSpawner;
import com.cobblemon.mod.common.api.spawning.spawner.PlayerSpawnerFactory;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.gitlab.srcmc.rctmod.api.RCTMod;
import com.gitlab.srcmc.rctmod.api.data.save.TrainerPlayerData;
import com.klayar.wildprogress.Cleanup;
import com.klayar.wildprogress.Config;
import com.klayar.wildprogress.Generations;
import com.klayar.wildprogress.Progress;
import com.klayar.wildprogress.ProgressInfluence;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ServerLevelData;

public class SpawnTest implements FabricGameTest {
	private static final int PASSES = 3000;

	private record Sample(int total, int highest, TreeMap<Integer, Integer> generations, int herdSized) {
		double share(int from, int to) {
			return total == 0 || from > to ? 0 : generations.subMap(from, true, to, true).values().stream().mapToInt(i -> i).sum() / (double) total;
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
	public void spawnsFollowProgress(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		BlockPos ground = helper.absolutePos(new BlockPos(0, 1, 0));
		player.teleportTo(level, ground.getX(), ground.getY(), ground.getZ(), 0, 0);
		level.setDayTime(6000);
		helper.runAfterDelay(200, () -> {
			run(helper, player, level);
			helper.succeed();
		});
	}

	private static void run(GameTestHelper helper, ServerPlayer player, ServerLevel level) {
		TrainerPlayerData data = RCTMod.getInstance().getTrainerManager().getData(player);
		log("series known: " + RCTMod.getInstance().getSeriesManager().getSeriesIds() + ", current: " + data.getCurrentSeries());
		for (String id : List.of("kanto", "johto", "hoenn", "sinnoh")) {
			var graph = RCTMod.getInstance().getSeriesManager().getGraph(id);
			log(id + " required trainers: " + graph.stream().filter(n -> !n.isOptional()).count() + " of " + graph.size());
		}
		data.setCurrentSeries("kanto");

		party(player, 5);
		Progress start = Progress.of(player);
		Sample sample = check(helper, player, level, "Kanto start, level 5 starter");
		helper.assertTrue(start.levelLimit() == 10, "limit should be 10, is " + start.levelLimit());
		helper.assertTrue(sample.share(2, 4) > 0 && sample.share(2, 4) < 0.08, "regions ahead should be a few percent");
		Config.get().upcomingRegionsPercent = 0;
		helper.assertTrue(check(helper, player, level, "Kanto, regions ahead at 0%").share(2, 4) == 0, "0% must hide regions ahead");
		Config.get().upcomingRegionsPercent = 3;

		party(player, 50);
		Progress strong = Progress.of(player);
		check(helper, player, level, "Kanto start with a level 50");
		helper.assertTrue(strong.levelLimit() == strong.gymCap(), "gym cap must win over a level 50, limit " + strong.levelLimit());

		catching(helper, player, level, strong.gymCap());
		crowding(helper, player, level);
		fishing(helper, player, level);
		cleanup(helper, player, level);
		toggles(helper, player, level);

		for (String id : List.of("kanto_brock", "kanto_misty")) {
			Progress before = Progress.of(player);
			data.addProgressDefeat(id);
			Progress after = Progress.of(player);
			log("after " + id + ": " + after + " later share " + after.laterShare());
			helper.assertTrue(Math.abs(after.fraction() - before.fraction() - 1 / 52.0) < 1e-9, "one win must count as one of 52");
			helper.assertTrue(after.gymCap() > before.gymCap(), "a win must raise the gym cap");
		}

		data.addSeriesCompletion("kanto");
		data.setCurrentSeries("johto");
		check(helper, player, level, "Johto start");

		data.addSeriesCompletion("johto");
		data.addSeriesCompletion("hoenn");
		data.setCurrentSeries("sinnoh");
		check(helper, player, level, "Sinnoh start");

		data.addSeriesCompletion("sinnoh");
		check(helper, player, level, "All regions completed");
	}

	private static PokemonEntity wild(ServerLevel level, ServerPlayer player, String properties) {
		PokemonEntity entity = PokemonProperties.Companion.parse(properties).createEntity(level, player);
		entity.setPos(player.position().add(3, 0, 3));
		level.addFreshEntity(entity);
		return entity;
	}

	private static void catching(GameTestHelper helper, ServerPlayer player, ServerLevel level, int cap) {
		Map<String, Boolean> expected = Map.of("rapidash level=" + (cap + 1), true, "rattata level=" + cap, false, "articuno level=60", false);
		expected.forEach((properties, refused) -> {
			PokemonEntity target = wild(level, player, properties);
			EmptyPokeBallEntity ball = new EmptyPokeBallEntity(PokeBalls.getPokeBall(), level, player, CobblemonEntities.EMPTY_POKEBALL);
			ThrownPokeballHitEvent event = new ThrownPokeballHitEvent(ball, target);
			CobblemonEvents.THROWN_POKEBALL_HIT.emit(event);
			log("ball on " + properties + ": " + (event.isCanceled() ? "refused" : "allowed"));
			helper.assertTrue(event.isCanceled() == refused, "wrong catch result for " + properties);
			target.discard();
		});
	}

	private static void crowding(GameTestHelper helper, ServerPlayer player, ServerLevel level) {
		List<PokemonEntity> visitors = List.of(wild(level, player, "deerling level=8"), wild(level, player, "deerling level=8"));
		visitors.forEach(entity -> entity.addTag("keep"));
		Sample sample = check(helper, player, level, "Kanto with two later visitors around");
		helper.assertTrue(sample.share(5, 9) == 0, "no more visitors while two are around");
		visitors.forEach(Entity::discard);
	}

	private static void cleanup(GameTestHelper helper, ServerPlayer player, ServerLevel level) {
		Cleanup.run(player);
		Map<String, PokemonEntity> gone = new TreeMap<>(), kept = new TreeMap<>();
		for (String p : List.of("miltank level=39", "rapidash level=40")) gone.put(p, wild(level, player, p));
		for (String p : List.of("rattata level=5", "articuno level=60", "rapidash level=40 shiny=yes")) kept.put(p, wild(level, player, p));
		PokemonEntity named = wild(level, player, "miltank level=39");
		named.setCustomName(net.minecraft.network.chat.Component.literal("Bella"));
		kept.put("named miltank", named);
		Pokemon own = PokemonProperties.Companion.parse("miltank level=39").create(player);
		Cobblemon.INSTANCE.getStorage().getParty(player).add(own);
		kept.put("own miltank", own.sendOut(level, player.position().add(2, 0, 2), null, e -> kotlin.Unit.INSTANCE));
		List<PokemonEntity> deerling = new java.util.ArrayList<>(), miltank = new java.util.ArrayList<>();
		for (int i = 0; i < 5; i++) {
			deerling.add(wild(level, player, "deerling level=8"));
			miltank.add(wild(level, player, "miltank level=10"));
		}

		int removed = Cleanup.run(player);
		long later = deerling.stream().filter(Entity::isAlive).count();
		log("cleanup removed " + removed + ", later generations kept " + later + " of 5");
		helper.assertTrue(miltank.stream().filter(Entity::isAlive).count() == 2, "two from regions ahead may stay");
		gone.forEach((name, entity) -> helper.assertTrue(entity.isRemoved(), name + " should be removed"));
		kept.forEach((name, entity) -> helper.assertTrue(entity != null && !entity.isRemoved(), name + " must be left alone"));
		helper.assertTrue(later == 2 && removed == 8, "wrong cleanup count");
		kept.values().forEach(Entity::discard);
		deerling.forEach(Entity::discard);
		miltank.forEach(Entity::discard);
		Cobblemon.INSTANCE.getStorage().getParty(player).remove(own);
	}

	private static void toggles(GameTestHelper helper, ServerPlayer player, ServerLevel level) {
		Config config = Config.get();
		config.limitGenerations = false;
		helper.assertTrue(check(helper, player, level, "Generations off").share(2, 4) > 0, "regions must be open when switched off");
		config.limitGenerations = true;
		config.limitLevels = false;
		helper.assertTrue(check(helper, player, level, "Levels off").highest > Progress.of(player).gymCap(), "levels must be open when switched off");
		config.limitLevels = true;
	}

	private static void fishing(GameTestHelper helper, ServerPlayer player, ServerLevel level) {
		var context = new FishingSpawnerFactory.Context(player, new ItemStack(CobblemonItems.POKE_ROD), 0, 0, level, player.blockPosition(),
				Cobblemon.INSTANCE.getBestSpawner().getFishingSpawner());
		helper.assertTrue(FishingSpawnerFactory.INSTANCE.buildPositionInfluences(context).stream().anyMatch(ProgressInfluence.class::isInstance),
				"fishing must follow progress");
		log("fishing follows progress");
	}

	private static Sample check(GameTestHelper helper, ServerPlayer player, ServerLevel level, String name) {
		Progress progress = Progress.of(player);
		Sample sample = sample(player, level);
		log(String.format(java.util.Locale.ROOT, "%s: limit %d, gym cap %d, wanted 5-9 %.1f%% | %d spawned, highest %d, measured 5-9 %.1f%%, ahead %.1f%%, by generation %s",
				name, progress.levelLimit(), progress.gymCap(), progress.laterShare() * 100, sample.total, sample.highest, sample.share(5, 9) * 100, sample.share(progress.region() + 1, 4) * 100, sample.generations));
		helper.assertTrue(sample.total > 200, name + ": too few spawns to judge, " + sample.total);
		helper.assertTrue(sample.highest <= progress.levelLimit(), name + ": level " + sample.highest + " over the limit " + progress.levelLimit());
		return sample;
	}

	private static Sample sample(ServerPlayer player, ServerLevel level) {
		PlayerSpawner spawner = PlayerSpawnerFactory.INSTANCE.create(player);
		// The test world is kept between runs, and Cobblemon stops spawning where it is already full.
		level.getEntitiesOfClass(PokemonEntity.class, player.getBoundingBox().inflate(300), e -> !e.getTags().contains("keep")).forEach(Entity::discard);
		if (spawner.getInfluences().stream().noneMatch(ProgressInfluence.class::isInstance)) throw new IllegalStateException("influence missing");
		ServerLevelData time = (ServerLevelData) level.getLevelData();
		TreeMap<Integer, Integer> generations = new TreeMap<>();
		Map<String, Integer> over = new TreeMap<>();
		int total = 0, highest = 0, herds = 0;
		for (int i = 0; i < PASSES; i++) {
			time.setGameTime(time.getGameTime() + 1);
			List<Object> results = spawner.runForArea(spawner.getZoneInput(new SpawnCause(spawner, player)), 6);
			for (Object result : results) {
				if (!(result instanceof EntitySpawnResult spawned)) continue;
				for (Entity entity : spawned.getEntities()) {
					if (entity instanceof PokemonEntity pokemon) {
						int generation = Generations.of(pokemon.getPokemon());
						generations.merge(generation, 1, Integer::sum);
						highest = Math.max(highest, pokemon.getPokemon().getLevel());
						if (pokemon.getPokemon().getLevel() > Progress.of(player).levelLimit()) {
							over.merge(pokemon.getPokemon().getSpecies().getName() + " " + pokemon.getPokemon().getLevel(), 1, Integer::sum);
						}
						total++;
					}
					entity.discard();
				}
			}
			if (results.size() > 1) herds++;
		}
		if (!over.isEmpty()) log("OVER THE LIMIT: " + over);
		return new Sample(total, highest, generations, herds);
	}

	private static void party(ServerPlayer player, int level) {
		PlayerPartyStore party = Cobblemon.INSTANCE.getStorage().getParty(player);
		Pokemon pokemon = PokemonProperties.Companion.parse("charmander level=" + level).create(player);
		party.add(pokemon);
	}

	private static void log(String text) {
		System.out.println("[WP-TEST] " + text);
	}
}
