package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.preview.PreviewFactory;
import com.supermartijn642.papyrus.api.screen.preview.ValuePreviewContext;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.CategoryImpl;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.preview.BuiltinPreviews;
import com.supermartijn642.papyrus.core.screen.preview.CaptionedPreview;
import com.supermartijn642.papyrus.core.screen.preview.EditPreviewContext;
import com.supermartijn642.papyrus.core.screen.preview.SessionPreviewContext;
import com.supermartijn642.papyrus.core.screen.root.FocusManager;
import com.supermartijn642.papyrus.core.screen.root.NarrationFrame;
import com.supermartijn642.papyrus.core.screen.root.NarrationRecord;
import com.supermartijn642.papyrus.core.screen.root.OwnOutline;
import com.supermartijn642.papyrus.core.screen.root.ScrollHolder;
import com.supermartijn642.papyrus.core.screen.widget.Button;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * A box with the preview of a value or section. Previews come from mods, so one that throws is logged and left out from
 * then on, and the next preview that fits is shown instead.
 */
final class PreviewHost extends WidgetBase implements NarrationFrame, ScrollHolder {

    /**
     * The space between the edge of the box and the preview.
     */
    static final int PADDING = 4;
    private static final int HEIGHT_MILLIS = 180, FADE_MILLIS = 260;

    private final ConfigScreenPage page;
    private final AnimatedValue height = new AnimatedValue(0, HEIGHT_MILLIS, false);
    private final AnimatedValue fade = new AnimatedValue(1, FADE_MILLIS, true);
    // The previews made so far, by the value or section they are of
    private final Map<Object,Widget> created = new HashMap<>();
    private Object target;
    private Widget shown;
    private int contentHeight;
    private boolean arriving;
    // Whether the mouse button that went down in the preview is still held
    private boolean pressed;

    PreviewHost(ConfigScreenPage page){
        this.page = page;
    }

    /**
     * What can be shown for a value: its own preview, otherwise that of the closest section around it with one.
     */
    static List<Object> targetsOf(ValueEdit<?> edit){
        List<Object> targets = new ArrayList<>();
        targets.add(edit);
        addSections(targets, edit.getConfigValue().getCategory());
        return targets;
    }

    /**
     * What can be shown for a section: its own preview, otherwise that of the closest section around it with one.
     */
    static List<Object> targetsOf(SectionNode section){
        List<Object> targets = new ArrayList<>();
        if(section != null)
            addSections(targets, section.getCategory());
        return targets;
    }

    private static void addSections(List<Object> targets, CategoryImpl category){
        for(; category != null; category = category.getParent())
            targets.add(category);
    }

    private static boolean hasFactory(Object target){
        return target instanceof ValueEdit<?> edit ? factoryOf(edit) != null : ((CategoryImpl)target).getPreview() != null;
    }

    private static <T> PreviewFactory<? super ValuePreviewContext<T>> factoryOf(ValueEdit<T> edit){
        PreviewFactory<? super ValuePreviewContext<T>> own = edit.getConfigValue().getPreview();
        return own != null ? own : BuiltinPreviews.forType(edit.getType());
    }

    private <T> Widget create(ValueEdit<T> edit){
        return factoryOf(edit).create(new EditPreviewContext<>(edit, this::getSelected));
    }

    private ConfigValue<?> getSelected(){
        ValueEdit<?> selected = this.page.getSelected();
        return selected == null ? null : selected.getConfigValue();
    }

    /**
     * Shows the first of the targets that has a preview, or nothing when none has. A preview the keyboard is in stays.
     */
    void show(List<Object> targets){
        if(this.hasKeyboardFocus())
            return;
        for(Object candidate : targets){
            if(!hasFactory(candidate) || this.page.isWithoutPreview(candidate))
                continue;
            if(candidate == this.target)
                return;
            Widget widget = this.created.get(candidate);
            if(widget == null){
                try{
                    widget = candidate instanceof ValueEdit<?> edit ? this.create(edit)
                        : ((CategoryImpl)candidate).getPreview().create(new SessionPreviewContext(this.page.getSession(), this::getSelected));
                }catch(Exception | LinkageError e){
                    this.logFailure(candidate, e);
                }
                if(widget == null){
                    this.page.setWithoutPreview(candidate);
                    continue;
                }
                this.created.put(candidate, widget);
            }
            this.replace(candidate, widget);
            if(this.shown != null)
                return;
        }
        this.replace(null, null);
    }

    private void replace(Object target, Widget widget){
        Widget old = this.shown;
        Object oldTarget = this.target;
        this.target = target;
        this.shown = widget;
        this.arriving = widget != null;
        this.pressed = false;
        if(this.getContext() == null)
            return;
        if(old != null){
            try{
                old.detach();
            }catch(Exception | LinkageError e){
                this.logFailure(oldTarget, e);
                this.page.setWithoutPreview(oldTarget);
            }
        }
        if(widget != null)
            this.guard(() -> {
                widget.attach(this.getContext());
                return true;
            });
    }

    boolean isEmpty(){
        return this.shown == null;
    }

    /**
     * Whether the keyboard moved the focus to something in the preview.
     */
    boolean hasKeyboardFocus(){
        ScreenContext context = this.getContext();
        return context != null && this.shown != null && context.isKeyboardFocus()
            && !FocusManager.getPath(this.shown, context.getFocus()).isEmpty();
    }

