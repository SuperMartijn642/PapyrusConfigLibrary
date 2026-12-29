package com.supermartijn642.papyrus.core.screen.editor;

/**
 * The built-in editors, by the kind of value they edit.
 */
public enum EditorKind {
    OWN("own"),
    TOGGLE("toggle"),
    NUMBER("number"),
    TEXT("text"),
    ENUM_CYCLE("enum_cycle"),
    ENUM_PICKER("enum_picker"),
    COLOUR("colour"),
    REGISTRY("registry"),
    TAG("tag"),
    FILTER("filter"),
    LIST("list"),
    COMPOUND("compound"),
    INT_RANGE("int_range"),
    DOUBLE_RANGE("double_range"),
    INT_RANGE_WITH_DEFAULT("int_range_with_default"),
    SIZE("size");

    private final String name;

    EditorKind(String name){
        this.name = name;
    }

    public String getName(){
        return this.name;
    }
}
