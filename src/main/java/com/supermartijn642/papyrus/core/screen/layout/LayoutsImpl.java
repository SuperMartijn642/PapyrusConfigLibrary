package com.supermartijn642.papyrus.core.screen.layout;

import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The implementations behind {@link com.supermartijn642.papyrus.api.screen.Layouts}.
 */
public final class LayoutsImpl {

    private LayoutsImpl(){
    }

    public static Layout column(int gap){
        return new ColumnLayout(Math.max(0, gap));
    }

    public static Layout row(int gap, int[] growWeights){
        return new RowLayout(Math.max(0, gap), growWeights == null ? new int[0] : growWeights.clone());
    }

    public static Layout grid(int columns, int gapX, int gapY){
        return new GridLayout(Math.max(1, columns), Math.max(0, gapX), Math.max(0, gapY));
    }

    public static Layout stack(){
        return new StackLayout();
    }

    public static Layout padded(Layout layout, int left, int top, int right, int bottom){
        return new PaddedLayout(
            Objects.requireNonNull(layout), Math.max(0, left), Math.max(0, top), Math.max(0, right), Math.max(0, bottom)
        );
    }

    private static List<Widget> visible(List<? extends Widget> children){
        List<Widget> result = new ArrayList<>(children.size());
        for(Widget child : children){
            if(child.isVisible())
                result.add(child);
        }
        return result;
    }

    /**
     * Takes {@code amount} away from the items in proportion to how much each can give, rounding so the parts add up
     * exactly. The amount must not be more than the sum of what the items can give.
     */
    private static int[] share(int[] capacity, int amount){
        int[] result = new int[capacity.length];
        long total = 0;
        for(int value : capacity)
            total += value;
        if(total <= 0 || amount <= 0)
            return result;
        long cumulative = 0, previous = 0;
        for(int i = 0; i < capacity.length; i++){
            cumulative += capacity[i];
            long current = (long)amount * cumulative / total;
            result[i] = (int)(current - previous);
            previous = current;
        }
        return result;
    }

    private static final class ColumnLayout implements Layout {

        private final int gap;

