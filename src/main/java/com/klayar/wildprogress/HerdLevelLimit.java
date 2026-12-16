package com.klayar.wildprogress;

import com.cobblemon.mod.common.api.spawning.influence.SpawningInfluence;
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;
import kotlin.ranges.IntRange;

/** Carries the level limit of the spawn being picked into the herd level roll. Server thread only. */
public final class HerdLevelLimit {
	private static int limit = Integer.MAX_VALUE;

	private HerdLevelLimit() {
	}

	public static void begin(SpawnablePosition position) {
		limit = Integer.MAX_VALUE;
		for (SpawningInfluence influence : position.getInfluences()) {
			if (influence instanceof ProgressInfluence progress) {
				limit = Math.min(limit, progress.levelLimit());
			}
		}
	}

	public static void end() {
		limit = Integer.MAX_VALUE;
	}

	public static IntRange apply(IntRange range) {
		return range.getLast() <= limit ? range : new IntRange(range.getFirst(), Math.max(range.getFirst(), limit));
	}
}
