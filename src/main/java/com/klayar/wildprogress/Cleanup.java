package com.klayar.wildprogress;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;

/** Removes wild Pokémon that would not spawn under the player's current limits, such as those from before the mod. */
public final class Cleanup {
	private static final int RANGE = 256;

	private Cleanup() {
	}

	/** @return how many were removed around the player, in loaded chunks */
	public static int run(ServerPlayer player) {
		if (WildProgress.isRaid(player.level())) return 0;
		Progress progress = Progress.of(player);
		List<PokemonEntity> candidates = player.serverLevel().getEntitiesOfClass(
				PokemonEntity.class, player.getBoundingBox().inflate(RANGE), Cleanup::isPlainWild);

		// Visitors are allowed in small numbers: keep the closest ones.
		List<PokemonEntity> removed = new ArrayList<>();
		Map<Progress.Kind, Integer> visitors = new EnumMap<>(Progress.Kind.class);
		candidates.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(player)));
		for (PokemonEntity entity : candidates) {
			Pokemon pokemon = entity.getPokemon();
			Progress.Kind kind = progress.kind(Generations.of(pokemon));
			boolean keep = pokemon.getLevel() <= progress.levelLimit();
			if (keep && !progress.allGenerations() && kind != Progress.Kind.REACHED) {
				keep = visitors.merge(kind, 1, Integer::sum) <= progress.crowd(kind);
			}
			if (!keep) removed.add(entity);
		}
		removed.forEach(PokemonEntity::discard);
		return removed.size();
	}

	/** Leaves alone everything owned, special, shiny, named, leashed, ridden or in a battle. */
	private static boolean isPlainWild(PokemonEntity entity) {
		Pokemon pokemon = entity.getPokemon();
		return pokemon.isWild() && !pokemon.isNPCOwned() && entity.getOwnerUUID() == null && entity.getTethering() == null
				&& Generations.of(pokemon) != Generations.FREE && !pokemon.getShiny() && !pokemon.isUncatchable()
				&& !entity.isBattling() && !entity.isBusy() && !entity.hasCustomName() && !entity.isLeashed()
				&& !entity.isVehicle() && !entity.isPassenger();
	}
}
