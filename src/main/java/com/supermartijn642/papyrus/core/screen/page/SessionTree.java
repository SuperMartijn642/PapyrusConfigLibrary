package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;

import java.util.List;

/**
 * Reads a session's sections and values for the {@link RowFlattener}.
 */
final class SessionTree implements RowFlattener.Tree<SectionNode,ValueEdit<?>> {

    @Override
    public List<SectionNode> getChildren(SectionNode section){
        return section.getChildren();
    }

    @Override
    public List<ValueEdit<?>> getValues(SectionNode section){
        return section.getValues();
    }

    @Override
    public boolean isTable(SectionNode section){
        return section.isTable();
    }

    @Override
    public boolean isAdvanced(SectionNode section){
        return section.isAdvanced();
    }

    @Override
    public boolean isAdvancedValue(ValueEdit<?> value){
        return value.getConfigValue().isAdvanced();
    }

    @Override
    public boolean isActive(ValueEdit<?> value){
        return value.isActive();
    }

    @Override
    public boolean isNotDefault(ValueEdit<?> value){
        // A world's own value stays listed when it is the same as the default, since it doesn't follow that
        return value.isNotDefault() || value.isSetForWorld();
    }

    @Override
    public String getColumnKey(ValueEdit<?> value){
        return value.getConfigValue().getKey();
    }

    /**
     * Why the value isn't active, or null when it is: the session works it out once per change.
     */
    Message getInactiveReason(ValueEdit<?> edit){
        return edit.getInactiveReason();
    }
}
