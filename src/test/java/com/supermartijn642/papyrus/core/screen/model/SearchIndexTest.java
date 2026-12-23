package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.screen.WorldState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.supermartijn642.papyrus.core.screen.model.EditSessionTest.edit;
import static org.junit.jupiter.api.Assertions.*;

public class SearchIndexTest extends CoreTestBase {

    private ConfigValue<Integer> distance;
    private ConfigValue<Integer> maxDistance;
    private ConfigValue<Integer> debugDistance;
    private ConfigValue<Integer> speed;
    private ConfigValue<String> label;
    private ConfigValue<Integer> viewDistance;
    private TranslationScreenPlatform screenPlatform;
    private EditSession session;
    private SearchIndex index;

    @BeforeEach
    public void setUp(){
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.distance = common.intValue("distance").defaultValue(5).live();
        this.maxDistance = common.intValue("maxDistance").defaultValue(5).live();
        this.debugDistance = common.intValue("debugDistance").defaultValue(5).live().advanced();
        this.label = common.stringValue("label").defaultValue("far distance").live();
        common.push("rendering");
        this.speed = common.intValue("speed").defaultValue(1).live().comment("The distance per tick");
        common.pop();
        common.build();
        ConfigBuilder client = Papyrus.builder("testmod", ConfigSide.CLIENT);
        this.viewDistance = client.intValue("viewDistance").defaultValue(8).live();
        client.build();
        this.screenPlatform = new TranslationScreenPlatform();
        this.screenPlatform.translations.put("config.testmod.distance", "Reach");
        this.session = EditSession.create("testmod", WorldState.NONE, this.screenPlatform);
        this.index = new SearchIndex(this.session, this.screenPlatform::translate);
    }

    private List<ValueEdit<?>> edits(List<SearchResult> results){
        return results.stream().<ValueEdit<?>>map(SearchResult::edit).toList();
    }

    @Test
    public void ranksNameOverDescriptionOverValue(){
        List<SearchResult> results = this.index.search("distance", ConfigTab.SERVER, true);
        List<ValueEdit<?>> edits = this.edits(results);
        assertEquals(5, edits.size());
        // Names first, in declaration order on a tie
        assertEquals(List.of(edit(this.session, this.maxDistance), edit(this.session, this.debugDistance)), edits.subList(0, 2));
        assertEquals(SearchResult.Field.NAME, results.getFirst().field());
        assertEquals(results.get(0).score(), results.get(1).score());
        // The translated name "Reach" doesn't match, the key does
        assertEquals(edit(this.session, this.distance), edits.get(2));
        assertEquals(SearchResult.Field.KEY, results.get(2).field());
        assertEquals(edit(this.session, this.speed), edits.get(3));
        assertEquals(SearchResult.Field.DESCRIPTION, results.get(3).field());
        assertEquals(edit(this.session, this.label), edits.get(4));
        assertEquals(SearchResult.Field.VALUE, results.get(4).field());
        for(int i = 1; i < results.size(); i++)
            assertTrue(results.get(i - 1).score() >= results.get(i).score());
    }

    @Test
    public void exactNameComesFirst(){
        List<SearchResult> results = this.index.search("reach", ConfigTab.SERVER, true);
        assertEquals(List.of(edit(this.session, this.distance)), this.edits(results));
        SearchResult reach = results.getFirst();
        assertEquals(SearchResult.Field.NAME, reach.field());
        // A key hit
        List<SearchResult> keyResults = this.index.search("maxdistance", ConfigTab.SERVER, true);
        assertEquals(List.of(edit(this.session, this.maxDistance)), this.edits(keyResults));
        assertEquals(SearchResult.Field.KEY, keyResults.getFirst().field());
        assertTrue(reach.score() > keyResults.getFirst().score());
    }

    @Test
    public void ignoresCaseAndAccents(){
        List<ValueEdit<?>> plain = this.edits(this.index.search("max distance", ConfigTab.SERVER, true));
        assertEquals(1, plain.size());
        assertEquals(plain, this.edits(this.index.search("  M\u00C1X   D\u00EDstance ", ConfigTab.SERVER, true)));
        assertEquals("cafe", SearchIndex.normalize("Caf\u00E9"));
    }

    @Test
    public void everyWordMustMatch(){
        assertEquals(List.of(edit(this.session, this.maxDistance)), this.edits(this.index.search("max distance", ConfigTab.SERVER, true)));
        assertTrue(this.index.search("max nothing", ConfigTab.SERVER, true).isEmpty());
        assertTrue(this.index.search("   ", ConfigTab.SERVER, true).isEmpty());
        // Sections count too
        assertEquals(List.of(edit(this.session, this.speed)), this.edits(this.index.search("rendering speed", ConfigTab.SERVER, true)));
    }

    @Test
    public void valueTextFollowsEdits(){
        assertEquals(List.of(edit(this.session, this.label)), this.edits(this.index.search("far", ConfigTab.SERVER, true)));
        edit(this.session, this.label).setValue("near");
        assertTrue(this.index.search("far", ConfigTab.SERVER, true).isEmpty());
        assertEquals(List.of(edit(this.session, this.label)), this.edits(this.index.search("near", ConfigTab.SERVER, true)));
    }

    @Test
    public void hiddenAdvancedMatchesAreMarkedAndNotCounted(){
        List<SearchResult> results = this.index.search("debug", ConfigTab.SERVER, false);
        assertEquals(1, results.size());
        assertTrue(results.getFirst().hiddenAdvanced());
        assertFalse(this.index.search("debug", ConfigTab.SERVER, true).getFirst().hiddenAdvanced());

        Map<ConfigTab,Integer> counts = this.index.countPerTab("distance", false);
        assertEquals(Map.of(ConfigTab.CLIENT, 1, ConfigTab.SERVER, 4), counts);
        assertEquals(Map.of(ConfigTab.CLIENT, 1, ConfigTab.SERVER, 5), this.index.countPerTab("distance", true));
        assertEquals(List.of(edit(this.session, this.viewDistance)), this.edits(this.index.search("distance", ConfigTab.CLIENT, false)));
    }
}
