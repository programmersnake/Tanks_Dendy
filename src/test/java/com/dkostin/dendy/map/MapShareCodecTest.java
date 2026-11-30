package com.dkostin.dendy.map;

import com.dkostin.dendy.model.GameMap;
import com.dkostin.dendy.model.LevelRef;
import com.dkostin.dendy.model.MapSize;
import com.dkostin.dendy.model.TileType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MapShareCodecTest {

    @TempDir
    Path tempDir;

    @Test
    void roundTripsAllThirtyCampaignMapsAcrossSmallMediumAndLargeSizes() {
        MapParser parser = new MapParser(tempDir, true);

        for (int i = 0; i < 30; i++) {
            GameMap original = parser.loadMap(LevelRef.campaign(i));
            String code = MapShareCodec.encode(original);

            assertTrue(code.startsWith(MapShareCodec.PREFIX));
            assertTrue(code.length() < 260, "Share code should remain compact, got length " + code.length());

            GameMap decoded = MapShareCodec.decode(code);
            assertEquals(original.getMapSize(), decoded.getMapSize());
            assertEquals(original.toFlatList(), decoded.toFlatList(),
                "Decoded map must match original cell-for-cell on stage " + i);
        }
    }

    @Test
    void acceptsBackticksQuotesAndWhitespaceFromChatPaste() {
        GameMap map = new GameMap(MapSize.SMALL);
        map.setTileAt(0, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(4, 12, TileType.TANK_PLAYER_UP);
        map.setTileAt(8, 12, TileType.TANK_PLAYER2_UP);
        map.setTileAt(6, 12, TileType.BIRD);
        map.setTileAt(6, 6, TileType.BRIDGE);
        map.setTileAt(5, 6, TileType.WATER);
        map.setTileAt(7, 6, TileType.ICE);

        String code = MapShareCodec.encode(map);
        String wrapped = "  `" + code.substring(0, 12) + "\n" + code.substring(12) + "`  ";

        GameMap decoded = MapShareCodec.decode(wrapped);
        assertEquals(MapSize.SMALL, decoded.getMapSize());
        assertEquals(TileType.BRIDGE, decoded.getTileAt(6, 6));
        assertEquals(TileType.WATER, decoded.getTileAt(5, 6));
        assertEquals(TileType.ICE, decoded.getTileAt(7, 6));
        assertEquals(map.toFlatList(), decoded.toFlatList());
    }

    @Test
    void rejectsMalformedTamperedOrIncompleteMaps() {
        assertThrows(IllegalArgumentException.class, () -> MapShareCodec.decode(null));
        assertThrows(IllegalArgumentException.class, () -> MapShareCodec.decode("   "));
        assertThrows(IllegalArgumentException.class, () -> MapShareCodec.decode("INVALID-12345"));
        assertThrows(IllegalArgumentException.class, () -> MapShareCodec.decode("TD1-not_valid_gzip!!!"));

        // Unplayable map (missing Eagle base) must be rejected on encode
        GameMap incomplete = new GameMap(MapSize.SMALL);
        incomplete.setTileAt(0, 0, TileType.SPAWN_FOR_ENEMIES);
        incomplete.setTileAt(2, 12, TileType.TANK_PLAYER_UP);
        assertThrows(IllegalArgumentException.class, () -> MapShareCodec.encode(incomplete));
    }
}
