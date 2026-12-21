package com.clau.catenary.control;

/**
 * A block with terminals for the control cable. Every terminal belongs to a network: the blocks it reaches through
 * control cables. A network carries {@link ControlNetworks#CHANNELS} channels, each a number from 0 to 15, and a channel
 * holds the highest number put on it, as redstone does. Nothing on a channel reads 0, and 0 always means the most
 * restrictive thing, so that a cut cable or a block without power stops the trains instead of letting them through.
 */
public interface ControlNode {
    /** Its terminals that take a control cable, in the numbering of Power Grid. */
    int[] controlTerminals();

    /** What it puts on the network of that terminal, written into an array of zeros. */
    void emit(int terminal, int[] channels);

    /**
     * What the network of that terminal carries, once everything on it was put together. The array is shared: only read it.
     * @param members how many terminals the network has, this one included
     */
    void receive(int terminal, int[] channels, int members);
}
