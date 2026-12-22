package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws the icons of {@link Theme} from small bitmaps with plain fills, so the screens need no icon textures. An
 * identifier of another mod that isn't one of the built-in icons is drawn as a GUI sprite instead, so a resource pack
 * can still supply its own.
 */
public final class Icons {

    /**
     * The width and height of the built-in bitmaps.
     */
    public static final int GRID = 12;

    private static final Map<ResourceLocation,String[]> BITMAPS = new HashMap<>();
    private static final Map<ResourceLocation,float[]> CENTERS = new HashMap<>();

    static {
        String[] undo = {
            "............",
            "...#........",
            "..##........",
            ".##########.",
            "..##.......#",
            "...#.......#",
            "...........#",
            "..........#.",
            ".....#####..",
        };
        BITMAPS.put(Theme.ICON_UNDO, undo);
        BITMAPS.put(Theme.ICON_REDO, mirror(undo));
        BITMAPS.put(Theme.ICON_RESET, new String[]{
            ".#..####....",
            ".#.#....##..",
            ".##.......#.",
            ".####......#",
            "...........#",
            "...........#",
            ".#.........#",
            "..#.......#.",
            "...##...##..",
            ".....###....",
        });
        // A power sign, so it doesn't look like the reset button beside it
        BITMAPS.put(Theme.ICON_RESTART, new String[]{
            ".....##.....",
            ".....##.....",
            "..##.##.##..",
            ".##..##..##.",
            ".#...##...#.",
            ".#...##...#.",
            ".#........#.",
            ".#........#.",
            ".##......##.",
            "..###..###..",
            "....####....",
        });
        BITMAPS.put(Theme.ICON_WORLD, new String[]{
            "............",
            "....####....",
            "..##.##.##..",
            "..#..##..#..",
            ".#...##...#.",
            ".##########.",
            ".##########.",
            ".#...##...#.",
            "..#..##..#..",
            "..##.##.##..",
            "....####....",
            "............",
        });
        BITMAPS.put(Theme.ICON_REJOIN, new String[]{
            "............",
            "..#####.....",
            "..#.........",
            "..#....#....",
            "..#....##...",
            "..#.#######.",
            "..#.#######.",
            "..#....##...",
            "..#....#....",
            "..#.........",
            "..#####.....",
        });
        BITMAPS.put(Theme.ICON_LOCK, new String[]{
            "...######...",
            "..##....##..",
            "..#......#..",
            "..#......#..",
            ".##########.",
            ".##########.",
            ".####..####.",
            ".####..####.",
            ".####..####.",
            ".##########.",
            ".##########.",
        });
        BITMAPS.put(Theme.ICON_INFO, new String[]{
            "...######...",
            "..#......#..",
            ".#...##...#.",
            ".#........#.",
            ".#...##...#.",
            ".#...##...#.",
            ".#...##...#.",
            ".#...##...#.",
            ".#...##...#.",
            "..#......#..",
            "...######...",
        });
        BITMAPS.put(Theme.ICON_SEARCH, new String[]{
            "..####......",
            ".#....#.....",
            "#......#....",
            "#......#....",
            "#......#....",
            ".#....#.....",
            "..####.#....",
            ".......##...",
            "........##..",
            ".........##.",
            "..........#.",
        });
        BITMAPS.put(Theme.ICON_WARNING, new String[]{
            ".....##.....",
            ".....##.....",
            "....####....",
            "....#..#....",
            "...#.##.#...",
            "...#.##.#...",
            "..#..##..#..",
            "..#......#..",
            ".#...##...#.",
            ".##########.",
        });
        BITMAPS.put(Theme.ICON_DRAG, new String[]{
            "............",
            "............",
            "...##..##...",
            "...##..##...",
            "............",
            "...##..##...",
            "...##..##...",
            "............",
            "...##..##...",
            "...##..##...",
        });
        BITMAPS.put(Theme.ICON_ADD, new String[]{
            "............",
            "............",
            ".....##.....",
            ".....##.....",
            ".....##.....",
            "..########..",
            "..########..",
            ".....##.....",
            ".....##.....",
            ".....##.....",
        });
        BITMAPS.put(Theme.ICON_REMOVE, new String[]{
            "............",
            "............",
            "............",
            "............",
            "............",
            "..########..",
            "..########..",
        });
        BITMAPS.put(Theme.ICON_EDIT, new String[]{
            "............",
            "........##..",
            ".......####.",
            "......####..",
            ".....####...",
            "....####....",
            "...####.....",
            "..####......",
            "..###.......",
            "..#.........",
        });
        BITMAPS.put(Theme.ICON_CHECK, new String[]{
            "............",
            "............",
            "..........#.",
            ".........##.",
            "........##..",
            ".#.....##...",
            ".##...##....",
            "..##.##.....",
            "...###......",
            "....#.......",
        });
        BITMAPS.put(Theme.ICON_CLOSE, new String[]{
            "............",
            ".##......##.",
            "..##....##..",
            "...##..##...",
            "....####....",
            ".....##.....",
            ".....##.....",
            "....####....",
            "...##..##...",
            "..##....##..",
            ".##......##.",
        });
        BITMAPS.put(Theme.ICON_CHEVRON_RIGHT, new String[]{
            "............",
            "............",
            "...##.......",
            "....##......",
            ".....##.....",
            "......##....",
            ".....##.....",
            "....##......",
            "...##.......",
        });
        BITMAPS.put(Theme.ICON_CHEVRON_DOWN, new String[]{
            "............",
            "............",
            "............",
            "..##....##..",
            "...##..##...",
            "....####....",
            ".....##.....",
        });
        BITMAPS.put(Theme.ICON_MENU, new String[]{
            "............",
            "............",
            "..########..",
            "..########..",
            "............",
            "..########..",
            "..########..",
            "............",
            "..########..",
            "..########..",
        });
        BITMAPS.put(Theme.PAPYRUS_ICON, new String[]{
            "............",
            "..########..",
            "..#......#..",
            "..#.####.#..",
            "..#......#..",
            "..#.####.#..",
            "..#......#..",
            "..#.####.#..",
            "..#......#..",
            "..########..",
        });
        // These keep to rows and columns 1 to 9, so they are whole both at size 9 and at size 12
        BITMAPS.put(Theme.ICON_ADVANCED, new String[]{
            "............",
            "............",
            "...##.......",
            ".#########..",
            "...##.......",
            "............",
            "......##....",
            ".#########..",
            "......##....",
        });
        BITMAPS.put(Theme.ICON_FILTER, new String[]{
            "............",
            "............",
            ".#########..",
            "..#######...",
            "...#####....",
            "....###.....",
            "....###.....",
            "....###.....",
            "....##......",
        });
        BITMAPS.put(Theme.ICON_EYE, new String[]{
            "............",
            "............",
            "...#####....",
            "..#.....#...",
            ".#..###..#..",
            ".#..###..#..",
            ".#..###..#..",
            "..#.....#...",
            "...#####....",
        });
        BITMAPS.put(Theme.ICON_EYE_OFF, new String[]{
            "............",
            ".#..........",
            "..######....",
            "..##....#...",
            ".#..#....#..",
            ".#...#...#..",
            ".#....#..#..",
            "..#....##...",
            "...######...",
            ".........#..",
        });
        BITMAPS.put(Theme.ICON_RESET_ALL, new String[]{
            "............",
            "...#........",
            "..#######...",
            "...#.....#..",
            ".........#..",
            ".......##...",
            "............",
            ".#.#######..",
            "............",
            ".#.#######..",
        });
    }

