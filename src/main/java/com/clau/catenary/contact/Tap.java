package com.clau.catenary.contact;

/**
 * Resistances that make a contact sliding along a conductor look right to the circuit solver.
 * <p>
 * Really tapping a wire means cutting it in two and joining a contact resistance at the cut, which would rebuild the
 * whole network every tick a train moves. The star that makes (both halves plus the contact) can be rewritten as a
 * delta between the three outer nodes. Two of its sides are the resistances below. The third is the original wire made
 * larger by a factor of {@code t(1-t)R/Rc}, under a quarter for the longest span. Leaving it out is off by less than a
 * milliohm, and then the layout of the network only changes when the contact moves on to another span.
 * <p>
 * At either end of the span one side becomes just the contact resistance and the other grows without bound, so moving
 * from one span to the next is continuous.
 */
public record Tap(float toStart, float toEnd) {
    private static final double EDGE = 1e-4;

    /**
     * @param fraction   where the contact is, 0 at the start of the conductor and 1 at its end
     * @param resistance resistance of the whole conductor
     * @param contact    resistance of the contact itself
     */
    public static Tap at(double fraction, double resistance, double contact) {
        double t = Math.min(1 - EDGE, Math.max(EDGE, fraction));
        return new Tap(
                (float) (t * resistance + contact / (1 - t)),
                (float) ((1 - t) * resistance + contact / t));
    }
}
