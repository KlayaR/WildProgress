package com.klayar.wildprogress;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.pokeball.ThrownPokeballHitEvent;
import com.cobblemon.mod.common.api.spawning.influence.SpawningInfluence;
import com.cobblemon.mod.common.api.spawning.spawner.FishingSpawnerFactory;
import com.cobblemon.mod.common.api.spawning.spawner.PlayerSpawnerFactory;
import com.cobblemon.mod.common.api.spawning.spawner.PokeSnackSpawnerFactory;
import com.cobblemon.mod.common.pokemon.Pokemon;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import kotlin.jvm.functions.Function1;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WildProgress implements ModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("Wild Progress");
	private static final int SNACK_PLAYER_RANGE = 128;
	private static final int CHECK_TICKS = 40;

	private final Map<UUID, Progress> lastSeen = new HashMap<>();

	@Override
	public void onInitialize() {
		Config.load();
		addInfluences();

		CobblemonEvents.POKEMON_ENTITY_SPAWN.subscribe(Priority.NORMAL, event -> {
			for (SpawningInfluence influence : event.getSpawnablePosition().getInfluences()) {
				if (influence instanceof ProgressInfluence progress && !progress.allows(event.getEntity().getPokemon())) {
					event.cancel();
					return;
				}
			}
		});
		CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(Priority.NORMAL, WildProgress::limitCatch);

		ServerTickEvents.END_SERVER_TICK.register(this::announceChanges);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> lastSeen.remove(handler.getPlayer().getUUID()));
		registerCommands();
	}

	private static void addInfluences() {
		List<Function1<ServerPlayer, SpawningInfluence>> walking = new ArrayList<>(PlayerSpawnerFactory.INSTANCE.getInfluenceBuilders());
		walking.add(player -> {
			// Respawning replaces the player object, so keep the id and not the player.
			MinecraftServer server = player.server;
			UUID id = player.getUUID();
			return new ProgressInfluence(() -> server.getPlayerList().getPlayer(id), true);
		});
		PlayerSpawnerFactory.INSTANCE.setInfluenceBuilders(walking);

		List<Function1<FishingSpawnerFactory.Context, List<SpawningInfluence>>> fishing =
				new ArrayList<>(FishingSpawnerFactory.INSTANCE.getPositionInfluenceBuilders());
		fishing.add(context -> List.of(new ProgressInfluence(context::getPlayer, false)));
		FishingSpawnerFactory.INSTANCE.setPositionInfluenceBuilders(fishing);

		List<Function1<PokeSnackSpawnerFactory.Context, SpawningInfluence>> snacks =
				new ArrayList<>(PokeSnackSpawnerFactory.INSTANCE.getInfluenceBuilders());
		snacks.add(context -> new ProgressInfluence(() -> (ServerPlayer) context.getWorld().getNearestPlayer(
				context.getPos().getX(), context.getPos().getY(), context.getPos().getZ(), SNACK_PLAYER_RANGE, false), false));
		PokeSnackSpawnerFactory.INSTANCE.setInfluenceBuilders(snacks);
	}

	/** Raid bosses follow their own rules, and beating one is already the hard part. */
	static boolean isRaid(Level level) {
		return level.dimension().location().getNamespace().equals("cobblemonraiddens");
	}

	private static void limitCatch(ThrownPokeballHitEvent event) {
		if (!Config.get().limitCatching || !(event.getPokeBall().getOwner() instanceof ServerPlayer player)) return;
		Pokemon pokemon = event.getPokemon().getPokemon();
		if (!pokemon.isWild() || isRaid(player.level()) || Generations.isSpecial(pokemon.getSpecies())) return;
		int cap = Progress.of(player).gymCap();
		if (pokemon.getLevel() <= cap) return;
		event.cancel();
		player.displayClientMessage(Component.literal("Too strong to catch: your level cap is " + cap + ". Beat the next gym to raise it.")
				.withStyle(ChatFormatting.RED), true);
	}

	private void announceChanges(MinecraftServer server) {
		if (server.getTickCount() % CHECK_TICKS != 0) return;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Progress now = Progress.of(player);
			Progress before = lastSeen.put(player.getUUID(), now);
			if (before == null || !Config.get().announceChanges) continue;
			String message = change(before, now);
			if (message != null) player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.GOLD));
		}
	}

	private static String change(Progress before, Progress now) {
		if (!Config.get().limitGenerations) return null;
		if (now.finished()) return before.finished() ? null : "All regions completed: every generation now spawns freely!";
		if (now.region() != before.region()) return now.regionName() + " Pokémon now live in the wild.";
		if (now.fraction() > before.fraction()) {
			return "Pokémon from generations 5 to 9 appear more often: " + percent(before) + " → " + percent(now) + " of wild spawns.";
		}
		return null;
	}

	private static String percent(Progress progress) {
		return String.format(Locale.ROOT, "%.1f%%", progress.laterShare() * 100);
	}

	/** Operators, and the owner of a singleplayer world even without cheats. */
	private static boolean mayManage(CommandSourceStack source) {
		return source.hasPermission(2) || source.getPlayer() != null && source.getServer().isSingleplayerOwner(source.getPlayer().getGameProfile());
	}

	private static void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(Commands.literal("wildprogress")
				.executes(context -> {
					Progress now = Progress.of(context.getSource().getPlayerOrException());
					String generations = now.allGenerations() ? "every generation" : now.regionName() + " region"
							+ (now.region() == Progress.LAST_REGION ? "" : String.format(Locale.ROOT, ", regions ahead at %.1f%%", now.share(Progress.Kind.UPCOMING) * 100))
							+ ", generations 5 to 9 at " + percent(now);
					context.getSource().sendSuccess(() -> Component.literal("Wild Pokémon: up to level " + now.levelLimit()
							+ ", " + generations + ". Catching: up to level " + now.gymCap() + "."), false);
					return 1;
				})
				.then(Commands.literal("cleanup").requires(WildProgress::mayManage).executes(context -> {
					int removed = Cleanup.run(context.getSource().getPlayerOrException());
					context.getSource().sendSuccess(() -> Component.literal(removed == 0
							? "Nothing to clean up: every wild Pokémon around you fits your limits."
							: "Removed " + removed + " wild Pokémon that did not fit your limits."), true);
					return removed;
				}))
				.then(Commands.literal("reload").requires(WildProgress::mayManage).executes(context -> {
					if (!Config.load()) {
						context.getSource().sendFailure(Component.literal("wildprogress.json could not be read, see the log."));
						return 0;
					}
					context.getSource().sendSuccess(() -> Component.literal("Wild Progress settings reloaded."), true);
					return 1;
				}))));
	}
}
