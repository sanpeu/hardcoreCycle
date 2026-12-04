package sanpeu.hardcorecycle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.DerivedLevelData;
import sanpeu.hardcorecycle.mixin.MinecraftServerAccessor;

import javax.imageio.IIOException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

public class DynamicWorldManager {
    public static ServerLevel createNewOverworld(MinecraftServer server, int attempt) {
        MinecraftServerAccessor accessor = (MinecraftServerAccessor) server; // server를 Mixing된걸로 변경
        long seed = ThreadLocalRandom.current().nextLong();

        ResourceKey<Level> dimKey = ResourceKey.create(
                Registries.DIMENSION,
                Hardcorecycle.id("run_" + attempt)
        );

        // 바닐라에 있던 오버월드 생성방식 코드 복붙
        Registry<LevelStem> stems = server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM);
        LevelStem overworldStem = stems.getValueOrThrow(LevelStem.OVERWORLD);
        DerivedLevelData data = new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData());

        DynamicHardcoreLevel newLevel = new DynamicHardcoreLevel(
                server, accessor.hc$getExecutor(), accessor.hc$getStorageSource(),
                data, dimKey, overworldStem, seed, Collections.emptyList()
        );

        // ---

        accessor.hc$getLevels().put(dimKey, newLevel); // 새로 level(월드)에 추가

        return newLevel;
    }

    public static BlockPos findSafeSpawn(ServerLevel level) {
        level.getChunk(0, 0);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        return new BlockPos(0, Math.max(y, 64), 0);
    }

    public static void unloadAndDeleteWorld(MinecraftServer server, ServerLevel oldLevel) {
        if (oldLevel == null || oldLevel == server.overworld() ||
        oldLevel.dimension().equals(LobbyManager.LOBBY_KEY)) {
            return;
        }

        MinecraftServerAccessor accessor = (MinecraftServerAccessor) server;
        ResourceKey<Level> key = oldLevel.dimension();

        try { oldLevel.close(); }
        catch (IOException ignored) {}

        accessor.hc$getLevels().remove(key); // 기존 월드 목록에서 제거

        Path dimPath = accessor.hc$getStorageSource().getDimensionPath(key);
        if (Files.exists(dimPath)) {
            try (Stream<Path> walk = Files.walk(dimPath)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                    try {Files.deleteIfExists(p); } catch (IOException ignored) {}
                }); // 뒤집어서 제거해야 안쪽 파일부터 제거 가능
            } catch (IOException ignored) {}
        }
    }
}
