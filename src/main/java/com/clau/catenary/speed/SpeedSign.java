package com.clau.catenary.speed;

/** A sign with a speed on it. On its own it only tells the driver; a balise linked to it tells the train. */
public interface SpeedSign {
    /** Speeds on the signs go in steps of 5 km/h, from 5 to 320. */
    int STEPS = 64, STEP = 5;

    /** What it shows, in km/h; 0 if it is dark. */
    int shown();

    /** What a balise linked to it gives the train, in km/h. A dark sign gives the lower of its speeds. */
    int forTrains();

    static int kmh(int step) {
        return (step + 1) * STEP;
    }
}
