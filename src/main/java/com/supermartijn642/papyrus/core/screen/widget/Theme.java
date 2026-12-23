package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Papyrus;
import net.minecraft.resources.ResourceLocation;

/**
 * The colours, sizes and sprites every Papyrus screen shares. Widgets and pages take them from here rather than
 * writing their own numbers. The accent, the surfaces and whether icons have colours follow the player's settings through
 * {@link #apply}, so read them while drawing and don't keep them.
 */
public final class Theme {

    public static final int DEFAULT_ACCENT = 0xFF45C4A0;
    public static final int DEFAULT_BACKGROUND = 0xFF1A2033;
    /**
     * Lighter backgrounds get darker until they're this bright, so that the light text stays readable.
     */
    private static final int BRIGHTEST_BACKGROUND = 64;

    // Text
    public static final int TEXT = 0xFFE9EDF5;
    public static final int TEXT_MUTED = 0xFF8F9BB0;
    public static final int TEXT_DISABLED = 0xFF667287;
    public static final int TEXT_INVALID = 0xFFFF7B72;
    /**
     * Unsaved changes, and values that don't take part right now.
     */
    public static final int TEXT_CHANGED = 0xFFF0B34A;
    /**
     * Text and icons on top of {@link #ACCENT}.
     */
    public static int TEXT_ON_ACCENT;

    // Colours for icons and sections; go through tint()
    public static final int BLUE = 0xFF6FA8FF;
    public static final int VIOLET = 0xFFB48CF2;
    public static final int CYAN = 0xFF5CC8E6;
    public static final int CORAL = 0xFFFF9A76;
    public static final int AMBER = 0xFFF2C14E;
    public static final int GREEN = 0xFF7FD67F;
    public static final int PINK = 0xFFF28CB8;
    /**
     * The colours of sections, in the order they're handed out. Amber isn't one of them, as it marks unsaved changes and
     * turns brown on the dark cards.
     */
    public static final int[] TINTS = {BLUE, VIOLET, PINK, CYAN, CORAL, GREEN};

    // Surfaces, from back to front
    /**
     * Over the blurred world behind the window.
     */
    public static final int BACKDROP = 0x8C0C0F14;
    /**
     * Over the window while a dialog is open.
     */
    public static final int DIM = 0x8C000000;
    public static int WINDOW;
    /**
     * The sidebar and the panel beside the list.
     */
    public static int PANEL;
    public static int CARD;
    public static int CARD_HOVER;
    /**
     * The recessed background of text fields, steppers and segmented choices.
     */
    public static int WELL;
    /**
     * Wells that work as buttons, while hovered. Lighter than {@link #ROW_HOVER}, which they lie on.
     */
    public static int WELL_HOVER;
    /**
     * Tooltips and value bubbles.
     */
    public static int BUBBLE;

    // Parts
    public static int ACCENT;
    public static final int KNOB = 0xFFF4F7FB;
    public static int TRACK_ON;
    public static int TRACK_OFF;
    public static int FOCUS_OUTLINE;
    public static int ROW_HOVER;
    public static int ROW_SELECTED;
    public static int SEPARATOR;
    public static int SELECTION;

    private static int accent, background;
    private static boolean colourful;

    static{
        reset();
    }

    // Corner radii
    public static final int RADIUS = 4;
    public static final int CARD_RADIUS = 5;
    public static final int WINDOW_RADIUS = 7;

    // Sizes
    /**
     * The height of buttons, text fields and the wells of the other controls.
     */
    public static final int BUTTON_HEIGHT = 16;
    public static final int ROW_HEIGHT = 28;
    public static final int GAP = 4;
    public static final int PADDING = 8;
    public static final int SCROLLBAR_WIDTH = 4;

    // Animation lengths in milliseconds
    public static final int HOVER_MILLIS = 120;
    public static final int PRESS_MILLIS = 160;
    public static final int SLIDE_MILLIS = 150;
    public static final int WINDOW_MILLIS = 260;

