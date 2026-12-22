package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusCore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class SyncTest extends CoreTestBase {

    private static final String FILE = "testmod-common.toml";

    private ConfigValue<Integer> radius;
    private ConfigValue<Integer> local;

    private void buildCommon(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = builder.intValue("radius").range(1, 6).defaultValue(2).live();
        this.local = builder.intValue("local").defaultValue(1).live().dontSync();
        builder.build();
    }

    private void reload(){
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-common").getFile());
    }

    private static <T> byte[] encode(ConfigValue<T> value, T object){
        PapyrusBuffer buffer = new PapyrusBuffer();
        value.getType().encode(object, buffer);
        return buffer.toByteArray();
    }

    @Test
    public void serverValuesOverrideTheFileUntilTheClientLeaves() throws Exception{
        this.writeConfig(FILE, "radius = 4\nlocal = 7\n");
        this.buildCommon();
        assertEquals(List.of("testmod-common"), PapyrusCore.getSyncedConfigIds());
        PapyrusBuffer buffer = new PapyrusBuffer();
        PapyrusCore.writeSync("testmod-common", buffer);
        byte[] sent = buffer.toByteArray();

        // The client has other values in its own file
        this.writeConfig(FILE, "radius = 1\nlocal = 3\n");
        this.reload();
        assertEquals(1, this.radius.get());
        this.platform.sentSyncs.clear();

        PapyrusCore.readSync("testmod-common", PapyrusBuffer.wrap(sent));
        PapyrusCore.onClientJoined();
        assertEquals(4, this.radius.get());
        assertEquals(ValueLayer.SERVER, this.radius.getSource());
        // Not synced, so the client's own
        assertEquals(3, this.local.get());
        // Changes from the server aren't sent back out
        assertTrue(this.platform.sentSyncs.isEmpty());

        PapyrusCore.onClientLeft();
        assertEquals(1, this.radius.get());
        assertEquals(ValueLayer.CONFIG_FILE, this.radius.getSource());
    }

    @Test
    public void unknownAndInvalidSyncedValuesAreSkipped(){
        this.buildCommon();
        PapyrusBuffer buffer = new PapyrusBuffer();
        buffer.writeVarInt(3);
        buffer.writeString("removed");
        buffer.writeBytes(encode(this.radius, 5));
        buffer.writeString("local");
        buffer.writeBytes(encode(this.local, 5));
        buffer.writeString("radius");
        buffer.writeBytes(encode(this.radius, 99));
        PapyrusCore.readSync("testmod-common", PapyrusBuffer.wrap(buffer.toByteArray()));
        assertEquals(2, this.radius.get());
        assertEquals(1, this.local.get());
        // Unknown configs are ignored
        PapyrusCore.readSync("othermod-common", PapyrusBuffer.wrap(new byte[]{0}));
    }

    @Test
    public void syncIsIgnoredWhileTheLocalServerRuns(){
        this.buildCommon();
        PapyrusCore.onServerStarting(this.gameDirectory.resolve("world"));
        PapyrusBuffer buffer = new PapyrusBuffer();
        buffer.writeVarInt(1);
        buffer.writeString("radius");
        buffer.writeBytes(encode(this.radius, 5));
        PapyrusCore.readSync("testmod-common", PapyrusBuffer.wrap(buffer.toByteArray()));
        assertEquals(2, this.radius.get());
    }

    @Test
    public void syncedValuesRoundTripThroughTheirType() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<String> name = builder.stringValue("name").defaultValue("steve").live();
        ConfigValue<List<Integer>> numbers = builder.listValue("numbers", ValueTypes.intType()).defaultValue(List.of(1, 2)).live();
        builder.build();
        this.writeConfig(FILE, "name = \"alex\"\nnumbers = [3, 4, 5]\n");
        this.reload();
        PapyrusBuffer buffer = new PapyrusBuffer();
        PapyrusCore.writeSync("testmod-common", buffer);
        byte[] sent = buffer.toByteArray();

        this.writeConfig(FILE, "name = \"steve\"\nnumbers = [1]\n");
        this.reload();
        assertEquals("steve", name.get());
        PapyrusCore.readSync("testmod-common", PapyrusBuffer.wrap(sent));
        assertEquals("alex", name.get());
        assertEquals(List.of(3, 4, 5), numbers.get());
    }

    @Test
    public void clientValuesReachTheServer() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.CLIENT);
        ConfigValue<Integer> hand = builder.intValue("hand").range(0, 1).defaultValue(0).live().sentToServer();
        ConfigValue<Integer> own = builder.intValue("own").defaultValue(0).live();
        builder.build();
        assertTrue(PapyrusCore.hasClientValues());
        this.writeConfig("testmod-client.toml", "hand = 1\nown = 5\n");
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-client").getFile());
        // Not joined, so nothing is sent yet
        assertEquals(0, this.platform.clientValueSends);

        PapyrusBuffer buffer = new PapyrusBuffer();
        PapyrusCore.writeClientValues(buffer);
        UUID player = UUID.randomUUID();
        PapyrusCore.readClientValues(player, PapyrusBuffer.wrap(buffer.toByteArray()));
        ValueImpl<Integer,?> handImpl = (ValueImpl<Integer,?>)hand;
        assertEquals(1, handImpl.getPlayerValue(player));
        assertNull(((ValueImpl<Integer,?>)own).getPlayerValue(player));

        PapyrusCore.onPlayerLeft(player);
        assertNull(handImpl.getPlayerValue(player));
    }

    @Test
    public void changedClientValuesAreSentWhileJoined() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.CLIENT);
        builder.intValue("hand").range(0, 1).defaultValue(0).live().sentToServer();
        builder.build();
        PapyrusCore.onClientJoined();
        this.writeConfig("testmod-client.toml", "hand = 1\n");
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-client").getFile());
        assertEquals(1, this.platform.clientValueSends);
    }

    @Test
    public void playerValuesFallBackToTheDefaultNotTheHostsValue() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.CLIENT);
        ConfigValue<Integer> hand = builder.intValue("hand").range(0, 5).defaultValue(0).live().sentToServer();
        ConfigValue<Integer> own = builder.intValue("own").defaultValue(0).live();
        builder.build();
        this.writeConfig("testmod-client.toml", "hand = 4\nown = 5\n");
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-client").getFile());
        assertEquals(4, hand.get());
        assertEquals(5, own.get());

        // The host's own value isn't a guest's; a value that isn't sent has only the one
        assertEquals(0, hand.get(null));
        assertEquals(5, own.get(null));
    }

    @Test
    public void invalidClientValuesAreDropped(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.CLIENT);
        ConfigValue<Integer> hand = builder.intValue("hand").range(0, 1).defaultValue(0).live().sentToServer();
        builder.build();
        UUID player = UUID.randomUUID();
        PapyrusBuffer buffer = new PapyrusBuffer();
        buffer.writeVarInt(2);
        buffer.writeString("testmod-client");
        buffer.writeString("hand");
        buffer.writeBytes(encode(hand, 7));
        buffer.writeString("othermod-client");
        buffer.writeString("hand");
        buffer.writeBytes(encode(hand, 1));
        PapyrusCore.readClientValues(player, PapyrusBuffer.wrap(buffer.toByteArray()));
        assertNull(((ValueImpl<Integer,?>)hand).getPlayerValue(player));

        PapyrusBuffer tooMany = new PapyrusBuffer();
        tooMany.writeVarInt(1000000);
        PapyrusCore.readClientValues(player, PapyrusBuffer.wrap(tooMany.toByteArray()));
        assertNull(((ValueImpl<Integer,?>)hand).getPlayerValue(player));
    }
}
