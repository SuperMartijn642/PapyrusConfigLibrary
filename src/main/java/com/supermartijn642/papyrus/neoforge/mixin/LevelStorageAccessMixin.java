package com.supermartijn642.papyrus.neoforge.mixin;

import com.supermartijn642.papyrus.core.PapyrusCore;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drops the world's config values when its folder closes without a server having started, such as when opening the
 * world failed or was cancelled.
 */
@Mixin(LevelStorageSource.LevelStorageAccess.class)
public class LevelStorageAccessMixin {

    @Inject(method = "close", at = @At("HEAD"))
    private void close(CallbackInfo ci){
        PapyrusCore.onWorldClosed(((LevelStorageSource.LevelStorageAccess)(Object)this).getLevelPath(LevelResource.ROOT));
    }
}
