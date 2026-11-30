package com.dkostin.dendy.model;

/**
 * Immutable grid coordinate (column, row) supporting Small (13x13), Medium (15x15),
 * and Large (19x19) maps.
 */
public record GridPos(int col, int row) {

    public boolean isInBounds() {
        return isInBounds(GameConfig.GRID_SIZE);
    }

    public boolean isInBounds(int gridSize) {
        return col >= 0 && col < gridSize && row >= 0 && row < gridSize;
    }

    public double pixelX() {
        return col * GameConfig.CELL_SIZE;
    }

    public double pixelY() {
        return row * GameConfig.CELL_SIZE;
    }

    public int toFlatIndex() {
        return toFlatIndex(GameConfig.GRID_SIZE);
    }

    public int toFlatIndex(int gridSize) {
        return row * gridSize + col;
    }

    public static GridPos fromFlatIndex(int index) {
        return fromFlatIndex(index, GameConfig.GRID_SIZE);
    }

    public static GridPos fromFlatIndex(int index, int gridSize) {
        return new GridPos(index % gridSize, index / gridSize);
    }

    public static GridPos fromPixel(double px, double py) {
        int col = (int) Math.floor(px / GameConfig.CELL_SIZE);
        int row = (int) Math.floor(py / GameConfig.CELL_SIZE);
        return new GridPos(col, row);
    }
}
