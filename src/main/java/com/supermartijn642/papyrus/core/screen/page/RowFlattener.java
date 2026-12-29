package com.supermartijn642.papyrus.core.screen.page;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntBiFunction;

/**
 * Turns a tab's sections and values into the rows of the value list, for the filters, the collapsed sections and the
 * list's width. Pure and generic over the section and value types, so the rules are tested without a session:
 * <ul>
 *     <li>the tab's root has no header; a section without anything to show is left out;</li>
 *     <li>with Advanced off, advanced sections and values are left out;</li>
 *     <li>while searching only the hits show, every section is open and so is the "Not available" group;</li>
 *     <li>under Changed only only values that aren't their default (or were shown since the filter turned on) show;</li>
 *     <li>values whose condition is false go to a collapsed "Not available" group at the end of their section;</li>
 *     <li>table sections become one table row when the list is wide enough and no filter is on, else normal rows;</li>
 *     <li>the "Set on the server" group comes last, collapsed, and is left out under Changed only;</li>
 *     <li>"N more in advanced" follows while searching with hidden advanced hits.</li>
 * </ul>
 */
public final class RowFlattener {

    /**
     * The width of a table's first column, with the row names.
     */
    public static final int TABLE_NAME_WIDTH = 100;
    /**
     * The least width per value column of a table.
     */
    public static final int TABLE_COLUMN_WIDTH = 70;

    private RowFlattener(){
    }

    /**
     * How the flattener reads sections and values.
     */
    public interface Tree<S,V> {

        List<S> getChildren(S section);

        List<V> getValues(S section);

        boolean isTable(S section);

        boolean isAdvanced(S section);

        boolean isAdvancedValue(V value);

        boolean isActive(V value);

        /**
         * Whether "Changed only" lists the value.
         */
        boolean isNotDefault(V value);

        /**
         * The key that puts values of a table's rows in the same column.
         */
        String getColumnKey(V value);
    }

    public static final class Options<S,V> {

        private boolean advanced, changedOnly, tables = true, serverOnlyExpanded;
        private Set<V> sticky = Set.of(), hits;
        private Set<S> collapsed = Set.of(), notAvailableExpanded = Set.of();
        private int listWidth = Integer.MAX_VALUE, hiddenAdvanced;
        private ToIntBiFunction<S,Integer> tableWidth = (section, depth) -> 0;

        public Options<S,V> advanced(boolean advanced){
            this.advanced = advanced;
            return this;
        }

        /**
         * @param sticky values that still show under Changed only though they are their default again
         */
        public Options<S,V> changedOnly(boolean changedOnly, Set<V> sticky){
            this.changedOnly = changedOnly;
            this.sticky = sticky;
            return this;
        }

        /**
         * @param hits           the values matching the search, or null when not searching
         * @param hiddenAdvanced the number of advanced matches hidden because Advanced is off
         */
        public Options<S,V> search(Set<V> hits, int hiddenAdvanced){
            this.hits = hits;
            this.hiddenAdvanced = hiddenAdvanced;
            return this;
        }

        public Options<S,V> collapsed(Set<S> collapsed){
            this.collapsed = collapsed;
            return this;
        }

        public Options<S,V> notAvailableExpanded(Set<S> expanded){
            this.notAvailableExpanded = expanded;
            return this;
        }

        public Options<S,V> serverOnlyExpanded(boolean expanded){
            this.serverOnlyExpanded = expanded;
            return this;
        }

        /**
         * @param tables    whether the layout allows tables at all (not in the narrow layout)
         * @param listWidth the width of the value list
         */
        public Options<S,V> layout(boolean tables, int listWidth){
            this.tables = tables;
            this.listWidth = listWidth;
            return this;
        }

        /**
         * @param tableWidth the least list width at which a table section's editors fit, given the section and its depth
         */
        public Options<S,V> tableWidth(ToIntBiFunction<S,Integer> tableWidth){
            this.tableWidth = tableWidth;
            return this;
        }

        boolean isSearching(){
            return this.hits != null;
        }

        boolean isFiltering(){
            return this.hits != null || this.changedOnly;
        }
    }

