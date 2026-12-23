package io.github.arthurdanielp.velnacache;

/** Victim selection when a new mapping would exceed capacity. */
public enum EvictionPolicy {
    /** Earliest insertion. Replacing a value preserves its position. */
    FIFO,
    /** Least recently read or written. */
    LRU,
    /** Fewest accesses, breaking ties by least recent access. Writes count as accesses. */
    LFU
}
