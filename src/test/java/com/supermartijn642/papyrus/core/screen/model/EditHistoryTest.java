package com.supermartijn642.papyrus.core.screen.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class EditHistoryTest {

    private final List<Integer> state = new ArrayList<>();

    private EditHistory.Step add(int number){
        return new EditHistory.Step() {
            @Override
            public void undo(){
                EditHistoryTest.this.state.remove(Integer.valueOf(number));
            }

            @Override
            public void redo(){
                EditHistoryTest.this.state.add(number);
            }
        };
    }

    private void push(EditHistory history, int number){
        this.state.add(number);
        history.push(this.add(number));
    }

    @Test
    public void undoAndRedoInOrder(){
        EditHistory history = new EditHistory();
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
        this.push(history, 1);
        this.push(history, 2);
        history.undo();
        assertEquals(List.of(1), this.state);
        assertTrue(history.canRedo());
        history.undo();
        assertEquals(List.of(), this.state);
        assertFalse(history.canUndo());
        // Nothing left: no change
        history.undo();
        history.redo();
        history.redo();
        assertEquals(List.of(1, 2), this.state);
        assertFalse(history.canRedo());
    }

    @Test
    public void newStepClearsRedo(){
        EditHistory history = new EditHistory();
        this.push(history, 1);
        this.push(history, 2);
        history.undo();
        this.push(history, 3);
        assertFalse(history.canRedo());
        history.undo();
        history.undo();
        assertEquals(List.of(), this.state);
        assertFalse(history.canUndo());
    }

    @Test
    public void groupsUndoAsOneStepAndNest(){
        EditHistory history = new EditHistory();
        this.push(history, 1);
        history.beginGroup();
        this.push(history, 2);
        history.beginGroup();
        this.push(history, 3);
        history.endGroup();
        this.push(history, 4);
        history.endGroup();
        // An unmatched end does nothing
        history.endGroup();
        this.push(history, 5);

        history.undo();
        assertEquals(List.of(1, 2, 3, 4), this.state);
        history.undo();
        assertEquals(List.of(1), this.state);
        history.redo();
        assertEquals(List.of(1, 2, 3, 4), this.state);
    }

    @Test
    public void emptyGroupAddsNoStep(){
        EditHistory history = new EditHistory();
        history.beginGroup();
        history.endGroup();
        assertFalse(history.canUndo());
    }

    @Test
    public void keepsTheLastSteps(){
        EditHistory history = new EditHistory();
        for(int i = 0; i < EditHistory.MAX_STEPS + 10; i++)
            this.push(history, i);
        int undone = 0;
        while(history.canUndo()){
            history.undo();
            undone++;
        }
        assertEquals(EditHistory.MAX_STEPS, undone);
        assertEquals(10, this.state.size());
        assertEquals(9, this.state.getLast());
    }

    @Test
    public void clearForgetsEverything(){
        EditHistory history = new EditHistory();
        this.push(history, 1);
        this.push(history, 2);
        history.undo();
        history.clear();
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
    }
}
