package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.model.EditSession;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

/**
 * Gives {@link Theme} the player's colours. While Papyrus's own config is open the colours follow the edits, before
 * they're saved.
 */
final class ThemeColours {

    private ThemeColours(){
    }

    /**
     * @param session the open config, or null outside one
     */
    static void update(EditSession session){
        int accent, background;
        boolean colourful;
        try{
            accent = get(session, PapyrusConfig.ACCENT_COLOUR);
            background = get(session, PapyrusConfig.BACKGROUND_COLOUR);
            colourful = get(session, PapyrusConfig.COLOURED_ICONS);
        }catch(RuntimeException e){
            // The config hasn't loaded
            Theme.reset();
            return;
        }
        Theme.apply(accent, background, colourful);
    }

    private static <T> T get(EditSession session, ConfigValue<T> value){
        if(session != null && value instanceof ValueImpl<T,?> impl){
            ValueEdit<T> edit = session.getEdit(impl);
            if(edit != null)
                return edit.getValue();
        }
        return value.get();
    }
}
