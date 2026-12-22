package com.supermartijn642.papyrus.core.screen.widget;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class IconsTest {

    private static List<Identifier> papyrusIcons() throws IllegalAccessException{
        List<Identifier> icons = new ArrayList<>();
        for(Field field : Theme.class.getDeclaredFields()){
            if(!Modifier.isStatic(field.getModifiers()) || field.getType() != Identifier.class)
                continue;
            if(field.getName().equals("PAPYRUS_ICON") || field.getName().startsWith("ICON_"))
                icons.add((Identifier)field.get(null));
        }
        return icons;
    }

    @Test
    public void everyIconOfTheThemeHasABitmap() throws IllegalAccessException{
        List<Identifier> icons = papyrusIcons();
        assertTrue(icons.size() >= 19, "The icons of the theme weren't found");
        for(Identifier icon : icons){
            List<int[]> fills = new ArrayList<>();
            assertTrue(Icons.drawBitmap((x, y, width, height, colour) -> fills.add(new int[]{x, y, width, height, colour}), icon, 0, 0, Icons.GRID,
                0xFFFFFFFF), icon + " has no bitmap");
            assertFalse(fills.isEmpty(), icon + " draws nothing");
        }
    }

    @Test
    public void bitmapsStayInsideTheirArea() throws IllegalAccessException{
        for(Identifier icon : papyrusIcons()){
            Icons.drawBitmap((x, y, width, height, colour) -> {
                assertTrue(x >= 0 && y >= 0 && x + width <= Icons.GRID && y + height <= Icons.GRID, icon + " draws outside its area");
            }, icon, 0, 0, Icons.GRID, 0xFFFFFFFF);
        }
    }

    @Test
    public void newIconsAreWholeAtSmallSizes(){
        for(Identifier icon : List.of(Theme.ICON_ADVANCED, Theme.ICON_FILTER, Theme.ICON_EYE, Theme.ICON_EYE_OFF, Theme.ICON_RESET_ALL)){
            for(int size : new int[]{9, 12}){
                Icons.drawBitmap((x, y, width, height, colour) -> assertTrue(x >= 0 && y >= 0 && x + width <= size && y + height <= size,
                    icon + " is cut off at size " + size), icon, 0, 0, size, 0xFFFFFFFF);
            }
        }
    }

    @Test
    public void bitmapsAreCenteredAndKeepTheColour(){
        List<int[]> fills = new ArrayList<>();
        Icons.drawBitmap((x, y, width, height, colour) -> fills.add(new int[]{x, y, width, height, colour}), Theme.ICON_CHECK, 10, 20, 16, 0xFF123456);
        assertFalse(fills.isEmpty());
        for(int[] fill : fills){
            assertEquals(0xFF123456, fill[4]);
            assertTrue(fill[0] >= 10 && fill[0] + fill[2] <= 26);
            assertTrue(fill[1] >= 20 && fill[1] + fill[3] <= 36);
        }
    }

    @Test
    public void otherIdentifiersAreNotBuiltIn(){
        List<int[]> fills = new ArrayList<>();
        assertFalse(Icons.drawBitmap((x, y, width, height, colour) -> fills.add(new int[0]), Identifier.parse("minecraft:icon/accessibility"), 0, 0, 12,
            0xFFFFFFFF));
        assertFalse(Icons.drawBitmap((x, y, width, height, colour) -> fills.add(new int[0]), Identifier.parse("papyrus:icon/missing"), 0, 0, 12,
            0xFFFFFFFF));
        assertTrue(fills.isEmpty());
    }
}
