package com.klayar.wildprogress;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Read from config/wildprogress.json; written with the defaults on the first start. */
public final class Config {
	/** Off: wild levels are left to the pack. */
	public boolean limitLevels = true;
	/** Wild Pokémon may be this many levels above the strongest Pokémon in the party. */
	public int levelsAboveStrongest = 5;
	/** The level limit never goes below this, so a level 5 starter still meets something. */
	public int lowestLevelLimit = 10;
	/** Also keep wild levels at or under the trainer level cap (25 before Brock). */
	public boolean respectGymLevelCap = true;

	/** Off: every generation spawns freely. */
	public boolean limitGenerations = true;
	/** How often generations 5 to 9 are picked, in percent, at the first gym and just before the last champion falls. */
	public double laterGenerationsStartPercent = 3;
	public double laterGenerationsEndPercent = 45;
	/** How often regions not reached yet are picked, in percent: generations 2 to 4 in Kanto, 3 and 4 in Johto, 4 in Hoenn. */
	public double upcomingRegionsPercent = 3;
	/** Both kinds of visitors stop spawning near a player above this many times their percentage. Keeps them rare where nothing else lives. */
	public int visitorCrowd = 40;

	/** Spawn weight of the region before the current one, and of the regions before that (current region: 1). */
	public double previousGenerationWeight = 0.25;
	public double olderGenerationsWeight = 0.05;

	/** Balls bounce off wild Pokémon above the trainer level cap. Legendaries, mythicals, ultra beasts and raids are left alone. */
	public boolean limitCatching = true;
	/** Chat message when a win changes what spawns. */
	public boolean announceChanges = true;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config current = new Config();

	public static Config get() {
		return current;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("wildprogress.json");
	}

	public static boolean save() {
		try {
			Files.writeString(path(), GSON.toJson(current));
			return true;
		} catch (IOException e) {
			WildProgress.LOGGER.error("Could not write {}", path(), e);
			return false;
		}
	}

	/** @return false when the file exists but cannot be read; the settings in use are then kept and the file is left as it is. */
	public static boolean load() {
		Path path = path();
		try {
			if (Files.exists(path)) {
				Config read = GSON.fromJson(Files.readString(path), Config.class);
				if (read == null) throw new JsonParseException("empty file");
				current = read;
			}
			return save();
		} catch (IOException | JsonParseException e) {
			WildProgress.LOGGER.error("Could not read {}, keeping the settings in use", path, e);
			return false;
		}
	}
}
