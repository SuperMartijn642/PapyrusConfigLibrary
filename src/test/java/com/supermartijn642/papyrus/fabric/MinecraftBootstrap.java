package com.supermartijn642.papyrus.fabric;

import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Fills the game's registries before any test class runs: Fabric Loader's JUnit integration loads the game's classes
 * without starting anything. Found through {@code META-INF/services}, see {@code junit-platform.properties}.
 */
public class MinecraftBootstrap implements BeforeAllCallback {

    @Override
    public void beforeAll(ExtensionContext context) throws ReflectiveOperationException{
        // JUnit loads this class outside Fabric Loader's class loader, so the game's classes are taken from the test's
        ClassLoader loader = context.getRequiredTestClass().getClassLoader();
        loader.loadClass("net.minecraft.SharedConstants").getMethod("tryDetectVersion").invoke(null);
        loader.loadClass("net.minecraft.server.Bootstrap").getMethod("bootStrap").invoke(null);
    }
}
