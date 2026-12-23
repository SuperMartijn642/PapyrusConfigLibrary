package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.ArrayList;
import java.util.List;

/**
 * A widget of fixed size that records what happens to it.
 */
public class TestWidget extends WidgetBase {

    public final String name;
    public final int width, minimumWidth, height;
    public boolean focusable;
    public boolean usesClicks, usesKeys;
    public final List<KeyInput> keys = new ArrayList<>();
    public final List<MouseInput> clicks = new ArrayList<>();
    public int attachCount, detachCount, renderCount, tickCount;

    public TestWidget(String name, int width, int height){
        this(name, width, width, height);
    }

    public TestWidget(String name, int width, int minimumWidth, int height){
        this.name = name;
        this.width = width;
        this.minimumWidth = minimumWidth;
        this.height = height;
    }

    public TestWidget focusable(){
        this.focusable = true;
        return this;
    }

    @Override
    public void attach(com.supermartijn642.papyrus.api.screen.ScreenContext context){
        super.attach(context);
        this.attachCount++;
    }

    @Override
    public void detach(){
        super.detach();
        this.detachCount++;
    }

    @Override
    public int getPreferredWidth(){
        return this.width;
    }

    @Override
    public int getMinimumWidth(){
        return this.minimumWidth;
    }

    @Override
    public int getPreferredHeight(int width){
        return this.height;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.renderCount++;
    }

    @Override
    public void tick(){
        this.tickCount++;
    }

    @Override
    public boolean isFocusable(){
        return this.focusable && this.isVisible() && this.isEnabled();
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        this.clicks.add(input);
        return this.usesClicks;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        this.keys.add(input);
        return this.usesKeys;
    }

    @Override
    public String toString(){
        return this.name;
    }
}
