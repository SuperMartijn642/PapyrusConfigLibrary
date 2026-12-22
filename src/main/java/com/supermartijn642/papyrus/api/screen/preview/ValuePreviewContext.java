package com.supermartijn642.papyrus.api.screen.preview;

import com.supermartijn642.papyrus.api.type.ValueType;

/**
 * What the preview of one value shows.
 *
 * @param <T> the type of the value
 */
public interface ValuePreviewContext<T> extends PreviewContext {

    ValueType<T> getType();

    /**
     * The value as edited, unsaved changes included.
     */
    T getValue();

    T getDefault();
}
