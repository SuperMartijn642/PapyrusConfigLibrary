package com.supermartijn642.papyrus.neoforge;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who may change the server's values: {@code papyrus.edit} for every mod, which operators have by default, and
 * {@code papyrus.edit.<modid>} for one mod, which is the same as {@code papyrus.edit} unless a permission mod sets it.
 */
public class PapyrusPermissions {

    private static final PermissionNode<Boolean> EDIT = new PermissionNode<>(
        Papyrus.MODID, "edit", PermissionTypes.BOOLEAN,
        (player, uuid, context) -> player != null && player.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(PapyrusConfig.REMOTE_EDITING_OP_LEVEL.get())))
    );
    private static final Map<String,PermissionNode<Boolean>> EDIT_MOD = new ConcurrentHashMap<>();

    /**
     * Fired each time a server starts, after mods registered their configs.
     */
    public static void registerNodes(PermissionGatherEvent.Nodes event){
        EDIT_MOD.clear();
        event.addNodes(EDIT);
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(EDIT_MOD.containsKey(config.getModid()))
                continue;
            PermissionNode<Boolean> node = new PermissionNode<>(
                Papyrus.MODID, "edit." + config.getModid(), PermissionTypes.BOOLEAN,
                (player, uuid, context) -> player != null && PermissionAPI.getPermission(player, EDIT)
            );
            EDIT_MOD.put(config.getModid(), node);
            event.addNodes(node);
        }
    }

    /**
     * @param modid the mod, or null for whether the player may edit any mod
     */
    public static boolean canEdit(MinecraftServer server, ServerPlayer player, String modid){
        if(server.isSingleplayerOwner(player.nameAndId()))
            return true;
        if(!PapyrusConfig.REMOTE_EDITING_ENABLED.get())
            return false;
        if(modid == null)
            return PermissionAPI.getPermission(player, EDIT) || EDIT_MOD.values().stream().anyMatch(node -> PermissionAPI.getPermission(player, node));
        PermissionNode<Boolean> node = EDIT_MOD.get(modid);
        return node != null && PermissionAPI.getPermission(player, node);
    }
}
