package com.klayar.wildprogress;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.api.spawning.detail.PokemonHerdSpawnDetail;
import com.cobblemon.mod.common.api.spawning.detail.PokemonSpawnDetail;
import com.cobblemon.mod.common.api.spawning.detail.SpawnDetail;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.cobblemon.mod.common.util.ResourceLocationExtensionsKt;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Which generation a Pokémon belongs to. Regional forms count for the region that introduced them. */
public final class Generations {
	/** Not a Pokémon we can place (NPCs, empty spawns, unknown species) or a legendary: never restricted. */
	public static final int FREE = 0;

	private static final int[] LAST_DEX_NUMBER = {151, 251, 386, 493, 649, 721, 809, 905};
	private static final Set<String> SPECIAL = Set.of("legendary", "mythical", "ultra_beast");
	private static final Map<SpawnDetail, Integer> CACHE = new WeakHashMap<>();

	private Generations() {
	}

	public static int of(SpawnDetail detail) {
		return CACHE.computeIfAbsent(detail, Generations::compute);
	}

	/** A herd counts as its oldest member, so a Pikachu herd with Pichu in it is still a Kanto herd. */
	private static int compute(SpawnDetail detail) {
		if (detail instanceof PokemonSpawnDetail single) return of(single.getPokemon());
		if (detail instanceof PokemonHerdSpawnDetail herd) {
			return herd.getHerdablePokemon().stream().mapToInt(member -> of(member.getPokemon())).min().orElse(FREE);
		}
		return FREE;
	}

	private static int of(PokemonProperties properties) {
		if (properties.getSpecies() == null) return FREE;
		Species species = PokemonSpecies.getByIdentifier(
				ResourceLocationExtensionsKt.asIdentifierDefaultingNamespace(properties.getSpecies(), "cobblemon"));
		return species == null ? FREE : of(species, properties.getOriginalString() + " " + properties.getForm());
	}

	public static int of(Pokemon pokemon) {
		return of(pokemon.getSpecies(), String.join(" ", pokemon.getAspects()));
	}

	private static int of(Species species, String form) {
		if (isSpecial(species)) return FREE;
		String text = form.toLowerCase(Locale.ROOT);
		if (text.contains("alola")) return 7;
		if (text.contains("galar") || text.contains("hisui")) return 8;
		if (text.contains("paldea")) return 9;
		int dex = species.getNationalPokedexNumber();
		int generation = 1;
		while (generation <= LAST_DEX_NUMBER.length && dex > LAST_DEX_NUMBER[generation - 1]) generation++;
		return generation;
	}

	public static boolean isSpecial(Species species) {
		return species.getLabels().stream().anyMatch(SPECIAL::contains);
	}
}
