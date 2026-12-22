package com.supermartijn642.papyrus.forge;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Sets up the game's registries before any test class runs. Forge has no test runtime which does that, so JUnit finds this
 * through {@code META-INF/services} and calls it for every test class.
 */
public class GameBootstrap implements BeforeAllCallback {

    @Override
    public void beforeAll(ExtensionContext context){
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
}