    public static <S,V> List<PageRow<S,V>> flatten(Tree<S,V> tree, S root, List<V> serverOnly, Options<S,V> options){
        List<PageRow<S,V>> rows = new ArrayList<>();
        addContent(tree, root, 0, options, rows);

        if(!options.changedOnly){
            List<V> shownServerOnly = new ArrayList<>();
            for(V value : serverOnly){
                if(isShown(tree, value, options))
                    shownServerOnly.add(value);
            }
            if(!shownServerOnly.isEmpty()){
                rows.add(PageRow.serverOnly(shownServerOnly.size()));
                if(options.serverOnlyExpanded || options.isSearching())
                    shownServerOnly.forEach(value -> rows.add(PageRow.serverOnlyValue(value)));
            }
        }

        if(rows.isEmpty())
            rows.add(PageRow.empty());
        if(options.isSearching() && !options.advanced && options.hiddenAdvanced > 0)
            rows.add(PageRow.advancedHint(options.hiddenAdvanced));
        return rows;
    }

    /**
     * The number of values in the section and below that the list can show with Advanced on or off.
     */
    public static <S,V> int countValues(Tree<S,V> tree, S section, boolean advanced){
        int count = 0;
        for(V value : tree.getValues(section)){
            if(advanced || !tree.isAdvancedValue(value))
                count++;
        }
        for(S child : tree.getChildren(section)){
            if(advanced || !tree.isAdvanced(child))
                count += countValues(tree, child, advanced);
        }
        return count;
    }

    /**
     * Whether the table section shows as one table with these options.
     */
    public static <S,V> boolean showsAsTable(Tree<S,V> tree, S section, Options<S,V> options){
        return showsAsTable(tree, section, 0, options);
    }

    private static <S,V> boolean showsAsTable(Tree<S,V> tree, S section, int depth, Options<S,V> options){
        if(!tree.isTable(section) || !options.tables || options.isFiltering())
            return false;
        List<S> rows = tableRows(tree, section, options.advanced);
        if(rows.isEmpty())
            return false;
        int columns = tableColumns(tree, section, options.advanced).size();
        return columns > 0 && options.listWidth >= TABLE_NAME_WIDTH + columns * TABLE_COLUMN_WIDTH
            && options.listWidth >= options.tableWidth.applyAsInt(section, depth);
    }

    /**
     * The rows of a table: the section's subsections that show.
     */
    public static <S,V> List<S> tableRows(Tree<S,V> tree, S section, boolean advanced){
        List<S> rows = new ArrayList<>();
        for(S child : tree.getChildren(section)){
            if(!advanced && tree.isAdvanced(child))
                continue;
            for(V value : tree.getValues(child)){
                if(advanced || !tree.isAdvancedValue(value)){
                    rows.add(child);
                    break;
                }
            }
        }
        return rows;
    }

    /**
     * The column keys of a table, in the order they first appear.
     */
    public static <S,V> List<String> tableColumns(Tree<S,V> tree, S section, boolean advanced){
        Set<String> columns = new LinkedHashSet<>();
        for(S row : tableRows(tree, section, advanced)){
            for(V value : tree.getValues(row)){
                if(advanced || !tree.isAdvancedValue(value))
                    columns.add(tree.getColumnKey(value));
            }
        }
        return new ArrayList<>(columns);
    }

    private static <S,V> boolean isShown(Tree<S,V> tree, V value, Options<S,V> options){
        if(!options.advanced && tree.isAdvancedValue(value))
            return false;
        if(options.hits != null && !options.hits.contains(value))
            return false;
        return !options.changedOnly || tree.isNotDefault(value) || options.sticky.contains(value);
    }

    /**
     * Adds the rows inside the section (not its header).
     */
    private static <S,V> void addContent(Tree<S,V> tree, S section, int depth, Options<S,V> options, List<PageRow<S,V>> rows){
        List<V> active = new ArrayList<>(), inactive = new ArrayList<>();
        for(V value : tree.getValues(section)){
            if(isShown(tree, value, options))
                (tree.isActive(value) ? active : inactive).add(value);
        }
        active.forEach(value -> rows.add(PageRow.value(value, depth)));

        if(showsAsTable(tree, section, depth, options)){
            rows.add(PageRow.table(section, depth));
        }else{
            for(S child : tree.getChildren(section)){
                if(!options.advanced && tree.isAdvanced(child))
                    continue;
                List<PageRow<S,V>> childRows = new ArrayList<>();
                addContent(tree, child, depth + 1, options, childRows);
                if(childRows.isEmpty())
                    continue;
                rows.add(PageRow.section(child, depth));
                if(options.isSearching() || !options.collapsed.contains(child))
                    rows.addAll(childRows);
            }
        }

        if(!inactive.isEmpty()){
            rows.add(PageRow.notAvailable(section, depth, inactive.size()));
            if(options.isSearching() || options.notAvailableExpanded.contains(section))
                inactive.forEach(value -> rows.add(PageRow.value(value, depth + 1)));
        }
    }
}
