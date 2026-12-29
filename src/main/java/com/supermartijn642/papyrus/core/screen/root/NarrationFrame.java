package com.supermartijn642.papyrus.core.screen.root;

import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Widget;

/**
 * A widget that tells the narrator more about the widgets inside it than they know themselves. The closest one around the
 * narrated widget is asked.
 */
public interface NarrationFrame {

    /**
     * Narrates a widget inside this one.
     */
    void narrate(Widget widget, Narration narration);
}
