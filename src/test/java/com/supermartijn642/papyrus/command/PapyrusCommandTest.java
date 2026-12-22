package com.supermartijn642.papyrus.command;

import com.mojang.brigadier.CommandDispatcher;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseBox;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.commands.arguments.ValidationWrapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.flag.FeatureFlags;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Since 26.4 data pack functions and client suggestions use converted copies of the commands, which only take
 * serializable argument types, suggestions and requirements.
 */
class PapyrusCommandTest extends CoreTestBase {

    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();

    @BeforeEach
    void register(){
        Papyrus.register(PapyrusConfig.class);
        PapyrusCommand.register(this.dispatcher);
    }

    @Test
    void functionsParse(){
        ParseContext context = new ParseContext.Simple(LevelBasedPermissionSet.GAMEMASTER, RegistryAccess.EMPTY, FeatureFlags.DEFAULT_FLAGS, ValidationWrapper.Provider.IMMEDIATE);
        ParseBox.Result result = ParseBox.fromFullTree(this.dispatcher).parse("papyrus set papyrus remoteEditing.opLevel 3", context);
        assertDoesNotThrow(result::unpack);
    }

    @Test
    void suggestionsConvert(){
        assertDoesNotThrow(() -> SuggestionBox.fromFullTree(this.dispatcher));
    }
}
