package com.dkostin.dendy.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Cardinal movement direction with unit velocity vector (dx, dy).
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

    public boolean isVertical() {
        return dy != 0;
    }

    public boolean isHorizontal() {
        return dx != 0;
    }

    public Direction opposite() {
        return switch (this) {
            case UP -> DOWN;
            case DOWN -> UP;
            case LEFT -> RIGHT;
            case RIGHT -> LEFT;
        };
    }

    public boolean isPerpendicularTo(Direction other) {
        return other != null && this.isVertical() != other.isVertical();
    }
}
