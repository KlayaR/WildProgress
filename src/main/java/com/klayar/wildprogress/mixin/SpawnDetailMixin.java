package com.klayar.wildprogress.mixin;

import com.cobblemon.mod.common.api.spawning.detail.SpawnAction;
import com.cobblemon.mod.common.api.spawning.detail.SpawnDetail;
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition;
import com.cobblemon.mod.common.api.spawning.selection.SpawnSelectionData;
import com.klayar.wildprogress.HerdLevelLimit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Remembers whose level limit applies while one spawn is being picked, for {@link PokemonHerdSpawnDetailMixin}. */
@Mixin(value = SpawnDetail.class, remap = false)
abstract class SpawnDetailMixin {
	@Inject(method = "choose", at = @At("HEAD"))
	private void wildprogress$begin(SpawnablePosition position, String bucket, SpawnSelectionData data, CallbackInfoReturnable<SpawnAction<?>> cir) {
		HerdLevelLimit.begin(position);
	}

	@Inject(method = "choose", at = @At("RETURN"))
	private void wildprogress$end(SpawnablePosition position, String bucket, SpawnSelectionData data, CallbackInfoReturnable<SpawnAction<?>> cir) {
		HerdLevelLimit.end();
	}
}
