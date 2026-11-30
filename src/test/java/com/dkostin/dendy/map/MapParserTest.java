package com.dkostin.dendy.map;

import com.dkostin.dendy.engine.GameSession;
import com.dkostin.dendy.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MapParserTest {

    @TempDir
    Path tempCustomDir;

    private static GameMap createValidMap(MapSize size, TileType markerTileAtRow2Col2) {
        GameMap map = new GameMap(size);
        int last = size.getGridSize() - 1;
        int mid = size.getGridSize() / 2;
        map.setTileAt(0, 0, TileType.SPAWN_FOR_ENEMIES);
        map.setTileAt(2, last, TileType.TANK_PLAYER_UP);
        map.setTileAt(mid, last, TileType.BIRD);
        map.setTileAt(2, 2, markerTileAtRow2Col2);
        return map;
    }

    @Test
    void allThirtyBundledCampaignStagesLoadValidateAndBossStagesSpawnCleanly() throws IOException {
        MapParser parser = new MapParser(tempCustomDir, true);

        // Even if a stray LVL0.map exists on disk, CAMPAIGN track must NEVER be shadowed!
        Files.writeString(tempCustomDir.resolve("LVL0.map"), "corrupted_legacy_file");

        assertEquals(30, parser.getCampaignMapsCount(), "Campaign must contain exactly 30 stages (LVL0..LVL29)");
        assertEquals(0, parser.getCustomMapsCount(), "Custom track starts empty and ignores LVL*.map");

        for (int idx = 0; idx < 30; idx++) {
            LevelRef ref = LevelRef.campaign(idx);
            GameMap map = parser.loadMap(ref);
            assertTrue(map.validatePlayable().isEmpty(), "Campaign stage " + idx + " must be playable");
            assertNotNull(map.getPlayer2SpawnPos(), "Campaign stage " + idx + " must define explicit P2 spawn");

            // Every 5th stage (4, 9, 14, 19, 24, 29) must spawn the 2x2 Mega-Tank Boss cleanly
            if ((idx + 1) % GameConfig.BOSS_STAGE_INTERVAL == 0) {
                GameSession bossSession = new GameSession(
                    idx, map, CampaignProgress.fresh(GameMode.SINGLE_PLAYER), new Random(1L), 5, 0L
                );
                bossSession.update(0L, null, false);
                assertTrue(
                    bossSession.getEnemyManager().getActiveBoss().isPresent(),
                    "Boss must spawn cleanly on Campaign Boss Stage " + idx
                );
            }
        }
    }

    @Test
    void customTrackSavesUpdatesAndDeletesWithShiftCompletelyIsolatedFromCampaign() throws IOException {
        MapParser parser = new MapParser(tempCustomDir, true);
        Files.writeString(tempCustomDir.resolve(".DS_Store"), "junk");

        int c0 = parser.saveCustomMap(createValidMap(MapSize.SMALL, TileType.BLOCKS));
        int c1 = parser.saveCustomMap(createValidMap(MapSize.MEDIUM, TileType.METAL));
        int c2 = parser.saveCustomMap(createValidMap(MapSize.LARGE, TileType.WATER));

        assertEquals(List.of(0, 1, 2), parser.getCustomLevels());
        assertEquals(30, parser.getCampaignMapsCount(), "Saving custom maps must not alter Campaign count");

        assertEquals(MapSize.SMALL, parser.peekMapSize(LevelRef.custom(c0)));
        assertEquals(MapSize.MEDIUM, parser.peekMapSize(LevelRef.custom(c1)));
        assertEquals(MapSize.LARGE, parser.peekMapSize(LevelRef.custom(c2)));

        // Delete middle Custom Map CUSTOM1 -> CUSTOM2 (Large with WATER at (2,2)) shifts down to CUSTOM1!
        parser.deleteCustomMap(1);

        assertEquals(List.of(0, 1), parser.getCustomLevels());
        assertEquals(MapSize.SMALL, parser.peekMapSize(LevelRef.custom(0)));
        assertEquals(MapSize.LARGE, parser.peekMapSize(LevelRef.custom(1)));
        assertEquals(TileType.WATER, parser.loadMap(LevelRef.custom(1)).getTileAt(2, 2));

        // Overwrite CUSTOM0 in place with a Large ICE map
        GameMap updated = createValidMap(MapSize.LARGE, TileType.ICE);
        parser.overwriteCustomMap(0, updated.toFlatList());
        assertEquals(MapSize.LARGE, parser.peekMapSize(LevelRef.custom(0)));
        assertEquals(TileType.ICE, parser.loadMap(LevelRef.custom(0)).getTileAt(2, 2));
    }

    @Test
    void persistsHighScoreWithoutPollutingCustomOrCampaignDiscovery() {
        MapParser parser = new MapParser(tempCustomDir, false);
        assertEquals(0, parser.loadHighScore());

        assertEquals(1800, parser.recordHighScore(1800));
        assertEquals(1800, parser.recordHighScore(900));
        assertEquals(1800, parser.loadHighScore());
        assertEquals(0, parser.getCustomMapsCount());
    }

    @Test
    void persistsMonotonicCampaignCheckpointsAndClampsToCampaignBounds() {
        MapParser parser = new MapParser(tempCustomDir, true);
        assertEquals(0, parser.loadHighestUnlockedCampaignStage());
        assertTrue(parser.isCampaignStageUnlocked(0));
        assertFalse(parser.isCampaignStageUnlocked(1));

        assertEquals(6, parser.unlockCampaignStage(6));
        assertTrue(parser.isCampaignStageUnlocked(6));
        assertFalse(parser.isCampaignStageUnlocked(7));

        // Replaying an earlier stage must never regress highest checkpoint
        assertEquals(6, parser.unlockCampaignStage(2));

        // Reloading from a fresh MapParser instance reads persisted checkpoint and clamps to 29
        MapParser reloaded = new MapParser(tempCustomDir, true);
        assertEquals(6, reloaded.loadHighestUnlockedCampaignStage());
        assertEquals(29, reloaded.unlockCampaignStage(999));
        assertEquals(0, reloaded.getCustomMapsCount(), "Checkpoint file must not appear as a custom map");
    }
}
