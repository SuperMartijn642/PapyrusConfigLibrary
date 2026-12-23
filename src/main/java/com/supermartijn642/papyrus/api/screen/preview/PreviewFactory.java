package com.supermartijn642.papyrus.api.screen.preview;

import com.supermartijn642.papyrus.api.screen.Widget;

/**
 * Makes the preview of a value or a section, shown beside the list or on top of the section. Called on the client,
 * when a config screen first shows the preview. {@link Previews} has ready-made ones:
 * <pre>{@code
 * builder.intValue("radius").range(1, 6).defaultValue(2)
 *     .preview(context -> Previews.chunkGrid(context::getValue));
 * }</pre>
 * A preview can be any widget, so it can react to the mouse and be built from other widgets. Its preferred height is a
 * wish: it gets less in a small window. Configs also load on dedicated servers, so keep code that uses the game's client
 * classes in a class of its own that only the factory's body calls.
 * <p>
 * A preview that throws is logged and not shown again while the screen is open.
 *
 * @param <C> what the preview can read
 */
@FunctionalInterface
public interface PreviewFactory<C extends PreviewContext> {

    /**
     * @return the preview, or null to show none
     */
    Widget create(C context);
}
