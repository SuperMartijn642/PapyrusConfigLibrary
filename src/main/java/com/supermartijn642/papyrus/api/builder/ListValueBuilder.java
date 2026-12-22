package com.supermartijn642.papyrus.api.builder;

import java.util.List;

/**
 * A list of values of one type. The lists the value returns can't be modified.
 */
public interface ListValueBuilder<E> extends ValueBuilder<List<E>,ListValueBuilder<E>> {

    /**
     * The smallest and largest allowed number of entries, both included.
     */
    ListValueBuilder<E> size(int min, int max);

    /**
     * Refuses lists with the same entry twice.
     */
    ListValueBuilder<E> noDuplicates();
}
