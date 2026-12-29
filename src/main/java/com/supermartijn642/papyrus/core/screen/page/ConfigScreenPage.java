package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.Editors;
import com.supermartijn642.papyrus.api.screen.editor.ValueEditor;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.FileLayer;
import com.supermartijn642.papyrus.core.remote.RemoteClient;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Response;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.ScreenSettingsImpl;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.editor.BuiltinEditors;
import com.supermartijn642.papyrus.core.screen.editor.MultiLineField;
import com.supermartijn642.papyrus.core.screen.model.ConfigTab;
import com.supermartijn642.papyrus.core.screen.model.EditSession;
import com.supermartijn642.papyrus.core.screen.model.RemoteProblem;
import com.supermartijn642.papyrus.core.screen.model.RemoteValues;
import com.supermartijn642.papyrus.core.screen.model.SaveResult;
import com.supermartijn642.papyrus.core.screen.model.SearchIndex;
import com.supermartijn642.papyrus.core.screen.model.SearchResult;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.preview.CaptionedPreview;
import com.supermartijn642.papyrus.core.screen.root.FocusManager;
import com.supermartijn642.papyrus.core.screen.root.FocusOrder;
import com.supermartijn642.papyrus.core.screen.root.NarrationFrame;
import com.supermartijn642.papyrus.core.screen.root.NarrationRecord;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import com.supermartijn642.papyrus.core.screen.widget.Dialog;
import com.supermartijn642.papyrus.core.screen.widget.IconButton;
import com.supermartijn642.papyrus.core.screen.widget.ScrollPanel;
import com.supermartijn642.papyrus.core.screen.widget.ScrollState;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.TabBar;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.WidgetText;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * A mod's config screen: one floating window with the mod's name, tabs and sections in a sidebar, search and filters above
 * the value rows, a details pane beside them and a save bar over them, over one {@link EditSession}. The base widget of its
 * {@link ScreenRoot}; its close handler asks about unsaved changes.
 */
public class ConfigScreenPage extends WidgetBase implements FocusOrder, NarrationFrame {

    private static final int SEARCH_WIDTH = 150;
    private static final int TOOL_GAP = 2;
    /**
     * Spare room after the last row, so the save bar never covers it.
     */
    private static final int LIST_END = 34;
    /**
     * Above the server-only group, which gets a card of its own.
     */
    private static final int SERVER_ONLY_SPACE = 6;
    /**
     * How long the rows under a header take to slide open or shut.
     */
    private static final int FOLD_MILLIS = 220;
    /**
     * How far below the top of the list a section's header counts as the section in view.
     */
    private static final int IN_VIEW_OFFSET = 30;
    /**
     * A mouse position no widget contains, for rows under the save bar.
     */
    private static final int OUTSIDE = -100000;
    /**
     * The height of a section's preview in the list, and in lists too low for that.
     */
    private static final int PREVIEW_HEIGHT = 88, LOW_PREVIEW_HEIGHT = 62, LOW_LIST_HEIGHT = 200;

    private final EditSession session;
    private final ScreenPlatform platform;
    private final SessionTree tree;
    private final EntryIcons icons;
    private final SearchIndex searchIndex;
    private final List<ConfigTab> tabs;
    private final String modName;
    private ScreenRoot root;

    // State
    private ConfigTab tab;
    private String query = "";
    private boolean advanced, changedOnly, serverOnlyExpanded;
    private final Set<ValueEdit<?>> sticky = new HashSet<>(), searchSticky = new HashSet<>();
    private final Set<SectionNode> collapsed = new HashSet<>(), notAvailableExpanded = new HashSet<>();
    /**
     * The headers whose rows are sliding open or shut.
     */
    private final Map<Widget,AnimatedValue> folds = new HashMap<>();
    private final Set<Object> withoutPreview = new HashSet<>();
    /**
     * Whether the list shows the previews of sections, in windows without the details panel.
     */
    private boolean previewsShown = true;
    private List<SectionNode> previewSections = List.of();
    /**
     * The value the details panel shows: the last one pointed at or focused in this tab.
     */
    private ValueEdit<?> selected;
    /**
     * False while a search or filter hides the selected value.
     */
    private boolean selectedShown = true;
    /**
     * Whether the mouse was used after the last move of the keyboard focus.
     */
    private boolean pointerActive;
    private int lastMouseX = OUTSIDE, lastMouseY = OUTSIDE;
    private SectionNode sectionInView;
    /**
     * The section whose header the keyboard went to, until a value is selected or the list is scrolled.
     */
    private SectionNode focusedSection;
    /**
     * The section last jumped to, highlighted until the scroll there ends.
     */
    private SectionNode jumpTarget;
    private double jumpPosition;
    private Dialog unsavedPrompt;
    private Widget lastFocus;
    // Where Escape goes back to from a preview
    private Widget focusBeforePreview;
    private boolean dirty = true, indexStale = true, saving, rowsEntering = true;
    /**
     * Whether to close once the running save is done.
     */
    private boolean closeAfterSave;
    /**
     * The server's values, which wait for a dialog or popup to close before a new page shows them.
     */
    private RemoteValues arrivedValues;
    private PageGeometry geometry;
    private final AnimatedValue scrollLine = new AnimatedValue(0, Theme.HOVER_MILLIS, true);

    // Widgets
    private final ContainerWidget frame;
    private final HeaderBar header;
    private final TabBar<ConfigTab> tabBar;
    private final ContainerWidget toolbar;
    private final IconButton menuButton;
    private final TextField searchField;
    private final IconButton changedToggle, advancedToggle, closeButton;
    private final OutlinePane outline;
    private final ValueList listContent;
    private final ScrollPanel listPanel;
    private final Gap serverOnlySpace = new Gap(SERVER_ONLY_SPACE), listEnd = new Gap(LIST_END);
    private final DetailsPane details;
    private final SaveBar saveBar;
    private final ContainerWidget tools;
    private final IconButton undoButton, redoButton, resetTabButton, defaultsButton;
    private final Toast toast;

    // Rows, kept while the screen is open so editors keep their state
    private List<PageRow<SectionNode,ValueEdit<?>>> rows = List.of();
    private final Map<ValueEdit<?>,ValueRow> valueRows = new HashMap<>();
    private final Map<SectionNode,ListRows.SectionHeader> sectionHeaders = new HashMap<>();
    private final Map<SectionNode,TableRow> tableRows = new HashMap<>();
    private final Map<SectionNode,Integer> tableWidths = new HashMap<>();
    private final Map<SectionNode,Integer> fullTableWidths = new HashMap<>();
    private final Map<SectionNode,ListPreview> listPreviews = new HashMap<>();
    private final Map<SectionNode,ListRows.GroupHeader> notAvailableHeaders = new HashMap<>();
    private final Map<ValueEdit<?>,ListRows.ServerOnlyValue> serverOnlyRows = new HashMap<>();
    private ListRows.GroupHeader serverOnlyHeader;
    private final Map<ConfigTab,ListRows.OtherTab> otherTabRows = new HashMap<>();
    private List<ListRows.OtherTabLine<ConfigTab>> otherTabLines = List.of();
    private final ListRows.TabNote remoteNote = ListRows.remoteNote(), allWorldsNote = ListRows.allWorldsNote();
    private final Map<ValueEdit<?>,List<ValueEditor<?>>> editors = new HashMap<>();
    // The defaults that the editors of the open world's values were last shown with
    private final Map<ValueEdit<?>,Object> followedDefaults = new HashMap<>();