    public static final ResourceLocation PAPYRUS_ICON = sprite("papyrus");
    public static final ResourceLocation ICON_RESET = sprite("icon/reset");
    public static final ResourceLocation ICON_UNDO = sprite("icon/undo");
    public static final ResourceLocation ICON_REDO = sprite("icon/redo");
    public static final ResourceLocation ICON_LOCK = sprite("icon/lock");
    public static final ResourceLocation ICON_RESTART = sprite("icon/restart");
    public static final ResourceLocation ICON_REJOIN = sprite("icon/rejoin");
    public static final ResourceLocation ICON_WORLD = sprite("icon/world");
    public static final ResourceLocation ICON_SEARCH = sprite("icon/search");
    public static final ResourceLocation ICON_INFO = sprite("icon/info");
    public static final ResourceLocation ICON_WARNING = sprite("icon/warning");
    public static final ResourceLocation ICON_DRAG = sprite("icon/drag");
    public static final ResourceLocation ICON_ADD = sprite("icon/add");
    public static final ResourceLocation ICON_REMOVE = sprite("icon/remove");
    public static final ResourceLocation ICON_EDIT = sprite("icon/edit");
    public static final ResourceLocation ICON_CHECK = sprite("icon/check");
    public static final ResourceLocation ICON_CLOSE = sprite("icon/close");
    public static final ResourceLocation ICON_CHEVRON_RIGHT = sprite("icon/chevron_right");
    public static final ResourceLocation ICON_CHEVRON_DOWN = sprite("icon/chevron_down");
    public static final ResourceLocation ICON_MENU = sprite("icon/menu");
    /**
     * Two sliders, for the Advanced filter.
     */
    public static final ResourceLocation ICON_ADVANCED = sprite("icon/advanced");
    /**
     * A funnel, for the Changed only filter.
     */
    public static final ResourceLocation ICON_FILTER = sprite("icon/filter");
    public static final ResourceLocation ICON_EYE = sprite("icon/eye");
    public static final ResourceLocation ICON_EYE_OFF = sprite("icon/eye_off");
    /**
     * A counterclockwise arrow over a list, for resetting a whole tab.
     */
    public static final ResourceLocation ICON_RESET_ALL = sprite("icon/reset_all");

    private Theme(){
    }

    /**
     * Back to the default colours.
     */
    public static void reset(){
        apply(DEFAULT_ACCENT, DEFAULT_BACKGROUND, true);
    }

    /**
     * Sets the colour of switched on and selected parts, the colour of the window, which the other surfaces are lighter
     * and darker versions of, and whether icons and sections have colours.
     */
    public static void apply(int accent, int background, boolean colourful){
        Theme.colourful = colourful;
        accent |= 0xFF000000;
        background |= 0xFF000000;
        if(accent == Theme.accent && background == Theme.background)
            return;
        Theme.accent = accent;
        Theme.background = background;

        ACCENT = accent;
        TRACK_ON = accent;
        FOCUS_OUTLINE = Shapes.mix(accent, 0xFFFFFFFF, 0.4f);
        ROW_SELECTED = accent & 0xFFFFFF | 0x33000000;
        SELECTION = accent & 0xFFFFFF | 0x66000000;
        TEXT_ON_ACCENT = brightness(accent) > 110 ? Shapes.mix(accent, 0xFF000000, 0.85f) : 0xFFFFFFFF;

        int brightness = brightness(background);
        WINDOW = brightness <= BRIGHTEST_BACKGROUND ? background
            : Shapes.mix(0xFF000000, background, (float)BRIGHTEST_BACKGROUND / brightness);
        PANEL = surface(0xFF141929);
        CARD = surface(0xFF242C46);
        CARD_HOVER = surface(0xFF2D3757);
        ROW_HOVER = CARD_HOVER;
        WELL = surface(0xFF151A2B);
        WELL_HOVER = surface(0xFF3D4A72);
        BUBBLE = surface(0xFF0B0E18);
        TRACK_OFF = surface(0xFF3A4668);
        SEPARATOR = surface(0xFF323D5E);
    }

    /**
     * The surface as far from the window's colour as it is with the default background.
     */
    private static int surface(int colour){
        int result = 0xFF000000;
        for(int shift = 0; shift <= 16; shift += 8){
            int channel = (WINDOW >> shift & 0xFF) + (colour >> shift & 0xFF) - (DEFAULT_BACKGROUND >> shift & 0xFF);
            result |= Math.max(0, Math.min(255, channel)) << shift;
        }
        return result;
    }

    /**
     * How bright the colour looks, from 0 to 255.
     */
    private static int brightness(int colour){
        return ((colour >> 16 & 0xFF) * 299 + (colour >> 8 & 0xFF) * 587 + (colour & 0xFF) * 114) / 1000;
    }

    /**
     * Whether icons and sections have colours.
     */
    public static boolean isColourful(){
        return colourful;
    }

    /**
     * The colour for an icon, or {@link #TEXT_MUTED} when the player turned colours off.
     */
    public static int tint(int colour){
        return colourful ? colour : TEXT_MUTED;
    }

    /**
     * A sprite under {@code assets/papyrus/textures/gui/sprites/}.
     */
    public static ResourceLocation sprite(String path){
        return ResourceLocation.fromNamespaceAndPath(Papyrus.MODID, path);
    }
}
