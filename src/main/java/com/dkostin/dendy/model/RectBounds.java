package com.dkostin.dendy.model;

/**
 * Axis-aligned bounding box in world pixel coordinates.
 */
public record RectBounds(double x, double y, double width, double height) {

    public double right() {
        return x + width;
    }

    public double bottom() {
        return y + height;
    }

    public boolean containsPoint(double px, double py) {
        return px >= x && px <= right() && py >= y && py <= bottom();
    }

    public boolean intersects(RectBounds other) {
        return x < other.right()
            && right() > other.x
            && y < other.bottom()
            && bottom() > other.y;
    }
}