    public ConfigScreenPage(EditSession session){
        this.session = Objects.requireNonNull(session);
        this.platform = session.getPlatform();
        this.tree = new SessionTree();
        this.icons = new EntryIcons(session);
        this.searchIndex = new SearchIndex(session, message -> this.platform.getText().translate(message));
        this.tabs = List.copyOf(session.getTabs());
        this.tab = this.tabs.isEmpty() ? ConfigTab.CLIENT : this.tabs.get(0);
        this.modName = this.platform.getModName(session.getModid());

        this.header = new HeaderBar(this, this.modName);
        this.tabBar = new TabBar<>(this.tabs.isEmpty() ? List.of(this.tab) : this.tabs, this::getTabName, this::selectTab);
        this.tabBar.setVisible(this.tabs.size() > 1);

        this.menuButton = new IconButton(Theme.ICON_MENU, PageDialogs.text("sections", "Sections"), this::openSectionsDialog);
        this.menuButton.setVisible(false);
        this.searchField = new TextField(PageDialogs.text("search", "Search")).responder(this::onQueryChanged);
        this.searchField.icon(Theme.ICON_SEARCH);
        this.searchField.clearable();
        this.changedToggle = new IconButton(Theme.ICON_FILTER, PageDialogs.text("changed_only", "Changed only"),
            () -> this.setChangedOnly(!this.changedOnly));
        this.updateChangedTooltip();
        this.changedToggle.tint(Theme.BLUE).setActive(false);
        this.advancedToggle = new IconButton(Theme.ICON_ADVANCED, PageDialogs.text("advanced", "Advanced"),
            () -> this.setAdvanced(!this.advanced));
        this.advancedToggle.tint(Theme.VIOLET);
        this.updateAdvancedToggle();
        this.closeButton = new IconButton(Theme.ICON_CLOSE, PageDialogs.text("close", "Close"), this::requestClose).spinOnHover();
        this.toolbar = new ContainerWidget(new ToolbarLayout());
        this.toolbar.add(this.menuButton);
        this.toolbar.add(this.searchField);
        this.toolbar.add(this.changedToggle);
        this.toolbar.add(this.advancedToggle);
        this.toolbar.add(this.closeButton);
        this.toolbar.setArrowNavigation(ArrowNavigation.HORIZONTAL);

        this.outline = new OutlinePane(this, null);
        this.listContent = new ValueList(this::getFold);
        this.listPanel = new ScrollPanel(this.listContent);
        this.listPanel.setTopCover(this.listContent::getCovered);
        this.details = new DetailsPane(this, null);
        this.saveBar = new SaveBar(this::discard, () -> this.save(false));
        this.toast = new Toast();

        this.undoButton = new IconButton(Theme.ICON_UNDO, PageDialogs.text("undo", "Undo (Ctrl+Z)"), this::undo).tint(Theme.CYAN);
        this.redoButton = new IconButton(Theme.ICON_REDO, PageDialogs.text("redo", "Redo (Ctrl+Y)"), this::redo).tint(Theme.CYAN);
        this.resetTabButton = new IconButton(Theme.ICON_RESET_ALL, PageDialogs.text("reset_tab", "Reset tab"), this::confirmResetTab)
            .tint(Theme.CORAL);
        this.defaultsButton = new IconButton(Theme.ICON_WORLD, PageDialogs.text("defaults", "Use as defaults for all worlds"), this::openDefaultsDialog)
            .tint(Theme.GREEN);
        this.tools = new ContainerWidget(new ToolsLayout());
        this.tools.add(this.undoButton);
        this.tools.add(this.redoButton);
        this.tools.add(this.resetTabButton);
        if(session.isSavedPerWorld() && session.hasWorldValues())
            this.tools.add(this.defaultsButton);
        this.tools.add(new IconButton(Theme.PAPYRUS_ICON, PageDialogs.text("about", "About"), this::openAbout));
        this.tools.setArrowNavigation(ArrowNavigation.HORIZONTAL);

        this.frame = new ContainerWidget(new FrameLayout()){
            @Override
            public void render(DrawContext context, int mouseX, int mouseY){
                // Rows under the save bar aren't pointed at
                boolean covered = ConfigScreenPage.this.saveBar.isWanted() && ConfigScreenPage.this.saveBar.getBounds().contains(mouseX, mouseY);
                for(Widget child : this.getChildren()){
                    boolean hidden = covered && child == ConfigScreenPage.this.listPanel;
                    if(child.isVisible())
                        child.render(context, hidden ? OUTSIDE : mouseX, hidden ? OUTSIDE : mouseY);
                }
            }
        };
        // The order is the focus order, and later parts are drawn over earlier ones
        this.frame.add(this.header);
        this.frame.add(this.tabBar);
        this.frame.add(this.toolbar);
        this.frame.add(this.outline);
        this.frame.add(this.listPanel);
        this.frame.add(this.details);
        this.frame.add(this.saveBar);
        this.frame.add(this.tools);
        this.frame.add(this.toast);

        this.session.addListener(this::markDirty);
        this.session.setUpdater(this::runEdit);
    }

    /**
     * A screen for the mod with a new edit session for the platform's world state. On another server it starts with what
     * the client knows, and asks for the server's values; those come in once the server says the player may edit them.
     */
    public static ScreenRoot createRoot(String modid, ScreenPlatform platform){
        EditSession session = EditSession.create(modid, platform.getWorldState(), platform);
        ConfigScreenPage page = new ConfigScreenPage(session);
        ScreenRoot root = new ScreenRoot(platform, PageDialogs.text("title", "%s Config", page.modName), page);
        page.root = root;
        root.setCloseHandler(page::onCloseRequested);
        if(session.getWorldState() == WorldState.REMOTE)
            page.fetchRemoteValues();
        return root;
    }

    private void fetchRemoteValues(){
        CompletableFuture<Response> future = RemoteClient.fetch(this.session.getModid());
        if(future == null)
            return;
        future.thenAccept(response -> {
            if(response.status() == Status.OK)
                this.arrivedValues = RemoteValues.of(this.session.getModid(), response);
        });
    }

    /**
     * Puts a page with the server's values in the place of this one, looking the same otherwise.
     */
    private void showRemoteValues(RemoteValues values){
        EditSession session = EditSession.create(this.session.getModid(), this.session.getWorldState(), this.platform, values);
        session.copyChanges(this.session);
        ConfigScreenPage page = new ConfigScreenPage(session);
        page.root = this.root;
        page.copyView(this);
        boolean searching = this.searchField.isFocused();
        this.root.setBase(page);
        this.root.setCloseHandler(page::onCloseRequested);
        if(searching)
            this.root.setFocus(page.searchField);
        page.listPanel.getScroll().jumpTo(this.listPanel.getScroll().getTarget());
        page.toast.continueFrom(this.toast);
    }

    private void copyView(ConfigScreenPage other){
        if(this.tabs.contains(other.tab)){
            this.tab = other.tab;
            this.tabBar.setSelected(other.tab);
            this.updateChangedTooltip();
        }
        this.query = other.query;
        this.searchField.setText(other.searchField.getText());
        this.advanced = other.advanced;
        this.changedOnly = other.changedOnly;
        this.changedToggle.setActive(other.changedOnly);
        this.previewsShown = other.previewsShown;
        this.serverOnlyExpanded = other.serverOnlyExpanded;
        this.selected = other.selected == null ? null : this.session.getEdit(other.selected.getConfigValue());
        this.pointerActive = other.pointerActive;
        this.lastMouseX = other.lastMouseX;
        this.lastMouseY = other.lastMouseY;
        this.rowsEntering = other.rowsEntering;
        for(ConfigTab tab : this.tabs)
            this.copySections(other, other.session.getRoot(tab), this.session.getRoot(tab));
    }

    private void copySections(ConfigScreenPage other, SectionNode from, SectionNode to){
        if(other.collapsed.contains(from))
            this.collapsed.add(to);
        if(other.notAvailableExpanded.contains(from))
            this.notAvailableExpanded.add(to);
        for(SectionNode fromChild : from.getChildren()){
            for(SectionNode toChild : to.getChildren()){
                // A config's section has no category
                if(fromChild.getCategory() == toChild.getCategory()
                    && (fromChild.getCategory() != null || fromChild.getName().getText().equals(toChild.getName().getText())))
                    this.copySections(other, fromChild, toChild);
            }
        }
    }

    public EditSession getSession(){
        return this.session;
    }

    /**
     * The second tab has the values of the open world, of the server the player is on, or with neither those that all
     * worlds start from.
     */
    private Message getTabName(ConfigTab tab){
        if(tab == ConfigTab.CLIENT)
            return PageDialogs.text("tab.client", "Client");
        return switch(this.session.getWorldState()){
            case NONE -> PageDialogs.text("tab.all_worlds", "All worlds");
            case SINGLEPLAYER -> PageDialogs.text("tab.world", "World");
            case REMOTE -> PageDialogs.text("tab.server", "Server");
        };
    }

    // For the rows and panes

    ConfigTab getTab(){
        return this.tab;
    }

    SessionTree getTree(){
        return this.tree;
    }

    EntryIcons getIcons(){
        return this.icons;
    }

    TextMetrics getTextMetrics(){
        return this.platform.getText();
    }

    Message getInactiveReason(ValueEdit<?> edit){
        return this.tree.getInactiveReason(edit);
    }

    ValueEdit<?> getSelected(){
        return this.selectedShown ? this.selected : null;
    }

    void select(ValueEdit<?> edit){
        this.selected = edit;
        this.selectedShown = true;
        this.focusedSection = null;
    }

    /**
     * Selects a value under the mouse, unless the mouse rests there while the keyboard moves through the list, or the
     * keyboard is in the preview the details pane shows.
     */
    void selectHovered(ValueEdit<?> edit){
        if(this.pointerActive && !this.details.hasPreviewFocus())
            this.select(edit);
    }

    /**
     * The section the details pane is about while no value is selected: the one whose header the keyboard went to, else
     * the one in view.
     */
    SectionNode getPanelSection(){
        return this.focusedSection != null ? this.focusedSection : this.sectionInView;
    }

    String getModName(){
        return this.modName;
    }

    SectionNode getTabRoot(){
        return this.session.getRoot(this.tab);
    }

    Message getTabName(){
        return this.getTabName(this.tab);
    }

    boolean hasDetailsPane(){
        return this.geometry != null && this.geometry.mode().hasPanel();
    }

    SectionNode getSectionInView(){
        return this.sectionInView;
    }

    private boolean isSearching(){
        return !this.query.isBlank();
    }

    boolean isCollapsed(SectionNode section){
        return this.collapsed.contains(section) && !this.isSearching();
    }

