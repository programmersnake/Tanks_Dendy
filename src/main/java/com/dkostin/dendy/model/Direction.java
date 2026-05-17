package com.dkostin.dendy.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Movement direction with built-in velocity vectors.
 * dx/dy encode the unit movement per tick in each axis.
 */
@Getter
@AllArgsConstructor
public enum Direction {
    UP(0, -1),
    RIGHT(1, 0),
    DOWN(0, 1),
    LEFT(-1, 0);

    private final int dx;
    private final int dy;

    /**
     * Returns the image file suffix for a player tank facing this direction.
     * Example: Direction.UP → "UP"
     */
    public String imageSuffix() {
        return name();
    }
}
