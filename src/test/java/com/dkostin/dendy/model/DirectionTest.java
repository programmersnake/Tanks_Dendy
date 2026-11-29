package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DirectionTest {

    @Test
    void velocityVectorsAreCorrect() {
        assertEquals(0, Direction.UP.getDx());
        assertEquals(-1, Direction.UP.getDy());

        assertEquals(0, Direction.DOWN.getDx());
        assertEquals(1, Direction.DOWN.getDy());

        assertEquals(-1, Direction.LEFT.getDx());
        assertEquals(0, Direction.LEFT.getDy());

        assertEquals(1, Direction.RIGHT.getDx());
        assertEquals(0, Direction.RIGHT.getDy());
    }

    @Test
    void oppositeReturnsReverseDirection() {
        assertEquals(Direction.DOWN, Direction.UP.opposite());
        assertEquals(Direction.UP, Direction.DOWN.opposite());
        assertEquals(Direction.RIGHT, Direction.LEFT.opposite());
        assertEquals(Direction.LEFT, Direction.RIGHT.opposite());
    }

    @Test
    void perpendicularChecksWork() {
        assertTrue(Direction.UP.isPerpendicularTo(Direction.LEFT));
        assertTrue(Direction.UP.isPerpendicularTo(Direction.RIGHT));
        assertFalse(Direction.UP.isPerpendicularTo(Direction.DOWN));
        assertFalse(Direction.UP.isPerpendicularTo(Direction.UP));
    }
}
