package com.supermartijn642.papyrus.client;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.core.Messages;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;

/**
 * The game screen showing a {@link ScreenRoot}: forwards init, ticks, frames, input and narration to it, converting
 * the game's input values into Papyrus's records ({@code ScreenInputs}). Escape goes to the root, which runs its close
 * handler at the base; {@link #onClose()} returns to the parent screen.
 */
public class PapyrusScreen extends Screen {

    private static final Narration IGNORED_NARRATION = new Narration() {
        @Override
        public void title(Message message){
        }

        @Override
        public void position(Message message){
        }

        @Override
        public void hint(Message message){
        }

        @Override
        public void usage(Message message){
        }
    };

    private static final long DOUBLE_CLICK_MILLIS = 250;

    private static long lastClickTime;
    private static int lastClickButton;

    private final ScreenRoot root;
    private final Screen parent;
    private int mouseX, mouseY;
    private char highSurrogate;

    private PapyrusScreen(ScreenRoot root, Screen parent){
        super(Messages.toComponent(root.getTitle()));
        this.root = root;
        this.parent = parent;
    }

    /**
     * @param parent the screen to return to, or null for none
     */
    public static PapyrusScreen create(ScreenRoot root, Screen parent){
        return new PapyrusScreen(root, parent);
    }

    public ScreenRoot getRoot(){
        return this.root;
    }

    public Screen getParent(){
        return this.parent;
    }

    @Override
    protected void init(){
        // Resizing runs init again through repositionElements, so the root is told the new size every time
        this.root.init(this.width, this.height);
    }

    @Override
    public boolean shouldCloseOnEsc(){
        // Escape goes to the root, which closes the top layer first
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick){
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.root.getScreenClock().setMode(PapyrusConfig.ANIMATIONS.get());
        // The game draws the background as part of the screen's own drawing here
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        GuiGraphicsDrawContext context = new GuiGraphicsDrawContext(graphics, new FontTextMetrics(this.font), this.root.getClock());
        this.root.render(context, mouseX, mouseY, partialTick, Util.getMillis());
        context.drawTooltip();
    }

    @Override
    public void tick(){
        this.root.tick();
        if(this.root.takeNarrationRequest() != null){
            if(this.minecraft.getNarrator().isActive())
                this.triggerImmediateNarration(true);
            else
                this.root.narrate(IGNORED_NARRATION, this.mouseX, this.mouseY);
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers){
        return this.root.keyPressed(ScreenInputs.key(key, scanCode, modifiers));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button){
        // The game doesn't tell about double clicks here, so they are counted like the game counts them
        long time = Util.getMillis();
        boolean doubleClick = time - lastClickTime < DOUBLE_CLICK_MILLIS && lastClickButton == button;
        boolean handled = this.root.mouseClicked(ScreenInputs.mouse(mouseX, mouseY, button), doubleClick);
        if(handled){
            lastClickTime = time;
            lastClickButton = button;
        }
        return handled;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button){
        return this.root.mouseReleased(ScreenInputs.mouse(mouseX, mouseY, button));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY){
        return this.root.mouseDragged(ScreenInputs.mouse(mouseX, mouseY, button), dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        return this.root.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(char character, int modifiers){
        if(!StringUtil.isAllowedChatCharacter(character))
            return false;
        // A character outside the basic plane arrives as two calls, one for each half
        if(Character.isHighSurrogate(character)){
            this.highSurrogate = character;
            return true;
        }
        int codePoint = Character.isLowSurrogate(character) && this.highSurrogate != 0 ? Character.toCodePoint(this.highSurrogate, character) : character;
        this.highSurrogate = 0;
        return this.root.charTyped(ScreenInputs.character(codePoint, modifiers));
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output){
        output.add(NarratedElementType.TITLE, this.getNarrationMessage());
        if(this.root.getNarratedWidget(this.mouseX, this.mouseY) == null)
            return;
        output.add(NarratedElementType.USAGE, Component.translatable("narrator.screen.usage"));
        NarrationElementOutput nested = output.nest();
        this.root.narrate(new Narration() {
            @Override
            public void title(Message message){
                nested.add(NarratedElementType.TITLE, Messages.toComponent(message));
            }

            @Override
            public void position(Message message){
                nested.add(NarratedElementType.POSITION, Messages.toComponent(message));
            }

            @Override
            public void hint(Message message){
                nested.add(NarratedElementType.HINT, Messages.toComponent(message));
            }

            @Override
            public void usage(Message message){
                nested.add(NarratedElementType.USAGE, Messages.toComponent(message));
            }
        }, this.mouseX, this.mouseY);
    }

    @Override
    public void onClose(){
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public void removed(){
        this.root.removed();
    }
}
