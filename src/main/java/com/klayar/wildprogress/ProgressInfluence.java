package com.klayar.wildprogress;

import com.cobblemon.mod.common.api.spawning.detail.PokemonHerdSpawnDetail;
import com.cobblemon.mod.common.api.spawning.detail.PokemonSpawnAction;
import com.cobblemon.mod.common.api.spawning.detail.PokemonSpawnDetail;
import com.cobblemon.mod.common.api.spawning.detail.SpawnAction;
import com.cobblemon.mod.common.api.spawning.detail.SpawnDetail;
import com.cobblemon.mod.common.api.spawning.influence.SpawningInfluence;
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import java.util.function.Supplier;
import kotlin.ranges.IntRange;
import net.minecraft.server.level.ServerPlayer;

/**
 * Filters what Cobblemon may spawn around one player.
 *
 * <p>Cobblemon tries to spawn in passes, one tick each. Every pass first rolls which
 * {@link Progress.Kind} it is for, and only those are then allowed. That holds
 * the share steady however many visiting species a biome has: changing weights alone would not.
 */
public final class ProgressInfluence implements SpawningInfluence {
	private static final int CROWD_RADIUS = 80;

	private final Supplier<ServerPlayer> playerSource;
	private final boolean limitCrowd;

	private long passTime = Long.MIN_VALUE;
	private Progress progress;
	private Progress.Kind pass = Progress.Kind.REACHED;
	private boolean crowded;

	/**
	 * @param playerSource the player to follow, looked up at every pass; null when there is none, which lifts all limits
	 * @param limitCrowd   whether visitors stop at {@link Config#visitorCrowd}
	 */
	public ProgressInfluence(Supplier<ServerPlayer> playerSource, boolean limitCrowd) {
		this.playerSource = playerSource;
		this.limitCrowd = limitCrowd;
	}

	private void startPass(long time) {
		if (time == passTime) return;
		passTime = time;
		ServerPlayer player = playerSource.get();
		progress = player == null ? null : Progress.of(player);
		if (progress == null) return;
		double roll = player.getRandom().nextDouble();
		double later = progress.share(Progress.Kind.LATER);
		pass = roll < later ? Progress.Kind.LATER
				: roll < later + progress.share(Progress.Kind.UPCOMING) ? Progress.Kind.UPCOMING : Progress.Kind.REACHED;
		crowded = pass != Progress.Kind.REACHED && limitCrowd && !progress.allGenerations() && isCrowded(player, progress, pass);
	}

	private static boolean isCrowded(ServerPlayer player, Progress progress, Progress.Kind kind) {
		int found = player.serverLevel().getEntitiesOfClass(PokemonEntity.class, player.getBoundingBox().inflate(CROWD_RADIUS),
				entity -> entity.getPokemon().isWild() && isKind(progress, entity.getPokemon(), kind)).size();
		return found >= progress.crowd(kind);
	}

	private static boolean isKind(Progress progress, Pokemon pokemon, Progress.Kind kind) {
		int generation = Generations.of(pokemon);
		return generation != Generations.FREE && progress.kind(generation) == kind;
	}

	public int levelLimit() {
		return progress == null ? Integer.MAX_VALUE : progress.levelLimit();
	}

	@Override
	public boolean affectSpawnable(SpawnDetail detail, SpawnablePosition position) {
		startPass(position.getWorld().getGameTime());
		if (progress == null) return true;
		int generation = Generations.of(detail);
		return generation == Generations.FREE || allowsGeneration(generation) && lowestLevel(detail) <= progress.levelLimit();
	}

	private boolean allowsGeneration(int generation) {
		return progress.allGenerations() || progress.kind(generation) == pass && !crowded;
	}

	private static int lowestLevel(SpawnDetail detail) {
		if (detail instanceof PokemonHerdSpawnDetail herd) return herd.getLevelRange().getFirst();
		PokemonSpawnDetail single = (PokemonSpawnDetail) detail;
		Integer fixed = single.getPokemon().getLevel();
		if (fixed != null) return fixed;
		return single.getLevelRange() == null ? 1 : single.getLevelRange().getFirst();
	}

	@Override
	public float affectWeight(SpawnDetail detail, SpawnablePosition position, float weight) {
		if (progress == null || progress.allGenerations()) return weight;
		int generation = Generations.of(detail);
		if (generation == Generations.FREE) return weight;
		return (float) (weight * progress.weight(generation));
	}

	/**
	 * Cobblemon rolls the final level from this range. (It also writes a level based on the party into the
	 * properties, but 1.8.4 overwrites that one, which is why level 50s appear next to a level 5 starter.)
	 */
	@Override
	public void affectAction(SpawnAction<?> action) {
		if (progress == null || !(action instanceof PokemonSpawnAction spawn)) return;
		if (Generations.of(spawn.getDetail()) == Generations.FREE) return;
		int limit = progress.levelLimit();
		IntRange range = spawn.getLevelRange();
		// A herd member that starts above the limit keeps its level here and is refused in allows().
		if (range.getLast() > limit && range.getFirst() <= limit) {
			spawn.setLevelRange(new IntRange(range.getFirst(), limit));
		}
	}

	/** Last check on the Pokémon itself: herds can bring members that are too strong or of another generation. */
	public boolean allows(Pokemon pokemon) {
		if (progress == null) return true;
		int generation = Generations.of(pokemon);
		if (generation == Generations.FREE) return true;
		if (pokemon.getLevel() > progress.levelLimit()) return false;
		return progress.allGenerations() || progress.kind(generation) == pass;
	}
}
