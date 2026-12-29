package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.EditorFactory;
import com.supermartijn642.papyrus.api.screen.editor.ValueEditor;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.IntRange;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.FakeDrawContext;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Uses the cells of a table category on the config screen.
 */
public class TablePageTest extends CoreTestBase {

    /**
     * A type whose editor needs the screen to say how wide it is.
     */
    private static final class MeasuringType implements ValueType<String> {

        @Override
        public String getId(){
            return "test:measuring";
        }

        @Override
        public ConfigElement write(String value){
            return ConfigElement.of(value);
        }

        @Override
        public String read(ConfigElement element) throws InvalidValueException{
            return element.asString();
        }

        @Override
        public void encode(String value, PapyrusBuffer buffer){
            buffer.writeString(value);
        }

        @Override
        public String decode(PapyrusBuffer buffer) throws InvalidValueException{
            return buffer.readString();
        }

        @Override
        public String toText(String value){
            return value;
        }

        @Override
        public String parseText(String text){
            return text;
        }

        @Override
        public EditorFactory<String> getEditor(){
            return context -> new MeasuringEditor();
        }
    }

    private static final class MeasuringEditor extends WidgetBase implements ValueEditor<String> {

        @Override
        public void showValue(String value){
        }

        @Override
        public int getPreferredWidth(){
            return this.getContext().getText().width("measured");
        }

        @Override
        public int getPreferredHeight(int width){
            return 16;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            context.text("measured", this.getBounds().x(), this.getBounds().y(), 0xffffffff, false);
        }
    }

    private final FakeScreenPlatform screenPlatform = new FakeScreenPlatform();
    private long millis = 1000;

    private FakeDrawContext render(ScreenRoot root, int width, int height){
        FakeDrawContext context = null;
        for(int i = 0; i < 10; i++){
            this.millis += 50;
            context = new FakeDrawContext(this.screenPlatform.getText(), root.getClock(), width, height);
            root.tick();
            root.render(context, 0, 0, 0, this.millis);
            context.assertClosed();
        }
        return context;
    }

    @SuppressWarnings("unchecked")
    private static <T> ValueEdit<T> edit(ScreenRoot root, ConfigValue<T> value){
        return ((ConfigScreenPage)root.getBase()).getSession().getEdit((ValueImpl<T,?>)value);
    }

    private static void type(ScreenRoot root, String text){
        for(char character : text.toCharArray())
            root.charTyped(new CharInput(character, 0));
    }

    @Test
    public void typingGoesOnWhenOtherCellsAreRemade(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.push("machines").table();
        builder.push("basic");
        ConfigValue<String> name = builder.stringValue("name").defaultValue("alpha");
        ConfigValue<Boolean> enabled = builder.booleanValue("enabled").defaultValue(true);
        builder.intValue("speed").defaultValue(3).condition(Condition.value(enabled));
        builder.pop();
        builder.pop();
        builder.build();

        ScreenRoot root = ConfigScreenPage.createRoot("testmod", this.screenPlatform);
        root.init(640, 360);
        this.render(root, 640, 360);
        for(int i = 0; i < 30 && !(root.getFocus() instanceof TextField field && field.getText().equals("alpha")); i++)
            root.keyPressed(new KeyInput(Keys.TAB, 0, 0));
        assertInstanceOf(TextField.class, root.getFocus());
        root.keyPressed(new KeyInput(Keys.END, 0, 0));
        type(root, "b");

        // Greys out the speed beside it
        edit(root, enabled).setValue(false);
        this.render(root, 640, 360);
        type(root, "c");
        assertEquals("alphabc", edit(root, name).getValue());

        // The narrow window has the small editors
        root.init(320, 240);
        this.render(root, 320, 240);
        assertInstanceOf(TextField.class, root.getFocus());
        root.keyPressed(new KeyInput(Keys.END, 0, 0));
        type(root, "d");
        assertEquals("alphabcd", edit(root, name).getValue());
        root.removed();
    }

    private static TextField focusField(ScreenRoot root, String text){
        for(int i = 0; i < 100; i++){
            if(root.getFocus() instanceof TextField field && field.getText().equals(text))
                return field;
            root.keyPressed(new KeyInput(Keys.TAB, 0, 0));
        }
        return fail("No field with '" + text + "'");
    }

    @Test
    public void typingInTheSecondFieldGoesOnWhenTheTableTurnsIntoRows(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.push("loot").table();
        builder.push("zombie");
        ConfigValue<IntRange> amount = builder.intRangeValue("amount", 0, 100000000).defaultValue(new IntRange(4, 70));
        builder.stringValue("item").defaultValue("bone");
        builder.pop();
        builder.pop();
        builder.build();

        ScreenRoot root = ConfigScreenPage.createRoot("testmod", this.screenPlatform);
        root.init(640, 360);
        this.render(root, 640, 360);
        TextField field = focusField(root, "70");
        for(int width : new int[]{320, 640}){
            root.init(width, width * 9 / 16);
            this.render(root, width, width * 9 / 16);
            TextField now = assertInstanceOf(TextField.class, root.getFocus());
            assertNotSame(field, now);
            field = now;
            root.keyPressed(new KeyInput(Keys.END, 0, 0));
            type(root, "5");
        }
        assertEquals(new IntRange(4, 7055), edit(root, amount).getValue());
        root.removed();
    }

    @Test
    public void theFocusedSettingStaysInViewInASmallerWindow(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        for(int i = 0; i < 12; i++)
            builder.stringValue("setting" + i).defaultValue("text" + i).comment("A description that takes a few lines when there is little room beside it");
        builder.build();

        ScreenRoot root = ConfigScreenPage.createRoot("testmod", this.screenPlatform);
        root.init(1280, 720);
        this.render(root, 1280, 720);
        TextField field = focusField(root, "text9");
        root.init(320, 240);
        this.render(root, 320, 240);
        assertSame(field, root.getFocus());
        Rect area = root.getBoundsOnScreen(field);
        assertTrue(area.y() >= 0 && area.bottom() <= 240, "The field is at " + area);
        root.removed();
    }

    @Test
    public void editorsOfModsCanMeasureWithTheScreen(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.push("machines").table();
        builder.push("basic");
        builder.value("own", new MeasuringType()).defaultValue("");
        builder.pop();
        builder.pop();
        builder.build();

        ScreenRoot root = ConfigScreenPage.createRoot("testmod", this.screenPlatform);
        root.init(640, 360);
        assertTrue(this.render(root, 640, 360).texts.contains("measured"));
        root.removed();
    }
}
