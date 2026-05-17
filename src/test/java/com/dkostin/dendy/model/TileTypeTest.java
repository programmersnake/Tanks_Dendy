package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class TileTypeTest {

    @Test
    void fromIdReturnsCorrectType() {
        assertEquals(TileType.GRASS, TileType.fromId(0));
        assertEquals(TileType.ROAD, TileType.fromId(1));
        assertEquals(TileType.EMPTY, TileType.fromId(2));
        assertEquals(TileType.METAL, TileType.fromId(3));
        assertEquals(TileType.BLOCKS, TileType.fromId(4));
        assertEquals(TileType.WATER, TileType.fromId(5));
        assertEquals(TileType.BIRD, TileType.fromId(6));
        assertEquals(TileType.SPAWN_FOR_ENEMIES, TileType.fromId(7));
        assertEquals(TileType.TANK_PLAYER_UP, TileType.fromId(8));
    }

    @Test
    void fromIdThrowsOnUnknownId() {
        assertThrows(IllegalArgumentException.class, () -> TileType.fromId(99));
    }

    @Test
    void fromStringIdWorks() {
        assertEquals(TileType.METAL, TileType.fromStringId("3"));
    }

    @Test
    void grassIsPassable() {
        assertTrue(TileType.GRASS.isPassable());
        assertFalse(TileType.GRASS.isDestructible());
    }

    @Test
    void metalIsNotPassableNotDestructible() {
        assertFalse(TileType.METAL.isPassable());
        assertFalse(TileType.METAL.isDestructible());
        assertFalse(TileType.METAL.isBulletPassable());
    }

    @Test
    void blocksAreDestructible() {
        assertFalse(TileType.BLOCKS.isPassable());
        assertTrue(TileType.BLOCKS.isDestructible());
        assertFalse(TileType.BLOCKS.isBulletPassable());
    }

    @Test
    void waterIsNotPassableButBulletPassable() {
        assertFalse(TileType.WATER.isPassable());
        assertTrue(TileType.WATER.isBulletPassable());
    }

    @ParameterizedTest
    @EnumSource(TileType.class)
    void everyTileTypeHasUniqueId(TileType type) {
        assertEquals(type, TileType.fromId(type.getId()));
    }

    @Test
    void editorTileCountIsCorrect() {
        assertEquals(6, TileType.EDITOR_TILE_COUNT);
    }
}
