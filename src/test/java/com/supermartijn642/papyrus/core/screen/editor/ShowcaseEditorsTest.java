package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.core.ShowcaseTestBase;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.model.EditSession;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Makes the editors of every showcase setting. The screen replaces an editor that fails by a text field, so a screen with a
 * broken editor still works and only this notices.
 */
public class ShowcaseEditorsTest extends ShowcaseTestBase {

    private static <T> void make(ValueEdit<T> edit, List<String> problems){
        String path = edit.getConfigValue().getPath();
        try{
            BuiltinEditors.create(edit);
        }catch(RuntimeException e){
            problems.add(path + ": " + e);
        }
        try{
            BuiltinEditors.cellFactoryFor(edit.getType()).create(edit);
        }catch(RuntimeException e){
            problems.add(path + " in a table: " + e);
        }
    }

    @Test
    public void everySettingGetsItsOwnEditor(){
        EditSession session = EditSession.create("papyrus", WorldState.NONE, new FakeScreenPlatform());
        assertFalse(session.getEdits().isEmpty());
        List<String> problems = new ArrayList<>();
        for(ValueEdit<?> edit : session.getEdits())
            make(edit, problems);
        assertEquals(List.of(), problems);
    }
}
