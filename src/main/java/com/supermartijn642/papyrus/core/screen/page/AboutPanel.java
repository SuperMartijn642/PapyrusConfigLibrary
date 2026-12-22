package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.widget.Button;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The About panel from the header's info button: the mod's name and version, the Papyrus version, the mod's config
 * files with a button that opens the config folder, the keyboard shortcuts and a link to the documentation.
 */
public final class AboutPanel {

    static final String DOCUMENTATION_URL = "https://github.com/SuperMartijn642/SuperMartijn642sConfigLib";

    private AboutPanel(){
    }

    /**
     * The shortcuts the config screen knows, for the About panel.
     */
    static List<Message> shortcuts(){
        return List.of(
            PageDialogs.text("shortcut.search", "Ctrl+F: search"),
            PageDialogs.text("shortcut.undo", "Ctrl+Z: undo"),
            PageDialogs.text("shortcut.redo", "Ctrl+Y or Ctrl+Shift+Z: redo"),
            PageDialogs.text("shortcut.save", "Ctrl+S: save"),
            PageDialogs.text("shortcut.scroll", "Page Up, Page Down, Home, End: scroll the list"),
            PageDialogs.text("shortcut.tab", "Ctrl+Tab: next tab"),
            PageDialogs.text("shortcut.close", "Escape: clear the search, else close")
        );
    }

    /**
     * The config files of the mod, as shown to the player.
     */
    static List<String> configFiles(String modid){
        Set<String> files = new LinkedHashSet<>();
        try{
            for(ConfigImpl config : ConfigManager.getConfigs()){
                if(config.getModid().equals(modid) && config.getFile() != null)
                    files.add(RowText.displayPath(config.getFile().getPath()));
            }
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.error("Failed to list the config files of mod '" + modid + "'!", e);
        }
        return new ArrayList<>(files);
    }

    public static void open(ScreenContext context, ScreenPlatform platform, String modid, String modName){
        ContainerWidget body = new ContainerWidget(Layouts.column(Theme.PADDING + Theme.GAP));
        ContainerWidget versions = section(body);
        String version = platform.getModVersion(modid);
        if(version != null)
            versions.add(new Label(PageDialogs.text("about.version", "Version %s", version)).colour(Theme.TEXT_MUTED));
        versions.add(new Label(PageDialogs.text("about.papyrus", "Papyrus %s", platform.getPapyrusVersion())).colour(Theme.TEXT_MUTED));

        List<String> files = configFiles(modid);
        if(!files.isEmpty()){
            ContainerWidget section = section(body);
            section.add(new Label(PageDialogs.text("about.files", "Config files")));
            for(String file : files)
                section.add(new Label(Message.literal(file)).colour(Theme.TEXT_MUTED).wrap());
        }

        ContainerWidget keys = section(body);
        keys.add(new Label(PageDialogs.text("about.shortcuts", "Shortcuts")));
        for(Message shortcut : shortcuts())
            keys.add(new Label(shortcut).colour(Theme.TEXT_MUTED).wrap());

        ContainerWidget links = body.add(new ContainerWidget(Layouts.row(Theme.GAP)));
        links.add(new Button(PageDialogs.text("about.open_folder", "Open config folder"), () -> {
            Path folder = ConfigManager.getConfigDirectory();
            platform.openFolder(folder);
        }));
        links.add(new Button(PageDialogs.text("about.documentation", "Documentation"), () -> platform.openLink(DOCUMENTATION_URL)));

        PageDialogs.open(context, Message.literal(modName), body, List.of(new PageDialogs.Action(PageDialogs.text("close", "Close"), null)), 0, null);
    }

    private static ContainerWidget section(ContainerWidget body){
        return body.add(new ContainerWidget(Layouts.column(Theme.GAP)));
    }
}
