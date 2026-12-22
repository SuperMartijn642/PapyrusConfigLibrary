package com.supermartijn642.papyrus.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PapyrusCommandTest extends CoreTestBase {

    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();

    @BeforeEach
    void register(){
        Papyrus.register(PapyrusConfig.class);
        PapyrusCommand.register(this.dispatcher);
    }

    /**
     * Parses a command the way the game does for data pack functions, with a source which has no server.
     */
    private boolean parses(PermissionSet permissions){
        CommandSourceStack source = new CommandSourceStack(CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null, permissions, "", CommonComponents.EMPTY, null, null);
        ParseResults<CommandSourceStack> results = this.dispatcher.parse("papyrus set papyrus remoteEditing.opLevel 3", source);
        return !results.getReader().canRead() && results.getExceptions().isEmpty();
    }

    @Test
    void functionsWithPermissionParse(){
        assertTrue(this.parses(LevelBasedPermissionSet.GAMEMASTER));
    }

    @Test
    void functionsWithoutPermissionDoNotParse(){
        assertFalse(this.parses(PermissionSet.NO_PERMISSIONS));
    }
}
