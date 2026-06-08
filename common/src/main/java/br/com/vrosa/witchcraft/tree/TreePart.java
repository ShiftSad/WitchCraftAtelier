package br.com.vrosa.witchcraft.tree;

/**
 * Logical region a generated block belongs to — one step of the high-contrast
 * former (colored concrete in Paper: red → orange → blue → yellow → lime).
 * The numeric {@link #priority} resolves overlaps: higher wins
 * (TRUNK over ROOT over BRANCH over TWIG over LEAF).
 */
public enum TreePart {
    TRUNK(4),
    ROOT(3),
    BRANCH(2),
    /** Thin outer branch ends — the small ramifications, given a contrasting block. */
    TWIG(1),
    LEAF(0);

    private final int priority;

    TreePart(int priority) {
        this.priority = priority;
    }

    /** Higher value wins when two parts claim the same block. */
    public int priority() {
        return priority;
    }
}
