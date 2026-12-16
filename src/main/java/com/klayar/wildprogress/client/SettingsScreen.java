package com.klayar.wildprogress.client;

import com.klayar.wildprogress.Config;
import java.util.function.Consumer;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Edits the settings in use. In singleplayer they apply at once; on a server, the server's own file counts. */
final class SettingsScreen {
	private SettingsScreen() {
	}

	static Screen create(Screen parent) {
		Config config = Config.get();
		Config defaults = new Config();
		ConfigBuilder builder = ConfigBuilder.create().setParentScreen(parent).setTitle(text("title")).setSavingRunnable(Config::save);
		ConfigEntryBuilder entries = builder.entryBuilder();

		ConfigCategory levels = builder.getOrCreateCategory(text("levels"));
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null && !minecraft.hasSingleplayerServer()) {
			levels.addEntry(entries.startTextDescription(text("remote")).build());
		}
		toggle(levels, entries, "limitLevels", config.limitLevels, defaults.limitLevels, v -> config.limitLevels = v);
		slider(levels, entries, "levelsAboveStrongest", config.levelsAboveStrongest, defaults.levelsAboveStrongest, 0, 50, "levelsValue", v -> config.levelsAboveStrongest = v);
		slider(levels, entries, "lowestLevelLimit", config.lowestLevelLimit, defaults.lowestLevelLimit, 1, 50, "levelValue", v -> config.lowestLevelLimit = v);
		toggle(levels, entries, "respectGymLevelCap", config.respectGymLevelCap, defaults.respectGymLevelCap, v -> config.respectGymLevelCap = v);
		toggle(levels, entries, "limitCatching", config.limitCatching, defaults.limitCatching, v -> config.limitCatching = v);

		ConfigCategory generations = builder.getOrCreateCategory(text("generations"));
		toggle(generations, entries, "limitGenerations", config.limitGenerations, defaults.limitGenerations, v -> config.limitGenerations = v);
		percent(generations, entries, "previousGenerationWeight", config.previousGenerationWeight * 100, defaults.previousGenerationWeight * 100, v -> config.previousGenerationWeight = v / 100.0);
		percent(generations, entries, "olderGenerationsWeight", config.olderGenerationsWeight * 100, defaults.olderGenerationsWeight * 100, v -> config.olderGenerationsWeight = v / 100.0);
		percent(generations, entries, "upcomingRegionsPercent", config.upcomingRegionsPercent, defaults.upcomingRegionsPercent, v -> config.upcomingRegionsPercent = v);
		percent(generations, entries, "laterGenerationsStartPercent", config.laterGenerationsStartPercent, defaults.laterGenerationsStartPercent, v -> config.laterGenerationsStartPercent = v);
		percent(generations, entries, "laterGenerationsEndPercent", config.laterGenerationsEndPercent, defaults.laterGenerationsEndPercent, v -> config.laterGenerationsEndPercent = v);
		slider(generations, entries, "visitorCrowd", config.visitorCrowd, defaults.visitorCrowd, 10, 200, "plainValue", v -> config.visitorCrowd = v);

		ConfigCategory messages = builder.getOrCreateCategory(text("messages"));
		toggle(messages, entries, "announceChanges", config.announceChanges, defaults.announceChanges, v -> config.announceChanges = v);
		return builder.build();
	}

	private static void toggle(ConfigCategory category, ConfigEntryBuilder entries, String key, boolean value, boolean normal, Consumer<Boolean> save) {
		category.addEntry(entries.startBooleanToggle(text(key), value).setDefaultValue(normal)
				.setTooltip(text(key + ".tooltip")).setSaveConsumer(save).build());
	}

	private static void percent(ConfigCategory category, ConfigEntryBuilder entries, String key, double value, double normal, Consumer<Integer> save) {
		slider(category, entries, key, (int) Math.round(value), (int) Math.round(normal), 0, 100, "percentValue", save);
	}

	private static void slider(ConfigCategory category, ConfigEntryBuilder entries, String key, int value, int normal, int min, int max,
			String label, Consumer<Integer> save) {
		// Cloth saves every entry, so an untouched one must not round or clamp what was typed in the file.
		int shown = Math.clamp(value, min, max);
		category.addEntry(entries.startIntSlider(text(key), shown, min, max).setDefaultValue(normal)
				.setTextGetter(v -> Component.translatable("wildprogress.settings." + label, v))
				.setTooltip(text(key + ".tooltip"))
				.setSaveConsumer(v -> {
					if (v != shown) save.accept(v);
				}).build());
	}

	private static Component text(String key) {
		return Component.translatable("wildprogress.settings." + key);
	}
}
