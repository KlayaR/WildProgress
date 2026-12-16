package com.klayar.wildprogress;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.gitlab.srcmc.rctmod.api.RCTMod;
import com.gitlab.srcmc.rctmod.api.data.save.TrainerPlayerData;
import com.gitlab.srcmc.rctmod.api.service.SeriesManager;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/**
 * Where a player stands in the regions of the pack.
 *
 * @param region     generation of the current region, 1 (Kanto) to 4 (Sinnoh)
 * @param fraction   share of all required trainers beaten, 0 to 1, over the four regions
 * @param finished   every region completed: generations are no longer restricted
 * @param gymCap     level cap set by the next trainers
 * @param levelLimit highest level a wild Pokémon may have
 */
public record Progress(int region, double fraction, boolean finished, int gymCap, int levelLimit) {
	/** Regions reached so far, regions still ahead, and generations 5 to 9, which have no region in the pack. */
	public enum Kind { REACHED, UPCOMING, LATER }

	/** Series ids of the pack's trainer data, in order; the index + 1 is the generation. */
	private static final List<String> REGIONS = List.of("kanto", "johto", "hoenn", "sinnoh");
	private static final List<String> NAMES = List.of("Kanto", "Johto", "Hoenn", "Sinnoh");
	public static final int LAST_REGION = REGIONS.size();

	public static Progress of(ServerPlayer player) {
		RCTMod rct = RCTMod.getInstance();
		TrainerPlayerData data = rct.getTrainerManager().getData(player);
		Set<String> completed = data.getCompletedSeries().keySet();
		String current = data.getCurrentSeries();

		int region = REGIONS.indexOf(current) + 1;
		int highestCompleted = 0;
		double done = 0;
		for (int i = 0; i < REGIONS.size(); i++) {
			String id = REGIONS.get(i);
			if (completed.contains(id)) {
				highestCompleted = i + 1;
				done++;
			} else if (id.equals(current)) {
				done += beaten(rct.getSeriesManager().getGraph(id), data.getDefeatedTrainerIds());
			}
		}
		// Free roam and the extra series (Radical Red, BDSP, Unbound) are not a region of their own.
		if (region == 0) region = Math.max(1, highestCompleted);

		int gymCap = data.getLevelCap();
		return new Progress(region, done / REGIONS.size(), completed.containsAll(REGIONS), gymCap, levelLimit(player, gymCap));
	}

	private static double beaten(SeriesManager.SeriesGraph graph, Set<String> defeated) {
		long total = graph.stream().filter(node -> !node.isOptional()).count();
		if (total == 0) return 0;
		return (double) graph.stream().filter(node -> !node.isOptional() && node.isDefeated(defeated)).count() / total;
	}

	private static int levelLimit(ServerPlayer player, int gymCap) {
		Config config = Config.get();
		if (!config.limitLevels) return Cobblemon.INSTANCE.getConfig().getMaxPokemonLevel();
		int strongest = 0;
		for (Pokemon pokemon : Cobblemon.INSTANCE.getStorage().getParty(player)) {
			strongest = Math.max(strongest, pokemon.getLevel());
		}
		int limit = Math.max(config.lowestLevelLimit, strongest + config.levelsAboveStrongest);
		if (config.respectGymLevelCap) limit = Math.min(limit, Math.max(gymCap, config.lowestLevelLimit));
		return limit;
	}

	public String regionName() {
		return NAMES.get(region - 1);
	}

	/** Chance, 0 to 1, that a spawn attempt is for generations 5 to 9. */
	public double laterShare() {
		Config config = Config.get();
		double percent = config.laterGenerationsStartPercent
				+ (config.laterGenerationsEndPercent - config.laterGenerationsStartPercent) * fraction;
		return Math.clamp(percent / 100, 0, 1);
	}

	/** True when no generation is held back. */
	public boolean allGenerations() {
		return finished || !Config.get().limitGenerations;
	}

	/** Which kind of spawn a generation is for this player. */
	public Kind kind(int generation) {
		if (generation > LAST_REGION) return Kind.LATER;
		return generation > region ? Kind.UPCOMING : Kind.REACHED;
	}

	/** Chance, 0 to 1, that a spawn attempt is for this kind. */
	public double share(Kind kind) {
		return switch (kind) {
			case LATER -> laterShare();
			case UPCOMING -> region == LAST_REGION ? 0 : Math.clamp(Config.get().upcomingRegionsPercent / 100, 0, 1 - laterShare());
			case REACHED -> 1 - share(Kind.LATER) - share(Kind.UPCOMING);
		};
	}

	/** How many Pokémon of a visiting kind may be around a player at once. */
	public int crowd(Kind kind) {
		double share = share(kind);
		return share == 0 ? 0 : Math.max(1, (int) Math.ceil(share * Config.get().visitorCrowd));
	}

	/** Spawn weight of a generation among its own kind: the current region counts most, then the one before. */
	public double weight(int generation) {
		if (generation >= region) return 1;
		return generation == region - 1 ? Config.get().previousGenerationWeight : Config.get().olderGenerationsWeight;
	}
}
