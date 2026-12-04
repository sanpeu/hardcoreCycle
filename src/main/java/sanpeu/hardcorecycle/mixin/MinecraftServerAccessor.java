package sanpeu.hardcorecycle.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.concurrent.Executor;

// 가로채서 중간에 변수 얻기
@Mixin(MinecraftServer.class)
public interface MinecraftServerAccessor {
    @Accessor("levels") // 월드 목록
    Map<ResourceKey<Level>, ServerLevel> hc$getLevels(); // hc$ >> hardcore$(모드)라는 뜻

    @Accessor("executor") // 청크생성 thread
    Executor hc$getExecutor();

    @Accessor("storageSource") // 세이브 폴더 경로
    LevelStorageSource.LevelStorageAccess hc$getStorageSource();
}