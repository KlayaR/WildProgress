package com.klayar.wildprogress.mixin;

import com.cobblemon.mod.common.api.spawning.detail.PokemonHerdSpawnDetail;
import com.klayar.wildprogress.HerdLevelLimit;
import kotlin.ranges.IntRange;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A herd rolls one shared level before its members are chosen, so the limit has to apply to that roll. */
@Mixin(value = PokemonHerdSpawnDetail.class, remap = false)
abstract class PokemonHerdSpawnDetailMixin {
	@ModifyArg(
			method = "getOrSetHerdLevel",
			at = @At(value = "INVOKE", target = "Lkotlin/ranges/RangesKt;random(Lkotlin/ranges/IntRange;Lkotlin/random/Random;)I"),
			index = 0
	)
	private IntRange wildprogress$limitHerdLevel(IntRange range) {
		return HerdLevelLimit.apply(range);
	}
}