    private Icons(){
    }

    /**
     * Whether the identifier is an icon drawn from a built-in bitmap.
     */
    public static boolean isBuiltIn(ResourceLocation icon){
        return BITMAPS.containsKey(icon);
    }

    /**
     * Draws the icon centered in the square at the position. Built-in icons are drawn from their bitmap in the colour,
     * at whole multiples of its size; other identifiers are drawn as a GUI sprite tinted with the colour.
     */
    public static void draw(DrawContext context, ResourceLocation icon, int x, int y, int size, int colour){
        String[] bitmap = BITMAPS.get(icon);
        if(bitmap != null){
            float[] center = CENTERS.computeIfAbsent(icon, key -> center(bitmap));
            int scale = scale(size);
            int offset = (size - GRID * scale) / 2;
            context.pushTransform();
            context.translate(size / 2f - offset - center[0] * scale, size / 2f - offset - center[1] * scale);
            drawBitmap(context::fill, icon, x, y, size, colour);
            context.popTransform();
            return;
        }
        // An icon of Papyrus has no texture, so one without a bitmap is left out rather than drawn as the missing texture
        if(!Papyrus.MODID.equals(icon.getNamespace()))
            context.sprite(icon, x, y, size, size, colour);
    }

    /**
     * Something that fills rectangles, so the bitmaps can also be drawn where there is no {@link DrawContext}.
     */
    @FunctionalInterface
    public interface FillTarget {

        void fill(int x, int y, int width, int height, int colour);
    }

    /**
     * Draws a built-in icon like {@link #draw}, through the fills of the target.
     *
     * @return whether the identifier is a built-in icon; nothing is drawn otherwise
     */
    public static boolean drawBitmap(FillTarget target, ResourceLocation icon, int x, int y, int size, int colour){
        String[] bitmap = BITMAPS.get(icon);
        if(bitmap == null)
            return false;
        int scale = scale(size);
        int offset = (size - GRID * scale) / 2;
        for(int row = 0; row < bitmap.length && row < GRID; row++){
            String line = bitmap[row];
            int column = 0;
            while(column < line.length() && column < GRID){
                if(line.charAt(column) != '#'){
                    column++;
                    continue;
                }
                int start = column;
                while(column < line.length() && column < GRID && line.charAt(column) == '#')
                    column++;
                target.fill(x + offset + start * scale, y + offset + row * scale, (column - start) * scale, scale, colour);
            }
        }
        return true;
    }

    private static int scale(int size){
        return Math.max(1, size / (GRID + 4));
    }

    /**
     * The middle of the filled part of a bitmap, which not every bitmap has in the middle of its grid.
     */
    private static float[] center(String[] bitmap){
        int left = GRID, right = 0, top = GRID, bottom = 0;
        for(int row = 0; row < bitmap.length && row < GRID; row++){
            int first = bitmap[row].indexOf('#');
            if(first < 0)
                continue;
            left = Math.min(left, first);
            right = Math.max(right, bitmap[row].lastIndexOf('#') + 1);
            top = Math.min(top, row);
            bottom = row + 1;
        }
        return right > left ? new float[]{(left + right) / 2f, (top + bottom) / 2f} : new float[]{GRID / 2f, GRID / 2f};
    }

    private static String[] mirror(String[] bitmap){
        String[] result = new String[bitmap.length];
        for(int i = 0; i < bitmap.length; i++)
            result[i] = new StringBuilder(bitmap[i]).reverse().toString();
        return result;
    }
}
