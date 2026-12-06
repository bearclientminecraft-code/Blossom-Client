package dev.blossom.client.gui.ui;

/** Key for RenderCore's animation store. {@code owner} is compared with its own equals (identity for components). */
record AnimKey(Object owner, String name) {}
