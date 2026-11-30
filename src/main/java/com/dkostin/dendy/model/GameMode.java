package com.dkostin.dendy.model;

/**
 * Match player count mode selected from the main menu.
 */
public enum GameMode {
    SINGLE_PLAYER,
    TWO_PLAYERS;

    public boolean isTwoPlayer() {
        return this == TWO_PLAYERS;
    }
}
