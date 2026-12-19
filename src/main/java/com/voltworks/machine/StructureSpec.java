package com.voltworks.machine;

/**
 * Geometry of a multiblock shell: an odd width centred on the controller,
 * {@code height} layers up (zero means the structure measures itself within
 * {@code [minHeight, maxHeight]}), and {@code depth} rows behind the front
 * face. {@code minHatches} is the fewest interface blocks the assembly
 * needs before it forms.
 */
public record StructureSpec(int width, int height, int minHeight, int maxHeight,
                            int depth, int minHatches) {
    /** Fixed-size shell: height measured exactly, no self-measuring. */
    public static StructureSpec fixed(int width, int height, int depth, int minHatches) {
        return new StructureSpec(width, height, height, height, depth, minHatches);
    }

    /** Self-measuring shell (the steel tank) between min and max height. */
    public static StructureSpec variableHeight(int width, int minHeight, int maxHeight,
                                               int depth, int minHatches) {
        return new StructureSpec(width, 0, minHeight, maxHeight, depth, minHatches);
    }
}
