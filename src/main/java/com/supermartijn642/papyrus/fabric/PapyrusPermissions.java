package com.supermartijn642.papyrus.fabric;

import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

/**
 * Who may change the server's values: {@code papyrus.edit} for every mod, which operators have by default, and
 * {@code papyrus.edit.<modid>} for one mod, which is the same as {@code papyrus.edit} unless a permission mod sets it.
 * Permission mods are asked through the Fabric Permissions API; without it only the defaults apply.
 */
public class PapyrusPermissions {

    private static final String PERMISSIONS_API_MODID = "fabric-permissions-api-v0";
    private static final String EDIT = "papyrus.edit";

    /**
     * @param modid the mod, or null for whether the player may edit any mod
     */
    public static boolean canEdit(MinecraftServer server, ServerPlayer player, String modid){
        if(server.isSingleplayerOwner(player.nameAndId()))
            return true;
        if(!PapyrusConfig.REMOTE_EDITING_ENABLED.get())
            return false;
        if(modid == null)
            return canEditAll(player) || ConfigManager.getConfigs().stream().map(ConfigImpl::getModid).distinct().anyMatch(other -> canEditMod(player, other));
        return ConfigManager.getConfigs().stream().anyMatch(config -> config.getModid().equals(modid)) && canEditMod(player, modid);
    }

    private static boolean canEditAll(ServerPlayer player){
        return check(player, EDIT, player.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(PapyrusConfig.REMOTE_EDITING_OP_LEVEL.get()))));
    }

    private static boolean canEditMod(ServerPlayer player, String modid){
        return check(player, EDIT + "." + modid, canEditAll(player));
    }

    private static boolean check(ServerPlayer player, String permission, boolean defaultValue){
        if(!FabricLoader.getInstance().isModLoaded(PERMISSIONS_API_MODID))
            return defaultValue;
        return PermissionsApi.check(player, permission, defaultValue);
    }

    /**
     * Only loaded when the Fabric Permissions API is installed.
     */
    private static class PermissionsApi {

        private static boolean check(ServerPlayer player, String permission, boolean defaultValue){
            return Permissions.check(player, permission, defaultValue);
        }
    }
}
