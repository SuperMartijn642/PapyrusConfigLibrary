package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Widget;

import java.util.List;

/**
 * A widget that knows what the widgets inside it belong to, such as a table with the row and column of its cells. The
 * screen asks it to complete their tooltips and narration.
 */
public interface ChildDescriber {

    /**
     * The tooltip for a widget inside this one.
     *
     * @param lines the widget's own tooltip
     */
    List<Message> describeTooltip(Widget child, List<Message> lines);

    /**
     * What the narrator says before a widget inside this one, or null.
     */
    Message describeNarration(Widget child);
}
