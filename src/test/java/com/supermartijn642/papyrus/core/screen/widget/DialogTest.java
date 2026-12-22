package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.core.screen.TestWidget;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DialogTest {

    private FakeScreenContext context;
    private DrawContext draw;

    @BeforeEach
    public void setUp(){
        this.context = new FakeScreenContext();
        this.draw = (DrawContext)Proxy.newProxyInstance(DrawContext.class.getClassLoader(), new Class<?>[]{DrawContext.class},
            (proxy, method, args) -> {
                switch(method.getName()){
                    case "getText":
                        return this.context.getText();
                    case "getClock":
                        return this.context.getClock();
                    default:
                }
                Class<?> type = method.getReturnType();
                if(type == boolean.class)
                    return false;
                if(type == int.class)
                    return 0;
                if(type == float.class)
                    return 0f;
                if(type == long.class)
                    return 0L;
                if(type == double.class)
                    return 0d;
                return null;
            });
    }

    private Dialog open(TestWidget body, Button... buttons){
        Dialog dialog = new Dialog(Message.literal("Title"), body, List.of(buttons), 0, () -> {
        });
        dialog.attach(this.context);
        dialog.setBounds(new Rect(0, 0, 400, 150));
        return dialog;
    }

    @Test
    public void aTallBodyScrollsAndTheButtonsStayInsideTheScreen(){
        Button done = new Button(Message.literal("Done"), () -> {
        });
        Dialog dialog = this.open(new TestWidget("body", 200, 1000), done);
        assertTrue(done.getBounds().bottom() <= 150, "The button is below the screen: " + done.getBounds());
        assertTrue(done.getBounds().y() >= 0);
        ScrollPanel view = (ScrollPanel)dialog.getChildren().get(0);
        assertTrue(view.getBounds().height() < 1000);
        assertTrue(view.getBounds().bottom() <= done.getBounds().y());
    }

    @Test
    public void aShortBodyKeepsItsHeight(){
        Button done = new Button(Message.literal("Done"), () -> {
        });
        Dialog dialog = this.open(new TestWidget("body", 200, 30), done);
        assertEquals(30, dialog.getChildren().get(0).getBounds().height());
    }

    @Test
    public void focusTheOpenerSetIsKeptWhenTheDialogFirstDraws(){
        TestWidget field = new TestWidget("field", 100, 10).focusable();
        Button done = new Button(Message.literal("Done"), () -> {
        });
        Dialog dialog = this.open(new TestWidget("body", 200, 30), done);
        this.context.setFocus(field);
        dialog.render(this.draw, 0, 0);
        assertSame(field, this.context.getFocus());
    }

    @Test
    public void buttonsKeepTheirWidthAtTheRightAndTheDefaultIsPrimary(){
        Button done = new Button(Message.literal("Done"), () -> {
        });
        Button cancel = new Button(Message.literal("Cancel"), () -> {
        });
        Dialog dialog = this.open(new TestWidget("body", 200, 30), done, cancel);
        assertTrue(done.isPrimary());
        assertFalse(cancel.isPrimary());
        assertEquals(done.getPreferredWidth(), done.getBounds().width());
        assertEquals(cancel.getPreferredWidth(), cancel.getBounds().width());
        assertTrue(done.getBounds().right() < cancel.getBounds().x());
        assertEquals(dialog.getChildren().get(0).getBounds().right(), cancel.getBounds().right());
    }

    @Test
    public void theDefaultButtonGetsFocusWhenNothingHasIt(){
        Button done = new Button(Message.literal("Done"), () -> {
        });
        Dialog dialog = this.open(new TestWidget("body", 200, 30), done);
        dialog.render(this.draw, 0, 0);
        assertSame(done, this.context.getFocus());
    }
}
