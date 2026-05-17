package com.dkostin.dendy.map;

import com.dkostin.dendy.model.GameConfig;
import com.dkostin.dendy.model.GameMap;
import com.dkostin.dendy.model.TileType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MapParserTest {

    @Test
    void parseMapFileReturns225Elements() {
        MapParser parser = new MapParser();
        // LVL0 should exist in test resources or src/main/resources
        List<String> elements = parser.parseMapFile(0);
        assertEquals(GameConfig.GRID_SIZE * GameConfig.GRID_SIZE, elements.size());
    }

    @Test
    void loadMapReturnsValidGameMap() {
        MapParser parser = new MapParser();
        GameMap map = parser.loadMap(0);
        assertNotNull(map);
        // LVL0 has bird at position (7, 14) and player at (4, 14)
        assertEquals(TileType.BIRD, map.getTileAt(7, 14));
    }

    @Test
    void getAvailableMapsCountReturnsNonNegative() {
        MapParser parser = new MapParser();
        int count = parser.getAvailableMapsCount();
        assertTrue(count >= 0);
    }
}
