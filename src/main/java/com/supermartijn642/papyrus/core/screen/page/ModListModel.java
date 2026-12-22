package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.core.screen.OtherModScreen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * The entries of the pause-menu list, without drawing: Papyrus mods sorted by name with their counts, then other mods
 * with a loader config screen (when shown) sorted by name, both filtered by the search text.
 */
public final class ModListModel {

    private static final Comparator<Entry> ORDER = Comparator.comparing((Entry entry) -> entry.name().toLowerCase(Locale.ROOT))
        .thenComparing(Entry::name).thenComparing(Entry::modid);

    private final ToIntFunction<String> notDefault;
    private List<Entry> papyrusEntries;
    private final List<Entry> otherEntries;
    private List<Entry> shownPapyrus, shownOther;
    private String filter = "";

    /**
     * @param modName    a mod's display name, for sorting and filtering
     * @param notDefault a Papyrus mod's count of values that differ from their defaults, normally
     *                   {@code ConfigCounts.countNotDefault}
     */
    public ModListModel(List<String> papyrusMods, List<OtherModScreen> otherMods, boolean showOtherMods, Function<String,String> modName, ToIntFunction<String> notDefault){
        this.notDefault = notDefault;
        Set<String> papyrusIds = new HashSet<>();
        List<Entry> papyrus = new ArrayList<>();
        for(String modid : papyrusMods){
            if(!papyrusIds.add(modid))
                continue;
            papyrus.add(new Entry(modid, nameOf(modName, modid), true, Math.max(0, notDefault.applyAsInt(modid))));
        }
        papyrus.sort(ORDER);
        this.papyrusEntries = List.copyOf(papyrus);

        List<Entry> others = new ArrayList<>();
        if(showOtherMods){
            Set<String> otherIds = new HashSet<>();
            for(OtherModScreen other : otherMods){
                // A mod with Papyrus configs opens its Papyrus screen, so it is only listed in the first group
                if(papyrusIds.contains(other.modid()) || !otherIds.add(other.modid()))
                    continue;
                String name = other.name() == null || other.name().isEmpty() ? nameOf(modName, other.modid()) : other.name();
                others.add(new Entry(other.modid(), name, false, 0));
            }
            others.sort(ORDER);
        }
        this.otherEntries = List.copyOf(others);
        this.shownPapyrus = this.papyrusEntries;
        this.shownOther = this.otherEntries;
    }

    private static String nameOf(Function<String,String> modName, String modid){
        String name = modName.apply(modid);
        return name == null || name.isEmpty() ? modid : name;
    }

    /**
     * @param notDefault 0 for other mods
     */
    public record Entry(String modid, String name, boolean papyrus, int notDefault) {
    }

    /**
     * Shows only the mods whose name or mod id contains every word of the filter, ignoring case.
     */
    public void setFilter(String filter){
        this.filter = filter == null ? "" : filter.strip();
        String[] words = this.filter.toLowerCase(Locale.ROOT).split("\\s+");
        this.shownPapyrus = this.filter.isEmpty() ? this.papyrusEntries : this.filtered(this.papyrusEntries, words);
        this.shownOther = this.filter.isEmpty() ? this.otherEntries : this.filtered(this.otherEntries, words);
    }

    /**
     * Counts the values that differ from their defaults again, for when the list shows again after a config screen
     * changed some. The order and the filter stay.
     */
    public void refreshCounts(){
        List<Entry> refreshed = new ArrayList<>(this.papyrusEntries.size());
        for(Entry entry : this.papyrusEntries)
            refreshed.add(new Entry(entry.modid(), entry.name(), true, Math.max(0, this.notDefault.applyAsInt(entry.modid()))));
        this.papyrusEntries = List.copyOf(refreshed);
        this.setFilter(this.filter);
    }

    public String getFilter(){
        return this.filter;
    }

    private List<Entry> filtered(List<Entry> entries, String[] words){
        List<Entry> result = new ArrayList<>();
        for(Entry entry : entries){
            String name = entry.name().toLowerCase(Locale.ROOT);
            String modid = entry.modid().toLowerCase(Locale.ROOT);
            boolean matches = true;
            for(String word : words){
                if(!name.contains(word) && !modid.contains(word)){
                    matches = false;
                    break;
                }
            }
            if(matches)
                result.add(entry);
        }
        return List.copyOf(result);
    }

    public List<Entry> getPapyrusEntries(){
        return this.shownPapyrus;
    }

    /**
     * Empty when other mods aren't shown.
     */
    public List<Entry> getOtherEntries(){
        return this.shownOther;
    }
}
