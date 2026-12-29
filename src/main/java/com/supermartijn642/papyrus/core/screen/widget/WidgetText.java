package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;

/**
 * The texts the widgets say themselves: states and narrator hints.
 */
public final class WidgetText {

    public static final Message ON = Message.translatable("papyrus.widget.on", "On");
    public static final Message OFF = Message.translatable("papyrus.widget.off", "Off");
    public static final Message NO_RESULTS = Message.translatable("papyrus.widget.no_results", "No results");
    public static final Message EMPTY = Message.translatable("papyrus.widget.empty", "Empty");

    public static final Message USAGE_BUTTON = Message.translatable("papyrus.widget.usage.button", "Press Enter to activate");
    public static final Message USAGE_TOGGLE = Message.translatable("papyrus.widget.usage.toggle", "Press Enter to switch");
    public static final Message USAGE_CHECKBOX = Message.translatable("papyrus.widget.usage.checkbox", "Press Space to check or uncheck");
    public static final Message USAGE_CYCLE = Message.translatable("papyrus.widget.usage.cycle",
        "Press Enter to show all options, or use Left and Right to change the option");
    public static final Message USAGE_SLIDER = Message.translatable("papyrus.widget.usage.slider",
        "Use Left and Right to change the value, Page Up and Page Down for larger steps");
    public static final Message USAGE_SEGMENTED = Message.translatable("papyrus.widget.usage.segmented",
        "Use Left and Right to change the option");
    public static final Message USAGE_TABS =Message.translatable("papyrus.widget.usage.tabs", "Use Left and Right to switch tabs");
    public static final Message USAGE_TEXT = Message.translatable("papyrus.widget.usage.text", "Type to edit the text");
    public static final Message USAGE_LIST = Message.translatable("papyrus.widget.usage.list", "Use Up and Down to move and Enter to pick");

    private WidgetText(){
    }

    public static Message disabled(Message name){
        return Message.translatable("papyrus.widget.disabled", "%s, disabled", name);
    }

    public static Message invalid(Message name){
        return Message.translatable("papyrus.widget.invalid", "%s, invalid", name);
    }

    public static Message checked(Message name, boolean checked){
        return checked ? Message.translatable("papyrus.widget.checked", "%s, checked", name)
            : Message.translatable("papyrus.widget.unchecked", "%s, not checked", name);
    }

    public static Message tabPosition(int index, int count){
        return Message.translatable("papyrus.widget.tab_position", "Tab %s of %s", index, count);
    }

    public static Message listPosition(int index, int count){
        return Message.translatable("papyrus.widget.list_position", "%s of %s", index, count);
    }

    public static Message value(Message name, Message value){
        return Message.translatable("papyrus.widget.value", "%s, %s", name, value);
    }
}
