package com.supermartijn642.papyrus.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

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

    @Test
    void answersAreOneMessage() throws Exception{
        List<String> messages = new ArrayList<>();
        CommandSource console = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message){
                messages.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess(){
                return true;
            }

            @Override
            public boolean acceptsFailure(){
                return true;
            }

            @Override
            public boolean shouldInformAdmins(){
                return false;
            }
        };
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.SERVER);
        ConfigValue<Integer> radius = builder.intValue("radius").range(0, 10).defaultValue(2);
        builder.build();
        // Two more lines, about the world's own value and that it needs a restart
        ((ValueImpl<Integer,?>)radius).setLayer(ValueLayer.WORLD_FILE, 3);
        this.dispatcher.execute("papyrus get testmod radius", new CommandSourceStack(console, Vec3.ZERO, Vec2.ZERO, null, LevelBasedPermissionSet.OWNER, "", CommonComponents.EMPTY, null, null));
        assertEquals(1, messages.size());
        assertEquals(3, messages.get(0).lines().count(), messages.get(0));
    }
}
