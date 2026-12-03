package sanpeu.hardcorecycle;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Hardcorecycle implements ModInitializer {
	public static final String MOD_ID = "hardcorecycle";

	// 현단계로 Count다운할 때 사용할 정의?
	public enum Phase { INITIALIZING, LOBBY, ACTIVE, DEATH_COUNTDOWN }
	private static final int DEATH_COUNTDOWN_TICKS = 80;
	private Phase phase = Phase.INITIALIZING;
	private int countdownTicks = 0;

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.
		// onInitialize() 안에 추가하세요!

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			// -> 서버/월드가 켜진 직후에 Fabric이 server 객체를 넘겨줌!
			phase = Phase.ACTIVE;
			server.setDifficulty(Difficulty.HARD, true);
			server.setDifficultyLocked(true);
		});

		// 사망 이벤트
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
			if (entity instanceof ServerPlayer player) {
				// 게임중 아닐 때는 안죽게, 로비 등등..
				if (phase != Phase.ACTIVE) {
					player.setHealth(player.getMaxHealth());
					return false;
				}

				phase = Phase.DEATH_COUNTDOWN;
				countdownTicks = DEATH_COUNTDOWN_TICKS;

				player.level().getServer().getPlayerList().broadcastSystemMessage(
						Component.literal("[HARDCORE] " + player.getName().getString() + " 님이 사망했습니다!"),
						false
				);

				for (ServerPlayer p: player.level().getServer().getPlayerList().getPlayers()) {
					p.setHealth(player.getMaxHealth());
					p.setGameMode(GameType.SPECTATOR);
				}

				return false;
			}

			return true;
		});

		// 서버틱 이벤트
		ServerTickEvents.END_SERVER_TICK.register((server) -> {
			if (phase == Phase.DEATH_COUNTDOWN) {
				countdownTicks--;

				if (countdownTicks <= 0) {
					phase = Phase.LOBBY;
					server.getPlayerList().broadcastSystemMessage(
							Component.literal("§b[HARDCORE] 4초 경과! 로비로 이동합니다!"),
							false
					);

					for (ServerPlayer p : server.getPlayerList().getPlayers())
						LobbyManager.sendToLobby(server, p);
				}
			}

			// 로비에서는 음식 무한
			if (phase == Phase.LOBBY) {
				for (ServerPlayer player: server.getPlayerList().getPlayers()) {
					player.getFoodData().setFoodLevel(20);
					player.getFoodData().setSaturation(20.0f);
				}
			}
		});

		LOGGER.info("Hello Fabric world!");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
