package com.ibrahim.malafaty;

/**
 * Fixed colours for the storage parts (system, apps, photos, other).
 * They never follow the palette: the point of the bar is that a section keeps the same colour
 * everywhere, in light and dark, so the eye can compare sizes.
 */
public class SectionColors {
    public static final int SYSTEM = 0xFF3D7BF7;   // blue
    public static final int APPS = 0xFFF2A33A;     // amber
    public static final int IMAGES = 0xFF22B573;   // green
    public static final int OTHER = 0xFF9B6BF2;    // violet

    /** In the order the parts card draws them. */
    public static final int[] BAR = {SYSTEM, APPS, IMAGES, OTHER};
}
