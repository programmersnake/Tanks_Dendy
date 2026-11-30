package com.dkostin.dendy.model;

/**
 * Abstraction over time so simulation logic and tests remain deterministic
 * and independent of wall-clock {@link System#currentTimeMillis()}.
 */
@FunctionalInterface
public interface GameClock {

    GameClock SYSTEM = System::currentTimeMillis;

    long millis();
}
