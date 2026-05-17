package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DirectionTest {

    @Test
    void upHasCorrectVelocity() {
        assertEquals(0, Direction.UP.getDx());
        assertEquals(-1, Direction.UP.getDy());
    }

    @Test
    void downHasCorrectVelocity() {
        assertEquals(0, Direction.DOWN.getDx());
        assertEquals(1, Direction.DOWN.getDy());
    }

    @Test
    void leftHasCorrectVelocity() {
        assertEquals(-1, Direction.LEFT.getDx());
        assertEquals(0, Direction.LEFT.getDy());
    }

    @Test
    void rightHasCorrectVelocity() {
        assertEquals(1, Direction.RIGHT.getDx());
        assertEquals(0, Direction.RIGHT.getDy());
    }

    @Test
    void allFourDirectionsExist() {
        assertEquals(4, Direction.values().length);
    }

    @Test
    void imageSuffixMatchesName() {
        for (Direction d : Direction.values()) {
            assertEquals(d.name(), d.imageSuffix());
        }
    }
}
