package com.supermartijn642.papyrus.neoforge.mixin;

import com.supermartijn642.papyrus.core.PapyrusCore;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reads the world's config files when its datapacks are about to load: opening a world on the client, the dedicated
 * server's world, and game tests. Data conditions in worldgen then see the world's values.
 */
@Mixin(ServerPacksSource.class)
public class ServerPacksSourceMixin {

    @Inject(
        method = "createPackRepository(Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;)Lnet/minecraft/server/packs/repository/PackRepository;",
        at = @At("HEAD")
    )
    private static void createPackRepository(LevelStorageSource.LevelStorageAccess access, CallbackInfoReturnable<PackRepository> ci){
        PapyrusCore.onWorldOpening(access.getLevelPath(LevelResource.ROOT));
    }
}
