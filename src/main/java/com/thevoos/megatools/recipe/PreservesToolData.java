package com.thevoos.megatools.recipe;

/**
 * Marker for recipes that keep a consumed tool's contents in the result, so {@code ToolCarryOver}
 * doesn't refund them.
 */
public interface PreservesToolData {}
