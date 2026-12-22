package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.api.Message;

/**
 * What the game's narrator reads for the focused or hovered widget. A value row narrates its name, value and state as
 * the title ("Radius, 2, not the default"), its description as a hint and how to change it as usage.
 */
public interface Narration {

    void title(Message message);

    /**
     * Where the widget is, such as "Tab 2 of 3".
     */
    void position(Message message);

    void hint(Message message);

    void usage(Message message);
}
