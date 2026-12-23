package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.OtherModScreen;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import com.supermartijn642.papyrus.core.screen.widget.ScrollPanel;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ModListPageTest {

    private final List<String> opened = new ArrayList<>();
    private final FakeScreenPlatform platform = new FakeScreenPlatform() {
        @Override
        public Message openOtherModScreen(String modid){
            ModListPageTest.this.opened.add(modid);
            return null;
        }
    };

    private static MouseInput click(double x, double y){
        return new MouseInput(x, y, 0, 0);
    }

    private static KeyInput key(int key){
        return new KeyInput(key, 0, 0);
    }

    /**
     * The headings and cards, in the scroll panel that is the third child.
     */
    private static List<? extends Widget> parts(ModListPage page){
        return ((ContainerWidget)((ScrollPanel)page.getChildren().get(2)).getContent()).getChildren();
    }

    private static ModListModel others(String... modids){
        List<OtherModScreen> screens = new ArrayList<>();
        for(String modid : modids)
            screens.add(new OtherModScreen(modid, modid));
        return new ModListModel(List.of(), screens, true, modid -> modid, modid -> 0);
    }

    @Test
    public void clicksReachTheCardsAndTheCloseButton(){
        ModListPage page = new ModListPage(others("extra"), this.platform);
        ScreenRoot root = new ScreenRoot(this.platform, Message.literal("Test"), page);
        root.init(400, 300);

        // The group heading comes first, then the card of the mod
        Rect card = parts(page).get(1).getBounds();
        assertTrue(root.mouseClicked(click(card.x() + 10, card.y() + 10), false));
        root.mouseReleased(click(card.x() + 10, card.y() + 10));
        assertEquals(List.of("extra"), this.opened);

        Rect close = page.getChildren().get(1).getBounds();
        assertTrue(root.mouseClicked(click(close.x() + 5, close.y() + 5), false));
        root.mouseReleased(click(close.x() + 5, close.y() + 5));
        assertEquals(List.of(root), this.platform.closed);
    }

    @Test
    public void arrowKeysMoveThroughTheGridAndEnterOpens(){
        ModListPage page = new ModListPage(others("a", "b", "c"), this.platform);
        ScreenRoot root = new ScreenRoot(this.platform, Message.literal("Test"), page);
        root.init(400, 300);
        root.tick();

        // Two columns: a and b next to each other, c below a
        assertTrue(root.keyPressed(key(Keys.DOWN)));
        assertSame(parts(page).get(1), root.getFocus());
        root.keyPressed(key(Keys.RIGHT));
        assertSame(parts(page).get(2), root.getFocus());
        root.keyPressed(key(Keys.DOWN));
        assertSame(parts(page).get(3), root.getFocus());
        root.keyPressed(key(Keys.UP));
        assertSame(parts(page).get(1), root.getFocus());
        root.keyPressed(key(Keys.ENTER));
        assertEquals(List.of("a"), this.opened);
        root.keyPressed(key(Keys.UP));
        assertSame(page.getChildren().get(0), root.getFocus());
    }

    @Test
    public void theCountsAreReadAgainWhenTheListShowsAgain(){
        int[] count = {3};
        ModListModel model = new ModListModel(List.of("create"), List.of(), true, modid -> modid, modid -> count[0]);
        ModListPage page = new ModListPage(model, this.platform);
        ScreenRoot root = new ScreenRoot(this.platform, Message.literal("Test"), page);
        root.init(400, 300);
        assertEquals(3, model.getPapyrusEntries().get(0).notDefault());
        // A config screen opened over the list and saved changes
        root.removed();
        count[0] = 0;
        root.init(400, 300);
        assertEquals(0, model.getPapyrusEntries().get(0).notDefault());
    }
}
