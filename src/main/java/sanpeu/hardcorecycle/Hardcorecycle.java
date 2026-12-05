package sanpeu.hardcorecycle;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Queue;

public class Hardcorecycle implements ModInitializer {
	public static final String MOD_ID = "hardcorecycle";

	// 현단계로 Count다운할 때 사용할 정의?
	public enum Phase { INITIALIZING, LOBBY, ACTIVE, DEATH_COUNTDOWN }
	private static final int DEATH_COUNTDOWN_TICKS = 80;
	private Phase phase = Phase.INITIALIZING;
	private int countdownTicks = 0;

	// 현재 level(월드), 시도 횟수, 청크
	private int attemptNumber = 0;
	private ServerLevel activeWorld = null;
	private ServerLevel pendingWorld = null;
	private final Queue<ChunkPos> chuckToPreload = new ArrayDeque<>();

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			// -> 서버/월드가 켜진 직후에 Fabric이 server 객체를 넘겨줌
			phase = Phase.ACTIVE;
			server.setDifficulty(Difficulty.HARD, true);
			server.setDifficultyLocked(true);
			startNextWorldGeneration(server);
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			// 새로 입장하면 이동
			ServerPlayer player = handler.getPlayer();

			server.schedule(new TickTask(server.getTickCount(), () -> {
				// 예약 해놓고 player 이동 시켜야, placeNewPlayer()에서 제대로 등록하고 이동함
				if (player.isRemoved()) return;

				if (phase == Phase.ACTIVE && activeWorld != null) {
					if (player.level() != activeWorld) {
						teleportToRunWorld(player, activeWorld);
					}
				} else {
					LobbyManager.sendToLobby(server, player);
				}
			}));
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
				--countdownTicks;

				if (countdownTicks <= 0) {
					server.getPlayerList().broadcastSystemMessage(
							Component.literal("[HARDCORE] 4초 경과! 로비로 이동합니다!"),
							false
					);

					for (ServerPlayer p : server.getPlayerList().getPlayers())
						LobbyManager.sendToLobby(server, p);

					deleteOldLevelAndStartNext(server);
				}
			} else if (phase == Phase.LOBBY) {
				for (int i = 0; i < 2 && !chuckToPreload.isEmpty(); ++i) {
					// 1틱에 2청크씩 로딩
					ChunkPos pos = chuckToPreload.poll();
					pendingWorld.getChunk(pos.x(), pos.z());
				}

				if (chuckToPreload.isEmpty()) {
					activeWorld = pendingWorld;
					pendingWorld = null;
					phase = Phase.ACTIVE;

					for (ServerPlayer p : server.getPlayerList().getPlayers())
						teleportToRunWorld(p, activeWorld);

					server.getPlayerList().broadcastSystemMessage(
							Component.literal("[HARDCORE] Attempt #" + attemptNumber + " 시작! (시드: " + activeWorld.getSeed() + ")"),
							false
					);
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

	// 기존 월드 삭제 후 새로운 시작
	private void deleteOldLevelAndStartNext(MinecraftServer server) {
		if (activeWorld != null) {
			DynamicWorldManager.unloadAndDeleteWorld(server, activeWorld);
			activeWorld = null;
		}

		startNextWorldGeneration(server);
	}

	private void startNextWorldGeneration(MinecraftServer server) {
		phase = Phase.LOBBY;
		pendingWorld = DynamicWorldManager.createNewOverworld(server, attemptNumber++);

		chuckToPreload.clear(); // 미리 로딩할 청크 추가
		for (int cx = -2; cx <= 2; ++cx) {
			for (int cz = -2; cz <= 2; ++cz) {
				chuckToPreload.add(new ChunkPos(cx, cz));
			}
		}
	}

	private void teleportToRunWorld(ServerPlayer player, ServerLevel world) {
		BlockPos spawn = DynamicWorldManager.findSafeSpawn(world);

		player.getInventory().clearContent(); // 인벤토리 비우기
		player.removeAllEffects();            // 포션 효과 제거
		player.setExperienceLevels(0);        // 경험치 초기화
		player.setExperiencePoints(0);
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0f);
		player.clearFire();
		player.fallDistance = 0;
		player.setGameMode(GameType.SURVIVAL);

		player.teleportTo(world, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5,
				Collections.emptySet(), 0.0f, 0.0f, true);
	}
}
