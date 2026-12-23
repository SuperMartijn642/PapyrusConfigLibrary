package com.supermartijn642.papyrus.core.screen.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Undo and redo for one edit session: each step restores a set of values. Steps pushed between
 * {@link #beginGroup()} and {@link #endGroup()} merge into one; groups nest. A new step clears the redo steps. At most
 * {@link #MAX_STEPS} steps are kept.
 */
public final class EditHistory {

    public static final int MAX_STEPS = 200;

    /**
     * One undoable change.
     */
    public interface Step {

        void undo();

        void redo();
    }

    private final List<Step> steps = new ArrayList<>();
    // Steps before the index are done, steps from it on can be redone
    private int index;
    private int groupDepth;
    private GroupStep openGroup;

    public void push(Step step){
        if(this.groupDepth > 0){
            if(this.openGroup == null){
                this.openGroup = new GroupStep();
                this.add(this.openGroup);
            }
            this.openGroup.steps.add(step);
            return;
        }
        this.add(step);
    }

    private void add(Step step){
        while(this.steps.size() > this.index)
            this.steps.remove(this.steps.size() - 1);
        this.steps.add(step);
        if(this.steps.size() > MAX_STEPS)
            this.steps.remove(0);
        this.index = this.steps.size();
    }

    public void beginGroup(){
        this.groupDepth++;
    }

    public void endGroup(){
        if(this.groupDepth == 0)
            return;
        this.groupDepth--;
        if(this.groupDepth == 0)
            this.openGroup = null;
    }

    public boolean canUndo(){
        return this.index > 0;
    }

    public boolean canRedo(){
        return this.index < this.steps.size();
    }

    public void undo(){
        // Steps after an undo inside a group start a new step
        this.openGroup = null;
        if(!this.canUndo())
            return;
        this.index--;
        this.steps.get(this.index).undo();
    }

    public void redo(){
        this.openGroup = null;
        if(!this.canRedo())
            return;
        this.steps.get(this.index).redo();
        this.index++;
    }

    public void clear(){
        this.steps.clear();
        this.index = 0;
        this.openGroup = null;
    }

    private static final class GroupStep implements Step {

        private final List<Step> steps = new ArrayList<>();

        @Override
        public void undo(){
            for(int i = this.steps.size() - 1; i >= 0; i--)
                this.steps.get(i).undo();
        }

        @Override
        public void redo(){
            for(Step step : this.steps)
                step.redo();
        }
    }
}
