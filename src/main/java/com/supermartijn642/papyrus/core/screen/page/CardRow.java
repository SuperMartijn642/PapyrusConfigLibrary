package com.supermartijn642.papyrus.core.screen.page;

/**
 * A row of the value list that sits in a card with its neighbours. The page tells each row where in the card it is.
 */
interface CardRow {

    Card getCard();

    /**
     * How deep the row is; rows in a section are deeper than its header.
     */
    int getDepth();
}
