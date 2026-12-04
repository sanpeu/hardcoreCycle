package sanpeu.hardcorecycle;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;

import java.util.List;
import java.util.concurrent.Executor;

// 동적으로 지형 생성 시드를 섞어서 생성하게 해줌 > 바닐라에서는 이게 항상 시드 고정
public class DynamicHardcoreLevel extends ServerLevel {
    private final long customSeed;

    public DynamicHardcoreLevel(
            MinecraftServer server, Executor executor,
            LevelStorageSource.LevelStorageAccess storageSource,
            ServerLevelData levelData, ResourceKey<Level> dimension,
            LevelStem levelStem, long seed, List<CustomSpawner> spawners
    ) {
        this.customSeed = seed; // java 25부터 가능
        super(server, executor, storageSource, levelData, dimension, levelStem,
                false, BiomeManager.obfuscateSeed(seed), spawners, true);
    }

    @Override
    public long getSeed() {
        return this.customSeed;
    }
}