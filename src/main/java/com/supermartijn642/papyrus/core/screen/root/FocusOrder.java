package com.supermartijn642.papyrus.core.screen.root;

import com.supermartijn642.papyrus.api.screen.Widget;

import java.util.List;

/**
 * A widget the keyboard goes through in another order than its children are drawn in.
 */
public interface FocusOrder {

    /**
     * The widget's children in the order Tab and the arrow keys go through them.
     */
    List<? extends Widget> getFocusChildren();

    /**
     * Moves widgets around in the Tab order of the whole layer. Only asked of the layer itself.
     */
    default void arrangeFocus(List<Widget> order){
    }
}
