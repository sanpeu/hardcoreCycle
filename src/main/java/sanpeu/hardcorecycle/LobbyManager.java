package sanpeu.hardcorecycle;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

import java.util.Collections;

public class LobbyManager {
    public static final ResourceKey<Level> LOBBY_KEY =
            ResourceKey.create(Registries.DIMENSION, Hardcorecycle.id("lobby"));

    public static void sendToLobby(MinecraftServer server, ServerPlayer player) {
        ServerLevel lobby = server.getLevel(LOBBY_KEY);
        if (lobby == null) lobby = server.overworld();

        player.setGameMode(GameType.ADVENTURE); // 블록 못 부수는 모험 모드
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.clearFire();
        player.fallDistance = 0;

        player.teleportTo(lobby, 0.5, -59.0, 0.5, Collections.emptySet(), 0.0f, 0.0f, true);

        player.getInventory().add(new ItemStack(Items.WOODEN_SWORD));
    }
}
