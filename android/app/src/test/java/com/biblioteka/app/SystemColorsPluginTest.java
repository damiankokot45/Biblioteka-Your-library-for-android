package com.biblioteka.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Material You: the accent goes to the web app as a plain #rrggbb string (alpha dropped). */
public class SystemColorsPluginTest {
    @Test
    public void colourIsSixHexDigitsWithoutAlpha() {
        assertEquals("#dcc0ac", SystemColorsPlugin.hex(0xFFDCC0AC));
        assertEquals("#000000", SystemColorsPlugin.hex(0xFF000000));
        assertEquals("#0000ff", SystemColorsPlugin.hex(0x800000FF));
    }
}