    /**
     * The height of the box the preview asks for, within the limits, or 0 without a preview.
     */
    int getWantedHeight(int width, int minimum, int maximum){
        if(this.shown == null)
            return 0;
        int[] wanted = new int[1];
        this.guard(() -> {
            wanted[0] = this.shown.getPreferredHeight(Math.max(0, width - 2 * PADDING)) + 2 * PADDING;
            return true;
        });
        return this.shown == null ? 0 : Math.max(minimum, Math.min(maximum, wanted[0]));
    }

    /**
     * Moves the height of the box towards the wanted one.
     *
     * @return the height to draw the box with
     */
    int animateHeight(int wanted, AnimationClock clock, boolean jump){
        if(wanted > 0)
            this.contentHeight = wanted;
        if(jump)
            this.height.jump(wanted);
        else
            this.height.set(wanted, clock);
        return Math.round(this.height.get(clock));
    }

    @Override
    public int getPreferredWidth(){
        return 0;
    }

    @Override
    public int getPreferredHeight(int width){
        return this.contentHeight;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        if(bounds.width() <= 2 * PADDING || bounds.height() <= 2)
            return;
        int radius = Math.min(Theme.RADIUS, bounds.height() / 2);
        Shapes.round(context, bounds, radius, Theme.WELL);
        if(this.shown == null || this.contentHeight <= 2 * PADDING)
            return;
        AnimationClock clock = context.getClock();
        if(this.arriving){
            this.fade.jump(0);
            this.fade.set(1, clock);
            this.arriving = false;
        }
        // The preview has its full size right away, and the box opens over it
        Rect area = new Rect(bounds.x() + PADDING, bounds.y() + PADDING, bounds.width() - 2 * PADDING, this.contentHeight - 2 * PADDING);
        context.pushClip(bounds.inset(1));
        context.pushAlpha(this.fade.get(clock));
        this.guard(() -> {
            if(!area.equals(this.shown.getBounds()))
                this.shown.setBounds(area);
            if(this.shown.isVisible())
                this.shown.render(context, mouseX, mouseY);
            return true;
        });
        context.popAlpha();
        context.popClip();
        if(this.needsOutline())
            Shapes.ring(context, bounds, radius, Theme.FOCUS_OUTLINE);
    }

    /**
     * Whether the focused widget is in the preview and doesn't show that itself.
     */
    private boolean needsOutline(){
        if(!this.hasKeyboardFocus())
            return false;
        Widget focus = this.getContext().getFocus();
        return !(focus instanceof Button || focus instanceof OwnOutline);
    }

    /**
     * Says which preview the focused widget is part of, and reads its caption.
     */
    @Override
    public void narrate(Widget widget, Narration narration){
        NarrationRecord[] told = new NarrationRecord[1];
        boolean read = this.guard(() -> {
            told[0] = NarrationRecord.of(widget);
            told[0].addHint(CaptionedPreview.captionOf(this.shown));
            return true;
        });
        if(!read)
            return;
        Message name = this.nameOfTarget();
        told[0].title(told[0].getTitle() == null ? Message.translatable("papyrus.preview.narration", "Preview of %s", name)
            : Message.translatable("papyrus.preview.narration.part", "Preview of %s, %s", name, told[0].getTitle()));
        told[0].passTo(narration);
    }

    private Message nameOfTarget(){
        if(this.target instanceof ValueEdit<?> edit)
            return edit.getName();
        CategoryImpl category = (CategoryImpl)this.target;
        if(category.getPath().isEmpty())
            return Message.literal(this.page.getModName());
        return Message.translatable("config." + this.page.getSession().getModid() + "." + category.getPath(),
            PapyrusCore.displayName(category.getKey()));
    }

    private boolean guard(BooleanSupplier action){
        if(this.shown == null)
            return false;
        try{
            return action.getAsBoolean();
        }catch(Exception | LinkageError e){
            Object broken = this.target;
            this.logFailure(broken, e);
            this.created.remove(broken);
            this.target = null;
            this.shown = null;
            this.pressed = false;
            this.page.setWithoutPreview(broken);
            return false;
        }
    }

    private void logFailure(Object target, Throwable e){
        String what = target instanceof ValueEdit<?> edit ? "value '" + edit.getConfigValue().getPath() : "section '" + ((CategoryImpl)target).getPath();
        PapyrusCore.LOGGER.error("Failed to show the preview of " + what + "' of mod '" + this.page.getSession().getModid() + "'!", e);
    }

    @Override
    public List<? extends Widget> getChildren(){
        return this.shown == null ? List.of() : List.of(this.shown);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.arriving = this.shown != null;
        this.guard(() -> {
            this.shown.attach(context);
            return true;
        });
    }

    @Override
    public void detach(){
        this.pressed = false;
        this.guard(() -> {
            this.shown.detach();
            return true;
        });
        super.detach();
    }

    @Override
    public void tick(){
        this.guard(() -> {
            this.shown.tick();
            return true;
        });
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        this.pressed = this.isHovered(input.x(), input.y()) && this.guard(() -> this.shown.mouseClicked(input, doubleClick));
        return this.pressed;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        this.pressed = false;
        return this.guard(() -> this.shown.mouseReleased(input));
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.guard(() -> this.shown.mouseDragged(input, dragX, dragY));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        return this.isHovered(mouseX, mouseY) && this.guard(() -> this.shown.mouseScrolled(mouseX, mouseY, scrollX, scrollY));
    }

    @Override
    public boolean holdScroll(double mouseX, double mouseY, double scrollX, double scrollY){
        if(!this.pressed)
            return false;
        this.guard(() -> this.shown.mouseScrolled(mouseX, mouseY, scrollX, scrollY));
        return true;
    }
}
