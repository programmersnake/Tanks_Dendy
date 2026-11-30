package com.dkostin.dendy.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Preset square grid sizes supported by maps and the map editor.
 */
@Getter
@AllArgsConstructor
public enum MapSize {
    SMALL("Small (13x13)", 13),
    MEDIUM("Medium (15x15)", 15),
    LARGE("Large (19x19)", 19);

    private final String displayName;
    private final int gridSize;

    public int totalCells() {
        return gridSize * gridSize;
    }

    public int pixelSize() {
        return gridSize * GameConfig.CELL_SIZE;
    }

    public static MapSize fromGridSize(int gridSize) {
        for (MapSize size : values()) {
            if (size.gridSize == gridSize) {
                return size;
            }
        }
        throw new IllegalArgumentException("Unsupported map grid size: " + gridSize);
    }

    public static MapSize fromTotalCells(int totalCells) {
        for (MapSize size : values()) {
            if (size.totalCells() == totalCells) {
                return size;
            }
        }
        throw new IllegalArgumentException(
            "Unsupported map cell count: " + totalCells
                + " (expected 169 for 13x13, 225 for 15x15, or 361 for 19x19)"
        );
    }
}