    // Editors and edits

    ValueEditor<?> createEditor(ValueEdit<?> edit){
        return this.createEditor(edit, false);
    }

    /**
     * @param compact whether there's only room for a small editor, as in the cells of a table
     */
    ValueEditor<?> createEditor(ValueEdit<?> edit, boolean compact){
        ValueEditor<?> editor = createTypedEditor(edit, compact);
        this.editors.computeIfAbsent(edit, e -> new ArrayList<>()).add(editor);
        if(edit.isWorld())
            this.followedDefaults.put(edit, edit.getDefault());
        return editor;
    }

    /**
     * Forgets an editor made by {@link #createEditor(ValueEdit)} that left the page.
     */
    void releaseEditor(ValueEdit<?> edit, ValueEditor<?> editor){
        List<ValueEditor<?>> list = this.editors.get(edit);
        if(list != null){
            list.remove(editor);
            if(list.isEmpty())
                this.editors.remove(edit);
        }
    }

    private static <T> ValueEditor<T> createTypedEditor(ValueEdit<T> edit, boolean compact){
        try{
            return compact ? BuiltinEditors.cellFactoryFor(edit.getType()).create(edit) : BuiltinEditors.create(edit);
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.error("Failed to create the editor of value '" + edit.getConfigValue().getPath() + "' of mod '" + edit.getConfigValue().getModid() + "', using a text field instead!", e);
            return Editors.<T>text().create(edit);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void showValue(ValueEditor<?> editor, ValueEdit<T> edit){
        try{
            ((ValueEditor<T>)editor).showValue(edit.getValue());
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.error("Failed to show the value of '" + edit.getConfigValue().getPath() + "' of mod '" + edit.getConfigValue().getModid() + "' in its editor!", e);
        }
    }

    /**
     * Runs an edit that doesn't come from an editor (undo, redo, resets) and shows the changed values in their editors.
     */
    private void runEdit(Runnable action){
        Map<ValueEdit<?>,Object> values = new HashMap<>();
        Map<ValueEdit<?>,String> invalidTexts = new HashMap<>();
        for(ValueEdit<?> edit : this.editors.keySet()){
            values.put(edit, edit.getValue());
            invalidTexts.put(edit, edit.getInvalidText());
        }
        action.run();
        for(Map.Entry<ValueEdit<?>,List<ValueEditor<?>>> entry : this.editors.entrySet()){
            ValueEdit<?> edit = entry.getKey();
            if(Objects.equals(values.get(edit), edit.getValue()) && Objects.equals(invalidTexts.get(edit), edit.getInvalidText()))
                continue;
            for(ValueEditor<?> editor : entry.getValue())
                showValue(editor, edit);
        }
        this.markDirty();
    }

    /**
     * Shows a default for all worlds that changed, which can also be by another player, in the editors of the values that
     * follow it.
     */
    private void showFollowedDefaults(){
        for(Map.Entry<ValueEdit<?>,Object> entry : this.followedDefaults.entrySet()){
            ValueEdit<?> edit = entry.getKey();
            Object current = edit.getDefault();
            // Text that is being typed stays
            if(edit.isSetForWorld() || edit.getInvalidText() != null || Objects.equals(entry.getValue(), current))
                continue;
            entry.setValue(current);
            for(ValueEditor<?> editor : this.editors.getOrDefault(edit, List.of()))
                showValue(editor, edit);
        }
    }

    private void undo(){
        if(this.session.canUndo())
            this.runEdit(this.session::undo);
    }

    private void redo(){
        if(this.session.canRedo())
            this.runEdit(this.session::redo);
    }

    /**
     * Asks, and then takes every value back to what is saved, as one undo step.
     */
    private void discard(){
        int count = this.session.countChanged();
        if(count == 0 || this.getContext() == null)
            return;
        Message text = count == 1
            ? PageDialogs.text("discard.text_one", "This takes 1 value back to what is saved. Undo brings it back until you close the screen.")
            : PageDialogs.text("discard.text", "This takes %s values back to what is saved. Undo brings them back until you close the screen.", count);
        PageDialogs.open(this.getContext(),
            PageDialogs.text("discard.title", "Discard your changes?"),
            PageDialogs.paragraphs(List.of(text)),
            List.of(
                new PageDialogs.Action(PageDialogs.text("unsaved.keep_editing", "Keep editing"), null),
                new PageDialogs.Action(count == 1
                    ? PageDialogs.text("discard.confirm_one", "Discard 1 change")
                    : PageDialogs.text("discard.confirm", "Discard %s changes", count), () -> this.runEdit(this.session::revertAll))
            ), 0, null);
    }

    void resetValue(ValueEdit<?> edit){
        this.runEdit(edit::resetToDefault);
    }

    void resetSection(SectionNode section){
        this.runEdit(() -> this.session.resetToDefaults(section));
    }

    private static int countResettable(SectionNode section){
        int count = 0;
        for(ValueEdit<?> edit : section.getAllValues()){
            if(edit.isResettable())
                count++;
        }
        return count;
    }

    private void confirmResetTab(){
        SectionNode tabRoot = this.session.getRoot(this.tab);
        int count = countResettable(tabRoot);
        if(count == 0 || this.getContext() == null)
            return;
        PageDialogs.open(this.getContext(),
            PageDialogs.text("reset_tab.title", "Reset %s to defaults?", this.getTabName()),
            PageDialogs.paragraphs(this.describeReset(tabRoot, count)),
            List.of(
                new PageDialogs.Action(PageDialogs.text("cancel", "Cancel"), null),
                new PageDialogs.Action(count == 1
                    ? PageDialogs.text("reset_tab.confirm_one", "Reset 1 value")
                    : PageDialogs.text("reset_tab.confirm", "Reset %s values", count), () -> this.runEdit(() -> this.session.resetToDefaults(tabRoot)))
            ), 1, null);
    }

    private List<Message> describeReset(SectionNode tabRoot, int count){
        List<Message> lines = new ArrayList<>();
        lines.add(count == 1
            ? PageDialogs.text("reset_tab.text_one", "This resets 1 value to its default. Undo brings it back until you close the screen.")
            : PageDialogs.text("reset_tab.text", "This resets %s values to their defaults. Undo brings them back until you close the screen.", count));
        int forAllWorlds = 0;
        for(ValueEdit<?> edit : tabRoot.getAllValues()){
            if(edit.isResettable() && edit.isForAllWorlds())
                forAllWorlds++;
        }
        if(forAllWorlds > 0)
            lines.add(forAllWorlds == 1
                ? PageDialogs.text("reset_tab.all_worlds_one", "1 of them is saved for all worlds, so it also changes in your other worlds.")
                : PageDialogs.text("reset_tab.all_worlds", "%s of them are saved for all worlds, so they also change in your other worlds.", forAllWorlds));
        return lines;
    }

    void openDefaultsDialog(){
        List<ValueEdit<?>> possible = this.session.getPossibleDefaults();
        if(possible.isEmpty() || this.getContext() == null)
            return;
        DefaultsDialog.open(this.getContext(), possible, this.session.getRoot(ConfigTab.SERVER), chosen -> this.runEdit(() -> this.session.useAsDefaults(chosen)));
    }

    // Previews

    /**
     * Whether the value or section turned out to have no preview: it threw, or there is nothing to show.
     */
    boolean isWithoutPreview(Object target){
        return this.withoutPreview.contains(target);
    }

    void setWithoutPreview(Object target){
        this.withoutPreview.add(target);
        this.dirty = true;
    }

    /**
     * Whether the list can show the section's own preview: the details panel shows it otherwise, and a search shows no
     * whole sections.
     */
    boolean canShowPreview(SectionNode section){
        return this.geometry != null && !this.hasDetailsPane() && !this.isSearching() && section.getCategory() != null
            && section.getCategory().getPreview() != null && !this.isWithoutPreview(section.getCategory());
    }

    boolean arePreviewsShown(){
        return this.previewsShown;
    }

    void togglePreviews(){
        this.previewsShown = !this.previewsShown;
        this.dirty = true;
    }

    boolean isNarrow(){
        return this.geometry != null && this.geometry.mode() == PageGeometry.Mode.NARROW;
    }

    // Filters, tabs and sections

    private void markDirty(){
        this.dirty = true;
        this.indexStale = true;
    }

    private void onQueryChanged(String query){
        this.query = query == null ? "" : query;
        this.searchSticky.clear();
        this.listPanel.getScroll().jumpTo(0);
        this.refresh();
    }

    private void setChangedOnly(boolean changedOnly){
        this.changedOnly = changedOnly;
        this.changedToggle.setActive(changedOnly);
        this.sticky.clear();
        this.listPanel.getScroll().jumpTo(0);
        this.refresh();
    }

    private void setAdvanced(boolean advanced){
        this.advanced = advanced;
        this.updateAdvancedToggle();
        // Tables have columns for advanced values only with Advanced on
        for(TableRow table : this.tableRows.values()){
            table.forEachCell(this::releaseEditor);
        }
        this.tableRows.clear();
        this.tableWidths.clear();
        this.fullTableWidths.clear();
        // The rows can be the same while their tables aren't
        this.rows = List.of();
        this.refresh();
    }

    private void showAdvanced(){
        this.setAdvanced(true);
    }

    /**
     * Grays out the button for advanced values where it wouldn't do anything, and says why.
     */
    private void updateAdvancedToggle(){
        boolean available = this.hasAdvanced(this.tab);
        this.advancedToggle.setEnabled(available);
        this.advancedToggle.setActive(available && this.advanced);
        this.advancedToggle.setTooltip(PageDialogs.text("advanced", "Advanced"), available
            ? PageDialogs.text("advanced.tooltip", "Show advanced values")
            : this.tabs.stream().anyMatch(this::hasAdvanced)
            ? PageDialogs.text("advanced.tooltip_none_in_tab", "This tab has no advanced values")
            : PageDialogs.text("advanced.tooltip_none", "This mod has no advanced values"));
    }

    private boolean hasAdvanced(ConfigTab tab){
        return this.countSettings(tab, true) > this.countSettings(tab, false);
    }

    private void updateChangedTooltip(){
        this.changedToggle.setTooltip(PageDialogs.text("changed_only", "Changed only"), this.tab == ConfigTab.SERVER && this.session.hasWorldValues()
            ? PageDialogs.text("changed_only.tooltip_world", "Show only values that are set for this world or differ from their default")
            : PageDialogs.text("changed_only.tooltip", "Show only values that differ from their default"));
    }

    private void selectTab(ConfigTab tab){
        if(tab == this.tab)
            return;
        // The pane keeps showing a preview the keyboard is in, which the next tab shouldn't
        if(this.getContext() != null && this.details.hasPreviewFocus())
            this.getContext().setFocus(null);
        this.tab = tab;
        this.updateChangedTooltip();
        this.sticky.clear();
        this.searchSticky.clear();
        this.selected = null;
        this.focusedSection = null;
        this.jumpTarget = null;
        this.rowsEntering = true;
        this.listPanel.getScroll().jumpTo(0);
        this.refresh();
    }

    private void cycleTab(int direction){
        if(this.tabs.size() <= 1)
            return;
        int index = Math.max(0, this.tabs.indexOf(this.tab));
        this.showTab(this.tabs.get(Math.floorMod(index + direction, this.tabs.size())));
    }

    /**
     * Switches to one of the mod's tabs.
     */
    public void showTab(ConfigTab tab){
        if(!this.tabs.contains(tab))
            return;
        this.tabBar.setSelected(tab);
        this.selectTab(tab);
    }

    void toggleSection(SectionNode section){
        if(this.isSearching())
            return;
        if(!this.collapsed.remove(section))
            this.collapsed.add(section);
        this.startFold(this.sectionHeaders.get(section), !this.collapsed.contains(section));
        this.refresh();
    }

    private void toggleNotAvailable(SectionNode section){
        if(!this.notAvailableExpanded.remove(section))
            this.notAvailableExpanded.add(section);
        this.startFold(this.notAvailableHeaders.get(section), this.notAvailableExpanded.contains(section));
        this.refresh();
    }

    private void toggleServerOnly(){
        this.serverOnlyExpanded = !this.serverOnlyExpanded;
        this.startFold(this.serverOnlyHeader, this.serverOnlyExpanded);
        this.refresh();
    }

    /**
     * Lets the rows under the header slide open or shut. Rows that slide shut stay in the list until that is done.
     */
    private void startFold(Widget header, boolean open){
        if(header == null || this.getContext() == null)
            return;
        AnimationClock clock = this.getContext().getClock();
        AnimatedValue fold = this.folds.computeIfAbsent(header, key -> new AnimatedValue(open ? 0 : 1, FOLD_MILLIS, false));
        fold.set(open ? 1 : 0, clock);
        if(!fold.isMoving(clock))
            this.folds.remove(header);
    }

    /**
     * How far the rows under the header are open, from 0 to 1.
     */
    private float getFold(Widget header){
        AnimatedValue fold = this.folds.get(header);
        return fold == null || this.getContext() == null ? 1 : fold.get(this.getContext().getClock());
    }

    private void updateFolds(AnimationClock clock){
        if(this.folds.isEmpty())
            return;
        if(this.folds.values().removeIf(fold -> !fold.isMoving(clock)))
            this.refresh();
        else
            this.listPanel.relayout();
    }

    /**
     * Opens the section's parents and scrolls its header to the top of the list.
     */
    void jumpToSection(SectionNode section){
        for(SectionNode parent = section.getParent(); parent != null; parent = parent.getParent())
            this.collapsed.remove(parent);
        // The place to scroll to is only right with everything in its final place
        this.folds.clear();
        this.refresh();
        ListRows.SectionHeader sectionHeader = this.sectionHeaders.get(section);
        if(sectionHeader == null || !this.listContent.getChildren().contains(sectionHeader))
            return;
        ScrollState scroll = this.listPanel.getScroll();
        double wanted = sectionHeader.getBounds().y() - this.listContent.getBounds().y();
        double position = Math.max(0, Math.min(scroll.getMaximum(), wanted));
        ScreenContext context = this.getContext();
        if(context == null)
            scroll.jumpTo(position);
        else
            scroll.scrollBy(position - scroll.getTarget(), context.getClock().getMillis(), context.getClock().getMode());
        this.jumpTarget = section;
        // The section stays the one in view until the list is scrolled again, also when it is too near the end to reach the top
        this.jumpPosition = scroll.getTarget();
        this.sectionInView = section;
        this.focusedSection = null;
    }

    // Dialogs

    /**
     * The value's name, after the name of its row for a value of a table category.
     */
    Message getTitle(ValueEdit<?> edit){
        Message row = findTableRowName(this.getTabRoot(), edit);
        return row == null ? edit.getName() : WidgetText.value(row, edit.getName());
    }

    private static Message findTableRowName(SectionNode section, ValueEdit<?> edit){
        for(SectionNode child : section.getChildren()){
            if(section.isTable() && child.getValues().contains(edit))
                return child.getName();
            Message name = findTableRowName(child, edit);
            if(name != null)
                return name;
        }
        return null;
    }

    private int getTableWidth(SectionNode section, int depth){
        // Editors are only made to ask what they need, once per table
        return this.tableWidths.computeIfAbsent(section,
            table -> TableRow.requiredWidth(this.tree, table, depth, this.advanced, edit -> this.measureEditor(edit, true)));
    }

    /**
     * The least width of the value's editor. It's attached while it's asked, as editors of mods may need the screen for that.
     */
    private int measureEditor(ValueEdit<?> edit, boolean compact){
        ValueEditor<?> editor = createTypedEditor(edit, compact);
        ScreenContext context = this.getContext();
        try{
            if(context != null)
                editor.attach(context);
            return editor.getMinimumWidth();
        }catch(RuntimeException e){
            PapyrusCore.LOGGER.error("Failed to measure the editor of value '" + edit.getConfigValue().getPath() + "' of mod '" + edit.getConfigValue().getModid() + "'!", e);
            return RowFlattener.TABLE_COLUMN_WIDTH;
        }finally{
            if(context != null)
                editor.detach();
        }
    }

    /**
     * Whether the table's normal editors don't fit next to each other, so its cells need the compact ones.
     */
    private boolean isCompactTable(SectionNode section, int depth){
        return this.getListWidth() < this.fullTableWidths.computeIfAbsent(section,
            table -> TableRow.requiredWidth(this.tree, table, depth, this.advanced, edit -> this.measureEditor(edit, false)));
    }

    private int getListWidth(){
        return this.geometry.list().width() - ScrollPanel.BAR_SPACE - 2 * ValueList.SECTION_INSET;
    }

    void showDetails(ValueEdit<?> edit){
        this.select(edit);
        if(this.hasDetailsPane() || this.getContext() == null)
            return;
        PageDialogs.open(this.getContext(), this.getTitle(edit), new DetailsPane(this, edit),
            List.of(new PageDialogs.Action(PageDialogs.text("close", "Close"), null)), 0, null);
    }

    private void openSectionsDialog(){
        if(this.getContext() == null)
            return;
        Dialog[] holder = new Dialog[1];
        OutlinePane pane = new OutlinePane(this, () -> {
            if(holder[0] != null)
                holder[0].close();
        });
        pane.update(this.session.getRoot(this.tab), this.advanced);
        holder[0] = PageDialogs.open(this.getContext(), PageDialogs.text("sections", "Sections"), pane,
            List.of(new PageDialogs.Action(PageDialogs.text("close", "Close"), null)), 0, null);
    }

    private void openAbout(){
        if(this.getContext() != null)
            AboutPanel.open(this.getContext(), this.platform, this.session.getModid(), this.modName);
    }

    // Saving and closing

    private static boolean isExitMessageEnabled(){
        try{
            return PapyrusConfig.EXIT_MESSAGE.get();
        }catch(RuntimeException e){
            return true;
        }
    }

    private void save(boolean closeAfter){
        if(this.saving)
            return;
        if(!this.session.hasChanges()){
            if(closeAfter)
                this.closeScreen();
            return;
        }
        if(!this.session.canSave())
            return;
        this.saving = true;
        this.closeAfterSave = closeAfter;
        this.updateControls();
        CompletableFuture<SaveResult> future;
        try{
            future = this.session.save();
        }catch(RuntimeException e){
            this.saving = false;
            PapyrusCore.LOGGER.error("Failed to save the configs of mod '" + this.session.getModid() + "'!", e);
            this.showSaveFailed(List.of());
            this.markDirty();
            return;
        }
        future.whenComplete((result, exception) -> {
            this.saving = false;
            this.markDirty();
            if(exception != null || result == null){
                PapyrusCore.LOGGER.error("Failed to save the configs of mod '" + this.session.getModid() + "'!", exception);
                this.showSaveFailed(List.of());
                return;
            }
            if(result.remoteProblem() != null){
                // Values of this game can still have been saved, or not
                if(!result.failedFiles().isEmpty())
                    this.showSaveFailed(result.failedFiles());
                this.showRemoteProblem(result.remoteProblem());
                return;
            }
            if(!result.isSuccess()){
                this.showSaveFailed(result.failedFiles());
                return;
            }
            // Asks about changes made while the server was saving
            Runnable done = this.closeAfterSave ? this::onCloseRequested : this.toast::show;
            ExitGrouping<ValueEdit<?>> grouping = ExitGrouping.of(result.gameRestart(), result.rejoin(), result.serverRestart(), this.session.getWorldState(), isExitMessageEnabled());
            if(grouping.isEmpty() || this.getContext() == null)
                done.run();
            else
                ExitDialog.open(this.getContext(), grouping, this.platform::quitToTitle, done);
        });
    }

    private void showRemoteProblem(RemoteProblem problem){
        if(this.getContext() == null)
            return;
        boolean closeAfter = this.closeAfterSave;
        RemoteDialogs.open(this.getContext(), problem, keepMine -> {
            this.session.resolveConflicts(problem.conflicts(), keepMine);
            this.save(closeAfter);
        });
    }

    private void showSaveFailed(List<FileLayer> failedFiles){
        if(this.getContext() == null)
            return;
        List<Message> lines = new ArrayList<>();
        lines.add(PageDialogs.text("save_failed.text", "Some config files could not be written. The changes stay on this screen; the log has the details."));
        for(FileLayer file : failedFiles)
            lines.add(Message.literal(file.getPath() == null ? file.getName() : RowText.displayPath(file.getPath())));
        PageDialogs.open(this.getContext(), PageDialogs.text("save_failed.title", "Saving failed"), PageDialogs.paragraphs(lines),
            List.of(new PageDialogs.Action(PageDialogs.text("ok", "OK"), null)), 0, null);
    }

    private void requestClose(){
        if(this.root != null)
            this.root.requestClose();
        else
            this.onCloseRequested();
    }

    /**
     * The screen's close handler: closes without changes, else asks to save, discard or keep editing.
     */
    void onCloseRequested(){
        if(this.saving){
            this.closeAfterSave = true;
            return;
        }
        if(!this.session.hasChanges() || this.getContext() == null){
            this.closeScreen();
            return;
        }
        this.unsavedPrompt = UnsavedChangesPrompt.open(this.getContext(), this.session.countChanged(), this.session.countInvalid(),
            this.session.getChangesForAllWorlds().size(), () -> this.save(true), this::closeScreen);
    }

    private void closeScreen(){
        ScreenRoot screen = this.root;
        if(screen == null && this.getContext() instanceof ScreenRoot contextRoot)
            screen = contextRoot;
        if(screen != null)
            screen.close();
    }

    // Refreshing

    private void refresh(){
        this.dirty = false;
        if(this.geometry == null)
            return;
        FocusedEditor focused = this.findFocusedEditor();
        this.showFollowedDefaults();
        if(this.indexStale){
            this.searchIndex.invalidate();
            this.indexStale = false;
        }
        SectionNode tabRoot = this.session.getRoot(this.tab);
        String query = this.query.strip();
        if(this.isSearching())
            this.folds.clear();
        Set<SectionNode> closed = new HashSet<>(this.collapsed), openGroups = new HashSet<>(this.notAvailableExpanded);
        for(Widget header : this.folds.keySet()){
            if(header instanceof ListRows.SectionHeader sectionHeader)
                closed.remove(sectionHeader.getSection());
        }
        this.notAvailableHeaders.forEach((section, header) -> {
            if(this.folds.containsKey(header))
                openGroups.add(section);
        });
        RowFlattener.Options<SectionNode,ValueEdit<?>> options = new RowFlattener.Options<SectionNode,ValueEdit<?>>()
            .advanced(this.advanced)
            .changedOnly(this.changedOnly, this.sticky)
            .collapsed(closed)
            .notAvailableExpanded(openGroups)
            .serverOnlyExpanded(this.serverOnlyExpanded || this.folds.containsKey(this.serverOnlyHeader))
            .layout(this.geometry.mode() != PageGeometry.Mode.NARROW, this.getListWidth())
            .tableWidth(this::getTableWidth);
        if(!query.isEmpty()){
            int hiddenAdvanced = 0;
            for(SearchResult result : this.searchIndex.search(query, this.tab, this.advanced)){
                if(result.hiddenAdvanced())
                    hiddenAdvanced++;
                else
                    this.searchSticky.add(result.edit());
            }
            // Values that matched stay while the query is the same, so editing one doesn't make it disappear
            options.search(new HashSet<>(this.searchSticky), hiddenAdvanced);
        }
        List<PageRow<SectionNode,ValueEdit<?>>> rows = RowFlattener.flatten(this.tree, tabRoot, this.session.getServerOnly(this.tab), options);
        this.tableRows.forEach((section, table) -> table.setCompact(this.isCompactTable(section, table.getDepth())));
        if(this.changedOnly){
            for(PageRow<SectionNode,ValueEdit<?>> row : rows){
                if(row.kind() == PageRow.Kind.VALUE)
                    this.sticky.add(row.value());
            }
        }

        this.updateBadges(query);
        this.updateTabCounts();
        this.updateAdvancedToggle();
        this.outline.update(tabRoot, this.advanced);

        List<SectionNode> previewSections = new ArrayList<>();
        for(PageRow<SectionNode,ValueEdit<?>> row : rows){
            if(this.previewsShown && row.kind() == PageRow.Kind.SECTION && (this.isSearching() || !closed.contains(row.section()))
                && this.canShowPreview(row.section()))
                previewSections.add(row.section());
        }
        List<ListRows.OtherTabLine<ConfigTab>> otherTabs = this.otherTabs();
        if(!rows.equals(this.rows) || !previewSections.equals(this.previewSections) || !otherTabs.equals(this.otherTabLines)){
            this.rows = rows;
            this.previewSections = previewSections;
            this.otherTabLines = otherTabs;
            this.jumpTarget = null;
            List<Widget> widgets = new ArrayList<>();
            if(this.session.isRemote() && this.tab == ConfigTab.SERVER)
                widgets.add(this.remoteNote);
            if(this.tab == ConfigTab.SERVER && this.session.isSavedPerWorld() && !this.session.hasWorldValues())
                widgets.add(this.allWorldsNote);
            for(PageRow<SectionNode,ValueEdit<?>> row : rows){
                if(row.kind() == PageRow.Kind.SERVER_ONLY && !widgets.isEmpty())
                    widgets.add(this.serverOnlySpace);
                widgets.add(this.createRow(row));
                if(row.kind() == PageRow.Kind.SECTION && previewSections.contains(row.section()))
                    widgets.add(this.listPreviews.computeIfAbsent(row.section(), section -> new ListPreview(this, section)).getSpace());
            }
            for(ListRows.OtherTabLine<ConfigTab> line : otherTabs){
                ListRows.OtherTab widget = this.otherTabRows.computeIfAbsent(line.tab(), tab -> new ListRows.OtherTab(() -> this.openOtherTab(tab)));
                widget.setText(line.text(this.getTabName(line.tab())));
                widgets.add(widget);
            }
            widgets.add(this.listEnd);
            for(SectionNode section : previewSections)
                widgets.add(this.listPreviews.get(section));
            // The value can have changed while its row or table wasn't in the list, such as in the row a small window has instead
            Set<Widget> shown = Collections.newSetFromMap(new IdentityHashMap<>());
            shown.addAll(this.listContent.getChildren());
            for(Widget widget : widgets){
                if(shown.contains(widget))
                    continue;
                if(widget instanceof ValueRow row)
                    showValue(row.getEditor(), row.getEdit());
                else if(widget instanceof TableRow table)
                    table.forEachCell((edit, editor) -> showValue(editor, edit));
            }
            // Rows that stay keep their focus, so typing or dragging in one can show and hide others
            this.listContent.setChildren(widgets);
        }
        // Comes back once the search or filter that hides it ends
        this.selectedShown = !(this.isSearching() || this.changedOnly) || this.selected != null && this.isInRows(this.selected);
        for(Widget child : this.listContent.getChildren()){
            if(child instanceof ValueRow valueRow)
                valueRow.updateButtons();
            else if(child instanceof TableRow tableRow)
                tableRow.updateEditors();
            else if(child instanceof ListRows.SectionHeader sectionHeader)
                sectionHeader.updateButtons();
            else if(child instanceof ListPreview preview)
                preview.setHeight(this.geometry.list().height() < LOW_LIST_HEIGHT ? LOW_PREVIEW_HEIGHT : PREVIEW_HEIGHT);
        }
        this.updateCards();
        this.listContent.relayout();
        this.listPanel.relayout();
        if(focused != null)
            this.restoreFocus(focused);
        this.updateControls();
    }

    /**
     * The value whose editor in the list has the focus, with the focused widget's place among the editor's focusable ones.
     */
    private record FocusedEditor(ValueEdit<?> edit, Widget focus, int index) {
    }

    private FocusedEditor findFocusedEditor(){
        Widget focus = this.getContext() == null ? null : this.getContext().getFocus();
        if(focus == null)
            return null;
        for(Widget child : this.listContent.getChildren()){
            ValueEdit<?> edit = child instanceof ValueRow row && row.contains(focus) ? row.getEdit()
                : child instanceof TableRow table ? table.findEdit(focus) : null;
            if(edit == null)
                continue;
            ValueEditor<?> editor = this.findEditor(edit);
            return editor == null || !isInside(editor, focus) ? null : new FocusedEditor(edit, focus, focusIndex(editor, focus));
        }
        return null;
    }

    /**
     * The value's editor in the list as it is now, in a row or in a cell of a table. Null when the value isn't shown.
     */
    private ValueEditor<?> findEditor(ValueEdit<?> edit){
        for(Widget child : this.listContent.getChildren()){
            if(child instanceof ValueRow row && row.getEdit() == edit)
                return row.getEditor();
            ValueEditor<?> editor = child instanceof TableRow table ? table.getEditor(edit) : null;
            if(editor != null)
                return editor;
        }
        return null;
    }

    /**
     * Gives the focus back to the value's editor when it was replaced, such as when a table turned into rows.
     */
    private void restoreFocus(FocusedEditor focused){
        Widget focus = this.getContext().getFocus();
        if(focus != null && isInside(this, focus))
            return;
        ValueEditor<?> editor = this.findEditor(focused.edit());
        if(editor != null)
            focusEditor(this.getContext(), editor, focused.index());
    }

    /**
     * The widget's place among the editor's focusable ones, 0 when it isn't one of them.
     */
    static int focusIndex(ValueEditor<?> editor, Widget focus){
        return Math.max(0, new FocusManager(editor).getFocusOrder().indexOf(focus));
    }

    /**
     * Focuses the editor's widget at the place, or its last one when it has fewer.
     */
    static void focusEditor(ScreenContext context, ValueEditor<?> editor, int index){
        List<Widget> focusable = new FocusManager(editor).getFocusOrder();
        context.setFocus(focusable.isEmpty() ? null : focusable.get(Math.min(index, focusable.size() - 1)));
    }

    /**
     * The number of settings the tab's list has with Advanced on or off.
     */
    private int countSettings(ConfigTab tab, boolean advanced){
        int count = RowFlattener.countValues(this.tree, this.session.getRoot(tab), advanced);
        for(ValueEdit<?> edit : this.session.getServerOnly(tab)){
            if(advanced || !this.tree.isAdvancedValue(edit))
                count++;
        }
        return count;
    }

    /**
     * What the lines at the end of the list say about the other tabs. None while searching, when the tabs show the counts
     * of matches.
     */
    private List<ListRows.OtherTabLine<ConfigTab>> otherTabs(){
        if(this.isSearching())
            return List.of();
        List<ListRows.OtherTabLine<ConfigTab>> lines = new ArrayList<>();
        for(ConfigTab tab : this.tabs){
            if(tab == this.tab)
                continue;
            // A tab with only advanced settings still gets its line
            boolean advanced = this.advanced || this.countSettings(tab, false) == 0;
            int count = this.countSettings(tab, advanced);
            if(count == 0)
                continue;
            List<Message> categories = new ArrayList<>();
            for(SectionNode child : this.session.getRoot(tab).getChildren()){
                if((advanced || !child.isAdvanced()) && RowFlattener.countValues(this.tree, child, advanced) > 0)
                    categories.add(child.getName());
            }
            lines.add(new ListRows.OtherTabLine<>(tab, count, categories));
        }
        return lines;
    }

    private void openOtherTab(ConfigTab tab){
        this.showTab(tab);
        // The line is gone with the list it was in, so the tabs take the focus
        if(this.getContext() != null)
            this.getContext().setFocus(this.tabBar);
    }

    private boolean isInRows(ValueEdit<?> edit){
        for(PageRow<SectionNode,ValueEdit<?>> row : this.rows){
            if(row.value() == edit || row.kind() == PageRow.Kind.TABLE && row.section().getAllValues().contains(edit))
                return true;
        }
        return false;
    }

    /**
     * Tells each row where it is: the first header has no space above it, and each run of rows shares one card.
     */
    private void updateCards(){
        List<? extends Widget> children = this.listContent.getChildren();
        for(int i = 0; i < children.size(); i++){
            Widget child = children.get(i);
            if(child instanceof ListRows.SectionHeader sectionHeader)
                sectionHeader.setFirst(i == 0);
            else if(child instanceof CardRow row){
                boolean first = i == 0 || !ValueList.sharesCard(children.get(i - 1), child);
                boolean last = i == children.size() - 1 || !ValueList.sharesCard(child, children.get(i + 1));
                row.getCard().setEdges(first, last);
            }
        }
    }

    /**
     * Lets the headers and cards come in one after another.
     */
    private void startEntrance(AnimationClock clock){
        int index = 0;
        for(Widget child : this.listContent.getChildren()){
            if(child instanceof ListRows.SectionHeader sectionHeader)
                sectionHeader.getEntrance().start(clock, index++);
            else if(child instanceof CardRow row)
                row.getCard().getEntrance().start(clock, index++);
        }
    }

    private Widget createRow(PageRow<SectionNode,ValueEdit<?>> row){
        switch(row.kind()){
            case SECTION -> {
                ListRows.SectionHeader widget = this.sectionHeaders.computeIfAbsent(row.section(), section -> new ListRows.SectionHeader(this, section, row.depth()));
                widget.setDepth(row.depth());
                return widget;
            }
            case VALUE -> {
                ValueRow widget = this.valueRows.computeIfAbsent(row.value(), edit -> new ValueRow(this, edit, row.depth()));
                widget.setDepth(row.depth());
                return widget;
            }
            case NOT_AVAILABLE -> {
                ListRows.GroupHeader widget = this.notAvailableHeaders.computeIfAbsent(row.section(), section -> new ListRows.GroupHeader(
                    PageDialogs.text("not_available", "Not available"),
                    PageDialogs.text("not_available.tooltip", "Values that don't apply with the current settings. Change the settings they depend on to edit them."),
                    row.depth(), () -> this.toggleNotAvailable(section), () -> this.notAvailableExpanded.contains(section) || this.isSearching()));
                widget.update(row.depth(), row.count());
                return widget;
            }
            case TABLE -> {
                TableRow widget = this.tableRows.computeIfAbsent(row.section(), 
                    section -> new TableRow(this, section, row.depth(), this.advanced, this.isCompactTable(section, row.depth())));
                widget.setDepth(row.depth());
                return widget;
            }
            case SERVER_ONLY -> {
                if(this.serverOnlyHeader == null)
                    this.serverOnlyHeader = new ListRows.GroupHeader(
                        PageDialogs.text("server_only", "Set on the server"),
                        PageDialogs.text("server_only.tooltip", "Values the server keeps to itself. Only players who may edit its config can see them."),
                        0, this::toggleServerOnly, () -> this.serverOnlyExpanded || this.isSearching());
                this.serverOnlyHeader.update(row.depth(), row.count());
                return this.serverOnlyHeader;
            }
            case SERVER_ONLY_VALUE -> {
                return this.serverOnlyRows.computeIfAbsent(row.value(), ListRows.ServerOnlyValue::new);
            }
            case ADVANCED_HINT -> {
                return ListRows.advancedHint(row.count(), this::showAdvanced);
            }
            default -> {
                Message text;
                if(this.isSearching())
                    text = PageDialogs.text("empty.search", "No values match the search");
                else if(this.changedOnly)
                    text = PageDialogs.text("empty.changed_only", "No values differ from their default");
                else
                    text = PageDialogs.text("empty", "Nothing to show");
                return new ListRows.Empty(text);
            }
        }
    }

    private void updateTabCounts(){
        if(this.tabs.size() <= 1)
            return;
        // While searching the badges count the matches, a second number would only confuse
        for(ConfigTab tab : this.tabs){
            int count = this.countSettings(tab, this.advanced);
            this.tabBar.setCount(tab, this.isSearching() || count == 0 ? null : Integer.valueOf(count));
        }
    }

    private void updateBadges(String query){
        if(this.tabs.size() <= 1)
            return;
        Map<ConfigTab,Integer> counts = query.isEmpty() ? null : this.searchIndex.countPerTab(query, this.advanced);
        for(ConfigTab tab : this.tabs){
            if(counts != null){
                this.tabBar.setBadge(tab, Message.literal("(" + counts.getOrDefault(tab, 0) + ")"));
                continue;
            }
            SectionNode tabRoot = this.session.getRoot(tab);
            int changed = tabRoot.countChanged(), invalid = tabRoot.countInvalid();
            StringBuilder badge = new StringBuilder();
            if(changed > 0)
                badge.append('*').append(changed);
            if(invalid > 0)
                badge.append(badge.isEmpty() ? "" : " ").append('!').append(invalid);
            this.tabBar.setBadge(tab, badge.isEmpty() ? null : Message.literal(badge.toString()));
        }
    }

    /**
     * Enables the tool buttons and shows or hides the save bar.
     */
    private void updateControls(){
        this.undoButton.setEnabled(this.session.canUndo());
        this.redoButton.setEnabled(this.session.canRedo());
        this.resetTabButton.setEnabled(countResettable(this.session.getRoot(this.tab)) > 0);
        this.updateDefaultsButton();
        boolean wanted = this.saveBar.isWanted();
        this.saveBar.update(this.session.hasChanges(), this.session.countChanged(), this.session.countInvalid(), this.session.canSave(), this.saving,
            this.session.getChangesForAllWorlds());
        this.placeSaveBar();
        // The bar can come up over the row that is being edited
        Widget focus = this.getContext() == null ? null : this.getContext().getFocus();
        if(!wanted && focus != null && isInside(this.listContent, focus))
            this.scrollClearOfSaveBar(focus);
    }

    private void updateDefaultsButton(){
        boolean possible = !this.session.getPossibleDefaults().isEmpty();
        this.defaultsButton.setVisible(this.tab == ConfigTab.SERVER);
        this.defaultsButton.setEnabled(possible);
        this.defaultsButton.setTooltip(PageDialogs.text("defaults", "Use as defaults for all worlds"), possible
            ? PageDialogs.text("defaults.tooltip", "Choose values of this world that other worlds use too")
            : PageDialogs.text("defaults.tooltip_none", "Nothing in this world differs from the defaults"));
    }

    private void scrollClearOfSaveBar(Widget focus){
        if(this.saveBar.isWanted())
            this.scrollToWidget(focus);
    }

    private void scrollToWidget(Widget widget){
        Rect area = widget.getBounds();
        int top = area.y() - this.listContent.getBounds().y();
        this.listPanel.scrollTo(new Rect(0, top - 2, area.width(), area.height() + 4 + (this.saveBar.isWanted() ? LIST_END : 0)));
    }

    private void placeSaveBar(){
        if(this.geometry == null)
            return;
        Rect list = this.geometry.list();
        int width = Math.min(this.saveBar.barWidth(this.getTextMetrics()), list.width());
        this.saveBar.setBounds(new Rect(list.x() + (list.width() - width) / 2, list.bottom() - SaveBar.HEIGHT - 5, width, SaveBar.HEIGHT));
    }

    private void trackFocus(){
        ScreenContext context = this.getContext();
        if(context == null)
            return;
        Widget focus = context.getFocus();
        if(focus == this.lastFocus)
            return;
        this.lastFocus = focus;
        if(focus == null)
            return;
        if(context.isKeyboardFocus())
            this.pointerActive = false;
        if(!this.isInPreview(focus))
            this.focusBeforePreview = focus;
        for(Widget child : this.listContent.getChildren()){
            if(!isInside(child, focus))
                continue;
            if(child instanceof ValueRow valueRow)
                this.select(valueRow.getEdit());
            else if(child instanceof TableRow table){
                ValueEdit<?> edit = table.findEdit(focus);
                if(edit != null)
                    this.select(edit);
            }else if(child instanceof ListRows.SectionHeader header && context.isKeyboardFocus()){
                // So the pane shows the section's preview, which a selected value would keep away
                this.selected = null;
                this.focusedSection = header.getSection();
            }
            if(context.isKeyboardFocus())
                this.scrollClearOfSaveBar(focus);
            return;
        }
    }

    private static boolean isInside(Widget parent, Widget target){
        if(parent == target)
            return true;
        for(Widget child : parent.getChildren()){
            if(isInside(child, target))
                return true;
        }
        return false;
    }

    private boolean isInPreview(Widget widget){
        return FocusManager.getPath(this, widget).stream().anyMatch(parent -> parent instanceof PreviewHost);
    }

    // Keyboard and narrator

    @Override
    public List<? extends Widget> getFocusChildren(){
        return this.getChildren();
    }

    /**
     * Tab goes from a value to the preview the details pane shows beside it, and from there on to the next value.
     */
    @Override
    public void arrangeFocus(List<Widget> order){
        if(!this.hasDetailsPane())
            return;
        List<Widget> preview = order.stream().filter(widget -> isInside(this.details, widget)).toList();
        if(preview.isEmpty())
            return;
        ValueEdit<?> edit = this.getSelected();
        Widget after = null;
        for(Widget child : this.listContent.getChildren()){
            boolean selected = child instanceof ValueRow valueRow && valueRow.getEdit() == edit
                || edit == null && child instanceof ListRows.SectionHeader header && header.getSection() == this.focusedSection;
            TableRow table = edit != null && child instanceof TableRow row ? row : null;
            if(!selected && table == null)
                continue;
            for(Widget widget : order){
                if(isInside(child, widget) && (table == null || table.findEdit(widget) == edit))
                    after = widget;
            }
        }
        if(after == null)
            return;
        order.removeAll(preview);
        order.addAll(order.indexOf(after) + 1, preview);
    }

    /**
     * Adds the caption of the preview beside or above a value to what its editor says.
     */
    @Override
    public void narrate(Widget widget, Narration narration){
        NarrationRecord told = NarrationRecord.of(widget);
        told.addHint(this.captionFor(widget));
        told.passTo(narration);
    }

    private Message captionFor(Widget widget){
        for(Widget child : this.listContent.getChildren()){
            if(!(child instanceof ValueRow || child instanceof TableRow) || !isInside(child, widget))
                continue;
            Widget preview = this.hasDetailsPane() ? this.details : this.listContent.getPreviewOver(child);
            return preview == null ? null : CaptionedPreview.captionOf(preview);
        }
        return null;
    }

    private void updateSectionInView(){
        ScreenContext context = this.getContext();
        if(context == null)
            return;
        ScrollState scroll = this.listPanel.getScroll();
        long millis = context.getClock().getMillis();
        if(this.jumpTarget != null){
            if(scroll.getTarget() == this.jumpPosition){
                this.sectionInView = this.jumpTarget;
                return;
            }
            this.jumpTarget = null;
        }
        double position = scroll.getPosition(millis);
        int contentTop = this.listContent.getBounds().y();
        SectionNode inView = null;
        for(Widget child : this.listContent.getChildren()){
            if(child instanceof ListRows.SectionHeader sectionHeader){
                if(sectionHeader.getBounds().y() - contentTop <= position + IN_VIEW_OFFSET)
                    inView = sectionHeader.getSection();
                else
                    break;
            }
        }
        this.sectionInView = inView;
    }

    // Widget

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.frame.attach(context);
        this.dirty = true;
    }

    @Override
    public void detach(){
        this.frame.detach();
        super.detach();
    }

    @Override
    public List<? extends Widget> getChildren(){
        return List.of(this.frame);
    }

    @Override
    public int getPreferredWidth(){
        return 400;
    }

    @Override
    public int getPreferredHeight(int width){
        return 300;
    }

    /**
     * The sidebar width at which the mod's name and the names of every tab's sections fit. Asked when the screen is laid
     * out, so switching tabs moves nothing.
     */
    private int getWantedSidebarWidth(){
        int wanted = this.header.getNeededWidth(this.getTextMetrics()) + PageGeometry.HEADER_SPACE;
        for(ConfigTab tab : this.tabs)
            wanted = Math.max(wanted, this.outline.getNeededWidth(this.session.getRoot(tab)) + PageGeometry.OUTLINE_SPACE);
        return wanted;
    }

    @Override
    protected void onBoundsChanged(Rect oldBounds){
        Rect bounds = this.getBounds();
        PageGeometry.Mode oldMode = this.geometry == null ? null : this.geometry.mode();
        this.geometry = PageGeometry.compute(bounds, this.tabs.size() > 1,
            PageGeometry.modeFor(bounds.width()).hasSidebar() ? this.getWantedSidebarWidth() : 0);
        PageGeometry.Mode mode = this.geometry.mode();
        if(mode != oldMode){
            this.outline.setVisible(mode.hasSidebar());
            this.details.setVisible(mode.hasPanel());
            this.menuButton.setVisible(!mode.hasSidebar());
            this.toolbar.relayout();
        }
        this.frame.setBounds(bounds);
        this.frame.relayout();
        this.refresh();
        // Rows above the one that is being edited can take more lines in a smaller window
        Widget focus = this.getContext() == null ? null : this.getContext().getFocus();
        if(focus != null && isInside(this.listContent, focus))
            this.scrollToWidget(focus);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        ThemeColours.update(this.session);
        this.trackFocus();
        if(mouseX != this.lastMouseX || mouseY != this.lastMouseY){
            // Where the mouse is when the screen opens doesn't count
            if(this.lastMouseX != OUTSIDE)
                this.pointerActive = true;
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
        }
        if(this.dirty)
            this.refresh();
        this.updateFolds(context.getClock());
        this.updateSectionInView();
        PageGeometry geometry = this.geometry;
        if(geometry != null){
            AnimationClock clock = context.getClock();
            if(this.rowsEntering){
                this.startEntrance(clock);
                this.rowsEntering = false;
            }
            this.saveBar.animate(clock, this.unsavedPrompt != null && this.unsavedPrompt.isAttached());
            this.toast.animate(clock);
            this.drawWindow(context, geometry);
        }
        this.frame.render(context, mouseX, mouseY);
    }

    private void drawWindow(DrawContext context, PageGeometry geometry){
        Rect window = geometry.window();
        Shapes.shadow(context, window, Theme.WINDOW_RADIUS, 8, 0.1f);
        Shapes.round(context, window, Theme.WINDOW_RADIUS, Theme.WINDOW);
        if(geometry.mode().hasSidebar()){
            Rect sidebar = geometry.sidebar();
            Shapes.round(context, sidebar.x(), sidebar.y(), sidebar.width(), sidebar.height(), Theme.WINDOW_RADIUS, Theme.PANEL, Shapes.LEFT);
        }
        if(geometry.mode().hasPanel()){
            Rect panel = geometry.panel();
            Shapes.round(context, panel.x(), panel.y(), panel.width(), panel.height(), Theme.WINDOW_RADIUS, Theme.PANEL, Shapes.RIGHT);
        }
        Rect list = geometry.list();
        ScreenSettingsImpl settings = ScreenSettingsImpl.find(this.session.getModid());
        ResourceLocation background = settings == null ? null : settings.getBackground();
        if(background != null){
            context.pushAlpha(0.12f);
            context.texture(background, list.x(), list.y(), list.width(), list.height(), 0, 0, list.width(), list.height(), 32, 32);
            context.popAlpha();
        }
        // A line above the list once rows have scrolled out under it
        AnimationClock clock = context.getClock();
        this.scrollLine.set(this.listPanel.getScroll().getPosition(clock.getMillis()) > 2 ? 1 : 0, clock);
        float line = this.scrollLine.get(clock);
        if(line > 0)
            context.fill(list.x(), list.y() - 1, list.width(), 1, Shapes.withAlpha(Theme.SEPARATOR, line));
    }

    @Override
    public void tick(){
        this.frame.tick();
        if(this.isBusy())
            return;
        // After any answer the server's world can turn out to have its own value for something, or to have lost it
        RemoteValues values = this.arrivedValues != null ? this.arrivedValues : this.session.getMovedValues();
        this.arrivedValues = null;
        if(values != null)
            this.showRemoteValues(values);
    }

    /**
     * Whether the player is in the middle of something that putting another page here would break off.
     */
    private boolean isBusy(){
        if(this.saving || this.root == null || this.root.getBase() != this || !this.root.getLayers().isEmpty() || this.root.isPressed())
            return true;
        Widget focus = this.root.getFocus();
        return focus != this.searchField && (focus instanceof TextField || focus instanceof MultiLineField);
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        this.pointerActive = true;
        return this.frame.mouseClicked(input, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        return this.frame.mouseReleased(input);
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.frame.mouseDragged(input, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        this.pointerActive = true;
        // Once the list is scrolled the pane is about what's in view again
        if(this.listPanel.getBounds().contains(mouseX, mouseY))
            this.focusedSection = null;
        return this.frame.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(CharInput input){
        return false;
    }

    /**
     * Gets the keys nothing focused used: Escape leaves a preview or clears the search, then the page's shortcuts.
     */
    @Override
    public boolean keyPressed(KeyInput input){
        ScreenContext context = this.getContext();
        if(input.is(Keys.ESCAPE) && context != null && context.isKeyboardFocus() && this.isInPreview(context.getFocus())){
            context.setFocus(null);
            if(this.focusBeforePreview != null)
                context.setFocus(this.focusBeforePreview);
            return true;
        }
        if(input.is(Keys.ESCAPE) && !this.query.isEmpty()){
            this.searchField.setText("");
            this.onQueryChanged("");
            return true;
        }
        PageShortcut shortcut = PageShortcut.of(input);
        if(shortcut == null)
            return false;
        switch(shortcut){
            case SEARCH -> {
                if(this.getContext() != null)
                    this.getContext().setFocus(this.searchField);
            }
            case UNDO -> this.undo();
            case REDO -> this.redo();
            case SAVE -> this.save(false);
            // The scroll panel owns the scrolling keys, so they animate the same with or without a focused row
            case PAGE_UP, PAGE_DOWN -> this.listPanel.keyPressed(input);
            case HOME, END -> {
                if(!this.listPanel.keyPressed(input)){
                    // Ctrl+Home and Ctrl+End, which the panel leaves alone
                    this.listPanel.getScroll().jumpTo(shortcut == PageShortcut.HOME ? 0 : this.listPanel.getScroll().getMaximum());
                }
            }
            case NEXT_TAB -> this.cycleTab(1);
            case PREVIOUS_TAB -> this.cycleTab(-1);
        }
        return true;
    }

    /**
     * Places the page's parts where the {@link PageGeometry} says.
     */
    private final class FrameLayout implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return 400;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 200;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return 300;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            ConfigScreenPage page = ConfigScreenPage.this;
            PageGeometry geometry = page.geometry;
            if(geometry == null)
                return;
            page.header.setBounds(geometry.header());
            page.tabBar.setBounds(geometry.tabs());
            page.toolbar.setBounds(geometry.toolbar());
            page.outline.setBounds(geometry.outline());
            page.listPanel.setBounds(geometry.list());
            Rect panel = geometry.panel();
            page.details.setBounds(new Rect(panel.x() + 4, panel.y() + PageGeometry.LIST_TOP,
                Math.max(0, panel.width() - 8), Math.max(0, panel.height() - PageGeometry.LIST_TOP - 4)));
            page.tools.setBounds(geometry.tools());
            page.placeSaveBar();
            Rect window = geometry.window();
            int toastWidth = page.toast.toastWidth(page.getTextMetrics());
            page.toast.setBounds(new Rect(window.x() + (window.width() - toastWidth) / 2, window.y() + 8, toastWidth, Toast.HEIGHT));
        }
    }

    /**
     * The bar above the list: the sections button without a sidebar, the search field, the filters, and the close button
     * at the right end.
     */
    private final class ToolbarLayout implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return SEARCH_WIDTH + 4 * (Theme.BUTTON_HEIGHT + Theme.GAP);
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 100;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return PageGeometry.BAR_HEIGHT;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            ConfigScreenPage page = ConfigScreenPage.this;
            int x = area.x();
            if(page.menuButton.isVisible()){
                page.menuButton.setBounds(new Rect(x, area.y(), page.menuButton.getPreferredWidth(), area.height()));
                x += page.menuButton.getPreferredWidth() + Theme.GAP;
            }
            int size = page.closeButton.getPreferredWidth();
            int closeX = area.right() - size;
            page.closeButton.setBounds(new Rect(closeX, area.y(), size, area.height()));
            int toggles = 2 * size + TOOL_GAP;
            int searchWidth = Math.max(0, Math.min(SEARCH_WIDTH, closeX - x - toggles - 2 * Theme.GAP));
            page.searchField.setBounds(new Rect(x, area.y(), searchWidth, area.height()));
            x += searchWidth + Theme.GAP;
            page.changedToggle.setBounds(new Rect(x, area.y(), size, area.height()));
            page.advancedToggle.setBounds(new Rect(x + size + TOOL_GAP, area.y(), size, area.height()));
        }
    }

    /**
     * The tool buttons from the left, with the last one at the right end.
     */
    private static final class ToolsLayout implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return children.size() * (Theme.BUTTON_HEIGHT + TOOL_GAP);
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return this.getPreferredWidth(children);
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return PageGeometry.BAR_HEIGHT;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            int x = area.x();
            for(int i = 0; i < children.size(); i++){
                Widget child = children.get(i);
                int size = child.getPreferredWidth();
                child.setBounds(new Rect(i == children.size() - 1 ? area.right() - size : x, area.y(), size, area.height()));
                x += size + TOOL_GAP;
            }
        }
    }

    /**
     * Empty room in the list, which also ends the card of the rows above it.
     */
    private static final class Gap extends WidgetBase {

        private final int height;

        private Gap(int height){
            this.height = height;
        }

        @Override
        public int getPreferredWidth(){
            return 0;
        }

        @Override
        public int getPreferredHeight(int width){
            return this.height;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
        }
    }
}
