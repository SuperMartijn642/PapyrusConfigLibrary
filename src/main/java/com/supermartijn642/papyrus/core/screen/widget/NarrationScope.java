package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Widget;

/**
 * A widget which holds the controls of something with a name, such as a setting. The narrator says that name before what
 * it says about a widget inside, so a player hears "Show label, On" rather than just "On".
 */
public interface NarrationScope {

    /**
     * @param child the child on the way to the narrated widget
     * @return the name of what the child belongs to, or null when there is nothing to add
     */
    Message getNarrationName(Widget child);
}
