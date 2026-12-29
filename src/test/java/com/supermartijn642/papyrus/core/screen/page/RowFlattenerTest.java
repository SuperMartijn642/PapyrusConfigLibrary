package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.core.screen.page.PageRow.Kind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RowFlattenerTest {

    private static final class Section {
        final String name;
        final List<Section> children = new ArrayList<>();
        final List<Value> values = new ArrayList<>();
        boolean table, advanced;

        Section(String name){
            this.name = name;
        }

        Section child(String name){
            Section child = new Section(name);
            this.children.add(child);
            return child;
        }

        Value value(String key){
            Value value = new Value(key);
            this.values.add(value);
            return value;
        }

        @Override
        public String toString(){
            return this.name;
        }
    }

    private static final class Value {
        final String key;
        boolean advanced, inactive, notDefault;

        Value(String key){
            this.key = key;
        }

        Value advanced(){
            this.advanced = true;
            return this;
        }

        Value inactive(){
            this.inactive = true;
            return this;
        }

        Value notDefault(){
            this.notDefault = true;
            return this;
        }

        @Override
        public String toString(){
            return this.key;
        }
    }

    private static final RowFlattener.Tree<Section,Value> TREE = new RowFlattener.Tree<>() {
        @Override
        public List<Section> getChildren(Section section){
            return section.children;
        }

        @Override
        public List<Value> getValues(Section section){
            return section.values;
        }

        @Override
        public boolean isTable(Section section){
            return section.table;
        }

        @Override
        public boolean isAdvanced(Section section){
            return section.advanced;
        }

        @Override
        public boolean isAdvancedValue(Value value){
            return value.advanced;
        }

        @Override
        public boolean isActive(Value value){
            return !value.inactive;
        }

        @Override
        public boolean isNotDefault(Value value){
            return value.notDefault;
        }

        @Override
        public String getColumnKey(Value value){
            return value.key;
        }
    };

    private static List<PageRow<Section,Value>> flatten(Section root, RowFlattener.Options<Section,Value> options){
        return RowFlattener.flatten(TREE, root, List.of(), options);
    }

    /**
     * Rows as short strings: "S:name@depth", "V:key@depth", "N:section(count)", "T:section", "O(count)", "o:key",
     * "A(count)", "E".
     */
    private static List<String> describe(List<PageRow<Section,Value>> rows){
        List<String> out = new ArrayList<>();
        for(PageRow<Section,Value> row : rows){
            out.add(switch(row.kind()){
                case SECTION -> "S:" + row.section() + "@" + row.depth();
                case VALUE -> "V:" + row.value() + "@" + row.depth();
                case NOT_AVAILABLE -> "N:" + row.section() + "(" + row.count() + ")";
                case TABLE -> "T:" + row.section();
                case SERVER_ONLY -> "O(" + row.count() + ")";
                case SERVER_ONLY_VALUE -> "o:" + row.value();
                case ADVANCED_HINT -> "A(" + row.count() + ")";
                case EMPTY -> "E";
            });
        }
        return out;
    }

    private static Section sample(){
        Section root = new Section("root");
        root.value("a");
        Section general = root.child("general");
        general.value("b");
        general.value("c").advanced();
        Section nested = general.child("nested");
        nested.value("d");
        Section expert = root.child("expert");
        expert.advanced = true;
        expert.value("e");
        return root;
    }

    @Test
    public void rootHasNoHeaderAndSectionsNest(){
        List<String> rows = describe(flatten(sample(), new RowFlattener.Options<Section,Value>().advanced(true)));
        assertEquals(List.of("V:a@0", "S:general@0", "V:b@1", "V:c@1", "S:nested@1", "V:d@2", "S:expert@0", "V:e@1"), rows);
    }

    @Test
    public void advancedOffHidesAdvancedSectionsAndValues(){
        List<String> rows = describe(flatten(sample(), new RowFlattener.Options<>()));
        assertEquals(List.of("V:a@0", "S:general@0", "V:b@1", "S:nested@1", "V:d@2"), rows);
    }

    @Test
    public void collapsedSectionsKeepTheirHeader(){
        Section root = sample();
        Section general = root.children.get(0);
        List<String> rows = describe(flatten(root, new RowFlattener.Options<Section,Value>().collapsed(Set.of(general))));
        assertEquals(List.of("V:a@0", "S:general@0"), rows);
    }

    @Test
    public void emptySectionsAreLeftOut(){
        Section root = new Section("root");
        root.value("a");
        root.child("empty");
        Section onlyAdvanced = root.child("onlyAdvanced");
        onlyAdvanced.value("x").advanced();
        assertEquals(List.of("V:a@0"), describe(flatten(root, new RowFlattener.Options<>())));
    }

    @Test
    public void searchShowsOnlyHitsWithSectionsOpen(){
        Section root = sample();
        Section general = root.children.get(0);
        Value d = general.children.get(0).values.get(0);
        List<String> rows = describe(flatten(root, new RowFlattener.Options<Section,Value>()
            .collapsed(Set.of(general))
            .search(Set.of(d), 0)));
        assertEquals(List.of("S:general@0", "S:nested@1", "V:d@2"), rows);
    }

    @Test
    public void searchWithoutHitsIsEmptyWithAdvancedHint(){
        List<String> rows = describe(flatten(sample(), new RowFlattener.Options<Section,Value>().search(Set.of(), 2)));
        assertEquals(List.of("E", "A(2)"), rows);
    }

    @Test
    public void advancedHintOnlyWhileAdvancedIsOff(){
        Section root = sample();
        Value a = root.values.get(0);
        List<String> rows = describe(flatten(root, new RowFlattener.Options<Section,Value>().advanced(true).search(Set.of(a), 2)));
        assertEquals(List.of("V:a@0"), rows);
    }

    @Test
    public void changedOnlyShowsNotDefaultAndStickyValues(){
        Section root = sample();
        Section general = root.children.get(0);
        general.values.get(0).notDefault();
        Value a = root.values.get(0);
        List<String> rows = describe(flatten(root, new RowFlattener.Options<Section,Value>().changedOnly(true, Set.of(a))));
        assertEquals(List.of("V:a@0", "S:general@0", "V:b@1"), rows);
    }

    @Test
    public void changedOnlyWithNothingChangedIsEmpty(){
        assertEquals(List.of("E"), describe(flatten(sample(), new RowFlattener.Options<Section,Value>().changedOnly(true, Set.of()))));
    }

    @Test
    public void inactiveValuesGoToCollapsedGroupAtTheEnd(){
        Section root = new Section("root");
        root.value("a").inactive();
        root.value("b");
        Section child = root.child("child");
        child.value("c");
        List<String> rows = describe(flatten(root, new RowFlattener.Options<>()));
        assertEquals(List.of("V:b@0", "S:child@0", "V:c@1", "N:root(1)"), rows);

        rows = describe(flatten(root, new RowFlattener.Options<Section,Value>().notAvailableExpanded(Set.of(root))));
        assertEquals(List.of("V:b@0", "S:child@0", "V:c@1", "N:root(1)", "V:a@1"), rows);
    }

    @Test
    public void searchOpensNotAvailableGroup(){
        Section root = new Section("root");
        Value a = root.value("a").inactive();
        root.value("b");
        assertEquals(List.of("N:root(1)", "V:a@1"), describe(flatten(root, new RowFlattener.Options<Section,Value>().search(Set.of(a), 0))));
    }

    private static Section tableSample(){
        Section root = new Section("root");
        Section ores = root.child("ores");
        ores.table = true;
        ores.value("enabled");
        for(String name : List.of("iron", "gold")){
            Section row = ores.child(name);
            row.value("size");
            row.value("count");
        }
        return root;
    }

    @Test
    public void tablesShowWhenWideEnough(){
        int width = RowFlattener.TABLE_NAME_WIDTH + 2 * RowFlattener.TABLE_COLUMN_WIDTH;
        List<String> rows = describe(flatten(tableSample(), new RowFlattener.Options<Section,Value>().layout(true, width)));
        assertEquals(List.of("S:ores@0", "V:enabled@1", "T:ores"), rows);
    }

    @Test
    public void tablesFallBackToRowsWhenNarrow(){
        int width = RowFlattener.TABLE_NAME_WIDTH + 2 * RowFlattener.TABLE_COLUMN_WIDTH - 1;
        List<String> expected = List.of("S:ores@0", "V:enabled@1", "S:iron@1", "V:size@2", "V:count@2", "S:gold@1", "V:size@2", "V:count@2");
        assertEquals(expected, describe(flatten(tableSample(), new RowFlattener.Options<Section,Value>().layout(true, width))));
        assertEquals(expected, describe(flatten(tableSample(), new RowFlattener.Options<Section,Value>().layout(false, 1000))));
    }

    @Test
    public void tablesFallBackToRowsWhileFiltering(){
        Section root = tableSample();
        Value size = root.children.get(0).children.get(0).values.get(0);
        List<String> rows = describe(flatten(root, new RowFlattener.Options<Section,Value>().layout(true, 1000).search(Set.of(size), 0)));
        assertEquals(List.of("S:ores@0", "S:iron@1", "V:size@2"), rows);
    }

    @Test
    public void tableColumnsAndRows(){
        Section root = tableSample();
        Section ores = root.children.get(0);
        ores.children.get(1).value("extra").advanced();
        assertEquals(List.of("size", "count"), RowFlattener.tableColumns(TREE, ores, false));
        assertEquals(List.of("size", "count", "extra"), RowFlattener.tableColumns(TREE, ores, true));
        assertEquals(2, RowFlattener.tableRows(TREE, ores, false).size());
        assertTrue(RowFlattener.showsAsTable(TREE, ores, new RowFlattener.Options<Section,Value>().layout(true, 1000)));
        assertFalse(RowFlattener.showsAsTable(TREE, ores, new RowFlattener.Options<Section,Value>().layout(true, 1000).changedOnly(true, Set.of())));
    }

    @Test
    public void tablesFallBackToRowsWhenTheirEditorsDontFit(){
        Section root = tableSample();
        Section ores = root.children.get(0);
        RowFlattener.Options<Section,Value> options = new RowFlattener.Options<Section,Value>().layout(true, 400);
        assertTrue(RowFlattener.showsAsTable(TREE, ores, options.tableWidth((section, depth) -> 400)));
        assertFalse(RowFlattener.showsAsTable(TREE, ores, options.tableWidth((section, depth) -> 401)));
    }

    @Test
    public void countsTheValuesOfASection(){
        assertEquals(3, RowFlattener.countValues(TREE, sample(), false));
        assertEquals(5, RowFlattener.countValues(TREE, sample(), true));
    }

    @Test
    public void serverOnlyGroupComesLastAndCollapsed(){
        Section root = new Section("root");
        root.value("a");
        Value s1 = new Value("s1"), s2 = new Value("s2");
        List<String> rows = describe(RowFlattener.flatten(TREE, root, List.of(s1, s2), new RowFlattener.Options<>()));
        assertEquals(List.of("V:a@0", "O(2)"), rows);

        rows = describe(RowFlattener.flatten(TREE, root, List.of(s1, s2), new RowFlattener.Options<Section,Value>().serverOnlyExpanded(true)));
        assertEquals(List.of("V:a@0", "O(2)", "o:s1", "o:s2"), rows);

        rows = describe(RowFlattener.flatten(TREE, root, List.of(s1, s2), new RowFlattener.Options<Section,Value>().search(Set.of(s2), 0)));
        assertEquals(List.of("O(1)", "o:s2"), rows);

        rows = describe(RowFlattener.flatten(TREE, root, List.of(s1, s2), new RowFlattener.Options<Section,Value>().changedOnly(true, Set.of())));
        assertEquals(List.of("E"), rows);
    }

    @Test
    public void kindNamesAreLowercase(){
        assertEquals("not_available", Kind.NOT_AVAILABLE.getName());
    }
}
