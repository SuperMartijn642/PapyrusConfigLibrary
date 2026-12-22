package com.supermartijn642.papyrus.client;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.Messages;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.util.Util;

/**
 * The game screen showing a {@link ScreenRoot}: forwards init, ticks, frames, input and narration to it, converting
 * the game's input records into Papyrus's ({@code ScreenInputs}). Escape goes to the root, which runs its close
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

    private final ScreenRoot root;
    private final Screen parent;
    private int mouseX, mouseY;
    /**
     * Whether the game's text input is on for the focused widget.
     */
    private boolean textInput;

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
    public void extractRenderState(GuiGraphicsExtractor graphics){
        this.mouseX = graphics.mouseX();
        this.mouseY = graphics.mouseY();
        this.root.getScreenClock().setMode(PapyrusConfig.ANIMATIONS.get());
        GuiGraphicsDrawContext context = new GuiGraphicsDrawContext(graphics, new FontTextMetrics(this.font), this.root.getClock());
        this.root.render(context, this.mouseX, this.mouseY, graphics.deltaTracker().getGameTimeDeltaTicks(), Util.getMillis());
        context.drawTooltip();
        Widget focus = this.root.getFocus();
        this.setTextInput(focus != null && focus.takesText());
    }

    /**
     * The game only allows input methods while text input is on, so it is switched along with the focus.
     */
    private void setTextInput(boolean textInput){
        if(textInput != this.textInput){
            this.textInput = textInput;
            this.minecraft.onTextInputFocusChange(this, textInput);
        }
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
    public boolean keyPressed(KeyEvent event){
        return this.root.keyPressed(ScreenInputs.key(event));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick){
        return this.root.mouseClicked(ScreenInputs.mouse(event), doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event){
        return this.root.mouseReleased(ScreenInputs.mouse(event));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY){
        return this.root.mouseDragged(ScreenInputs.mouse(event), dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        return this.root.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(CharacterEvent event){
        if(!StringUtil.isAllowedChatCharacter(event.codepoint()))
            return false;
        return this.root.charTyped(ScreenInputs.character(event));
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
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public void removed(){
        this.setTextInput(false);
        this.root.removed();
    }
}
