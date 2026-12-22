package com.supermartijn642.papyrus.core;

import org.junit.jupiter.api.BeforeEach;

/**
 * Builds the showcase config, which has every kind of value, before each test.
 */
public abstract class ShowcaseTestBase extends CoreTestBase {

    @BeforeEach
    public void setUpShowcase() throws ClassNotFoundException{
        // The class builds the config when it loads, which is during the first test or before it
        Class.forName(ShowcaseConfig.class.getName());
        this.setUpCore();
        ShowcaseConfig.build();
    }
}
