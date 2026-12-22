package com.supermartijn642.papyrus.core.legacy;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;

/**
 * A builder for configs made through the 1.1.x API (the compatibility mod). One legacy builder can hold values of all
 * three sides, as 1.1.x builders could; it makes one Papyrus config per side that has values when built. Values default
 * to {@code rejoin} timing, and the build isn't refused after mod initialization (1.1.x was lazy).
 */
public interface LegacyConfigBuilder extends ConfigBuilder {

    /**
     * The side for values added from now on: {@link ConfigSide#COMMON} by default, {@link ConfigSide#CLIENT} for
     * 1.1.x's {@code onlyOnClient()}, {@link ConfigSide#SERVER} for {@code onlyOnServer()}.
     */
    LegacyConfigBuilder valueSide(ConfigSide side);

    /**
     * A comment at the top of every file this builder makes, after the header Papyrus writes: what 1.1.x's
     * {@code categoryComment} did while no category was pushed. The default ignores it.
     */
    default LegacyConfigBuilder fileComment(String comment){
        return this;
    }
}