        private ColumnLayout(int gap){
            this.gap = gap;
        }

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            int width = 0;
            for(Widget child : visible(children))
                width = Math.max(width, child.getPreferredWidth());
            return width;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            int width = 0;
            for(Widget child : visible(children))
                width = Math.max(width, child.getMinimumWidth());
            return width;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            List<Widget> visible = visible(children);
            int height = 0;
            for(Widget child : visible)
                height += child.getPreferredHeight(width);
            return height + this.gap * Math.max(0, visible.size() - 1);
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            int y = area.y();
            for(Widget child : visible(children)){
                int height = Math.max(0, child.getPreferredHeight(area.width()));
                child.setBounds(new Rect(area.x(), y, area.width(), height));
                y += height + this.gap;
            }
        }
    }

    private static final class RowLayout implements Layout {

        private final int gap;
        private final int[] weights;

        private RowLayout(int gap, int[] weights){
            this.gap = gap;
            this.weights = weights;
        }

        private int weight(List<? extends Widget> children, Widget child){
            int index = children.indexOf(child);
            return index >= 0 && index < this.weights.length ? Math.max(0, this.weights[index]) : 0;
        }

        /**
         * The width of each visible child when the row has the given width.
         */
        private int[] widths(List<? extends Widget> children, List<Widget> visible, int width){
            int count = visible.size();
            int[] preferred = new int[count], minimum = new int[count], weight = new int[count];
            long totalPreferred = 0;
            long totalWeight = 0;
            for(int i = 0; i < count; i++){
                Widget child = visible.get(i);
                preferred[i] = Math.max(0, child.getPreferredWidth());
                minimum[i] = Math.min(preferred[i], Math.max(0, child.getMinimumWidth()));
                weight[i] = this.weight(children, child);
                totalPreferred += preferred[i];
                totalWeight += weight[i];
            }
            int available = width - this.gap * Math.max(0, count - 1);
            int[] result = preferred.clone();
            if(available >= totalPreferred){
                if(totalWeight > 0){
                    int leftover = (int)(available - totalPreferred);
                    int[] extra = share(weight, leftover);
                    for(int i = 0; i < count; i++)
                        result[i] += extra[i];
                }
                return result;
            }
            int deficit = (int)(totalPreferred - Math.max(0, available));
            int[] capacityFixed = new int[count], capacityGrowing = new int[count];
            long totalFixed = 0;
            for(int i = 0; i < count; i++){
                int capacity = preferred[i] - minimum[i];
                if(weight[i] == 0){
                    capacityFixed[i] = capacity;
                    totalFixed += capacity;
                }else
                    capacityGrowing[i] = capacity;
            }
            int[] fixedCut = share(capacityFixed, (int)Math.min(deficit, totalFixed));
            for(int i = 0; i < count; i++)
                result[i] -= fixedCut[i];
            int remaining = deficit - (int)Math.min(deficit, totalFixed);
            if(remaining > 0){
                long totalGrowing = 0;
                for(int capacity : capacityGrowing)
                    totalGrowing += capacity;
                int[] growingCut = share(capacityGrowing, (int)Math.min(remaining, totalGrowing));
                for(int i = 0; i < count; i++)
                    result[i] -= growingCut[i];
            }
            return result;
        }

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            List<Widget> visible = visible(children);
            int width = 0;
            for(Widget child : visible)
                width += child.getPreferredWidth();
            return width + this.gap * Math.max(0, visible.size() - 1);
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            List<Widget> visible = visible(children);
            int width = 0;
            for(Widget child : visible)
                width += Math.min(child.getPreferredWidth(), child.getMinimumWidth());
            return width + this.gap * Math.max(0, visible.size() - 1);
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            List<Widget> visible = visible(children);
            int[] widths = this.widths(children, visible, width);
            int height = 0;
            for(int i = 0; i < visible.size(); i++)
                height = Math.max(height, visible.get(i).getPreferredHeight(widths[i]));
            return height;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            List<Widget> visible = visible(children);
            int[] widths = this.widths(children, visible, area.width());
            int x = area.x();
            for(int i = 0; i < visible.size(); i++){
                visible.get(i).setBounds(new Rect(x, area.y(), widths[i], area.height()));
                x += widths[i] + this.gap;
            }
        }
    }

    private static final class GridLayout implements Layout {

        private final int columns, gapX, gapY;

        private GridLayout(int columns, int gapX, int gapY){
            this.columns = columns;
            this.gapX = gapX;
            this.gapY = gapY;
        }

        private int[] columnWidths(int width){
            int available = Math.max(0, width - this.gapX * (this.columns - 1));
            int base = available / this.columns, extra = available % this.columns;
            int[] widths = new int[this.columns];
            for(int i = 0; i < this.columns; i++)
                widths[i] = base + (i < extra ? 1 : 0);
            return widths;
        }

        private int[] rowHeights(List<Widget> visible, int[] columnWidths){
            int rows = (visible.size() + this.columns - 1) / this.columns;
            int[] heights = new int[rows];
            for(int i = 0; i < visible.size(); i++){
                int height = visible.get(i).getPreferredHeight(columnWidths[i % this.columns]);
                heights[i / this.columns] = Math.max(heights[i / this.columns], height);
            }
            return heights;
        }

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            int width = 0;
            for(Widget child : visible(children))
                width = Math.max(width, child.getPreferredWidth());
            return width * this.columns + this.gapX * (this.columns - 1);
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            int width = 0;
            for(Widget child : visible(children))
                width = Math.max(width, child.getMinimumWidth());
            return width * this.columns + this.gapX * (this.columns - 1);
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            int[] heights = this.rowHeights(visible(children), this.columnWidths(width));
            int height = 0;
            for(int value : heights)
                height += value;
            return height + this.gapY * Math.max(0, heights.length - 1);
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            List<Widget> visible = visible(children);
            int[] widths = this.columnWidths(area.width());
            int[] heights = this.rowHeights(visible, widths);
            int y = area.y();
            for(int row = 0; row < heights.length; row++){
                int x = area.x();
                for(int column = 0; column < this.columns; column++){
                    int index = row * this.columns + column;
                    if(index < visible.size())
                        visible.get(index).setBounds(new Rect(x, y, widths[column], heights[row]));
                    x += widths[column] + this.gapX;
                }
                y += heights[row] + this.gapY;
            }
        }
    }

    private static final class StackLayout implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            int width = 0;
            for(Widget child : visible(children))
                width = Math.max(width, child.getPreferredWidth());
            return width;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            int width = 0;
            for(Widget child : visible(children))
                width = Math.max(width, child.getMinimumWidth());
            return width;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            int height = 0;
            for(Widget child : visible(children))
                height = Math.max(height, child.getPreferredHeight(width));
            return height;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            for(Widget child : visible(children))
                child.setBounds(area);
        }
    }

    private static final class PaddedLayout implements Layout {

        private final Layout layout;
        private final int left, top, right, bottom;

        private PaddedLayout(Layout layout, int left, int top, int right, int bottom){
            this.layout = layout;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return this.layout.getPreferredWidth(children) + this.left + this.right;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return this.layout.getMinimumWidth(children) + this.left + this.right;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return this.layout.getPreferredHeight(children, Math.max(0, width - this.left - this.right)) + this.top + this.bottom;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            this.layout.arrange(children, area.inset(this.left, this.top, this.right, this.bottom));
        }
    }
}
