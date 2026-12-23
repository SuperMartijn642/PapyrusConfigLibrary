package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.core.screen.OtherModScreen;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class ModListModelTest {

    private static final Map<String,String> NAMES = Map.of("create", "Create", "alpha", "alpha mod", "beta", "Beta", "zeta", "Zeta Tools",
        "extra", "Extra Utilities", "other", "Other Thing");
    private static final Map<String,Integer> COUNTS = Map.of("create", 3, "beta", 0, "zeta", 12);

    private static ModListModel model(List<String> papyrus, List<OtherModScreen> others, boolean showOthers){
        return new ModListModel(papyrus, others, showOthers, modid -> NAMES.getOrDefault(modid, modid), modid -> COUNTS.getOrDefault(modid, 0));
    }

    private static List<String> modids(List<ModListModel.Entry> entries){
        return entries.stream().map(ModListModel.Entry::modid).toList();
    }

    @Test
    public void groupsPapyrusModsAndOtherMods(){
        ModListModel model = model(List.of("create", "beta"), List.of(new OtherModScreen("extra", "Extra Utilities")), true);
        assertEquals(List.of("beta", "create"), modids(model.getPapyrusEntries()));
        assertEquals(List.of("extra"), modids(model.getOtherEntries()));
        assertTrue(model.getPapyrusEntries().stream().allMatch(ModListModel.Entry::papyrus));
        assertTrue(model.getOtherEntries().stream().noneMatch(ModListModel.Entry::papyrus));
    }

    @Test
    public void sortsByNameIgnoringCase(){
        ModListModel model = model(List.of("zeta", "beta", "alpha", "create"), List.of(), true);
        assertEquals(List.of("alpha", "beta", "create", "zeta"), modids(model.getPapyrusEntries()));
    }

    @Test
    public void sortsOtherModsByNameToo(){
        ModListModel model = model(List.of(), List.of(new OtherModScreen("other", "Other Thing"), new OtherModScreen("extra", "Extra Utilities"),
            new OtherModScreen("alpha", "alpha mod")), true);
        assertEquals(List.of("alpha", "extra", "other"), modids(model.getOtherEntries()));
    }

    @Test
    public void showsCountsOfValuesThatAreNotDefault(){
        ModListModel model = model(List.of("create", "beta", "zeta"), List.of(new OtherModScreen("extra", "Extra Utilities")), true);
        assertEquals(0, model.getPapyrusEntries().get(0).notDefault());
        assertEquals(3, model.getPapyrusEntries().get(1).notDefault());
        assertEquals(12, model.getPapyrusEntries().get(2).notDefault());
        assertEquals(0, model.getOtherEntries().get(0).notDefault());
    }

    @Test
    public void negativeCountsBecomeZero(){
        ModListModel model = new ModListModel(List.of("create"), List.of(), true, modid -> modid, modid -> -4);
        assertEquals(0, model.getPapyrusEntries().get(0).notDefault());
    }

    @Test
    public void hidesOtherModsWhenNotShown(){
        ModListModel model = model(List.of("create"), List.of(new OtherModScreen("extra", "Extra Utilities")), false);
        assertEquals(List.of("create"), modids(model.getPapyrusEntries()));
        assertTrue(model.getOtherEntries().isEmpty());
        model.setFilter("extra");
        assertTrue(model.getOtherEntries().isEmpty());
    }

    @Test
    public void aModWithPapyrusConfigsIsNotListedAsAnotherMod(){
        ModListModel model = model(List.of("create"), List.of(new OtherModScreen("create", "Create"), new OtherModScreen("extra", "Extra Utilities")), true);
        assertEquals(List.of("create"), modids(model.getPapyrusEntries()));
        assertEquals(List.of("extra"), modids(model.getOtherEntries()));
    }

    @Test
    public void duplicatesAreListedOnce(){
        ModListModel model = model(List.of("create", "create"), List.of(new OtherModScreen("extra", "Extra"), new OtherModScreen("extra", "Extra")), true);
        assertEquals(1, model.getPapyrusEntries().size());
        assertEquals(1, model.getOtherEntries().size());
    }

    @Test
    public void otherModsWithoutNameUseTheDisplayName(){
        ModListModel model = model(List.of(), List.of(new OtherModScreen("extra", "")), true);
        assertEquals("Extra Utilities", model.getOtherEntries().get(0).name());
    }

    @Test
    public void unknownModsAreNamedByTheirId(){
        ModListModel model = new ModListModel(List.of("mystery"), List.of(), true, modid -> null, modid -> 0);
        assertEquals("mystery", model.getPapyrusEntries().get(0).name());
    }

    @Test
    public void filtersByNameAndModId(){
        ModListModel model = model(List.of("create", "beta", "zeta"), List.of(new OtherModScreen("extra", "Extra Utilities"),
            new OtherModScreen("other", "Other Thing")), true);
        model.setFilter("ZETA");
        assertEquals(List.of("zeta"), modids(model.getPapyrusEntries()));
        assertTrue(model.getOtherEntries().isEmpty());
        model.setFilter("util");
        assertTrue(model.getPapyrusEntries().isEmpty());
        assertEquals(List.of("extra"), modids(model.getOtherEntries()));
        model.setFilter("tools");
        assertEquals(List.of("zeta"), modids(model.getPapyrusEntries()));
    }

    @Test
    public void everyWordOfTheFilterMustMatch(){
        ModListModel model = model(List.of("zeta", "beta"), List.of(new OtherModScreen("extra", "Extra Utilities")), true);
        model.setFilter("  zeta   tools ");
        assertEquals(List.of("zeta"), modids(model.getPapyrusEntries()));
        model.setFilter("zeta beta");
        assertTrue(model.getPapyrusEntries().isEmpty());
        assertEquals("zeta beta", model.getFilter());
    }

    @Test
    public void clearingTheFilterShowsEverythingAgain(){
        ModListModel model = model(List.of("create", "beta"), List.of(new OtherModScreen("extra", "Extra Utilities")), true);
        model.setFilter("nothing like this");
        assertTrue(model.getPapyrusEntries().isEmpty());
        assertTrue(model.getOtherEntries().isEmpty());
        model.setFilter("");
        assertEquals(2, model.getPapyrusEntries().size());
        assertEquals(1, model.getOtherEntries().size());
        model.setFilter(null);
        assertEquals("", model.getFilter());
    }

    @Test
    public void refreshingCountsReadsThemAgainAndKeepsOrderAndFilter(){
        int[] zeta = {12};
        ModListModel model = new ModListModel(List.of("zeta", "create", "beta"), List.of(), true, modid -> NAMES.getOrDefault(modid, modid),
            modid -> modid.equals("zeta") ? zeta[0] : COUNTS.getOrDefault(modid, 0));
        model.setFilter("e");
        zeta[0] = 2;
        model.refreshCounts();
        assertEquals(List.of("beta", "create", "zeta"), modids(model.getPapyrusEntries()));
        assertEquals(2, model.getPapyrusEntries().get(2).notDefault());
        assertEquals("e", model.getFilter());
        model.setFilter("zeta");
        assertEquals(2, model.getPapyrusEntries().get(0).notDefault());
        model.setFilter("");
        assertEquals(2, model.getPapyrusEntries().get(2).notDefault());
    }

    @Test
    public void filteredEntriesKeepTheirOrderAndCounts(){
        ModListModel model = model(List.of("zeta", "create", "beta"), List.of(), true);
        model.setFilter("e");
        assertEquals(List.of("beta", "create", "zeta"), modids(model.getPapyrusEntries()));
        assertEquals(3, model.getPapyrusEntries().get(1).notDefault());
    }
}
