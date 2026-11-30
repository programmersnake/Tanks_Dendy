package com.dkostin.dendy.render;

import com.dkostin.dendy.model.*;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;

import java.util.EnumMap;
import java.util.Map;

/**
 * Central cache of crisp, true-alpha procedural 8-bit sprites for all terrain tiles
 * (including 2-frame animated water, ice, destructible bridges, and see-through grass),
 * 0★..3★ upgraded P1/P2 tanks, 4 enemy archetypes, and the 2x2 Mega-Tank Boss.
 */
public final class TextureCache {

    private static final TextureCache INSTANCE = new TextureCache();

    private final Map<TileType, Image> tileImages = new EnumMap<>(TileType.class);
    private final Map<TileType, ImagePattern> proportionalTilePatterns = new EnumMap<>(TileType.class);
    private final Image waterFrame0;
    private final Image waterFrame1;

    // [tier 0..3][Direction]
    private final ImagePattern[][] player1TierPatterns =
        new ImagePattern[GameConfig.MAX_UPGRADE_TIER + 1][Direction.values().length];
    private final ImagePattern[][] player2TierPatterns =
        new ImagePattern[GameConfig.MAX_UPGRADE_TIER + 1][Direction.values().length];

    private final Map<Direction, ImagePattern> basicEnemyPatterns = new EnumMap<>(Direction.class);
    private final Map<Direction, ImagePattern> fastEnemyPatterns = new EnumMap<>(Direction.class);
    private final Map<Direction, ImagePattern> sniperEnemyPatterns = new EnumMap<>(Direction.class);
    private final Map<Direction, ImagePattern> heavyHp4Patterns = new EnumMap<>(Direction.class);
    private final Map<Direction, ImagePattern> heavyHp3Patterns = new EnumMap<>(Direction.class);
    private final Map<Direction, ImagePattern> heavyHp2Patterns = new EnumMap<>(Direction.class);
    private final Map<Direction, ImagePattern> bonusCarrierPatterns = new EnumMap<>(Direction.class);

    private final Map<Direction, ImagePattern> bossNormalPatterns = new EnumMap<>(Direction.class);
    private final Map<Direction, ImagePattern> bossEnragedPatterns = new EnumMap<>(Direction.class);

    private TextureCache() {
        this.waterFrame0 = PixelArtSpriteFactory.createWaterTile(0);
        this.waterFrame1 = PixelArtSpriteFactory.createWaterTile(1);

        registerTile(TileType.BLOCKS, PixelArtSpriteFactory.createBrickTile());
        registerTile(TileType.METAL, PixelArtSpriteFactory.createSteelTile());
        registerTile(TileType.GRASS, PixelArtSpriteFactory.createGrassTile());
        registerTile(TileType.WATER, waterFrame0);
        registerTile(TileType.ROAD, PixelArtSpriteFactory.createRoadTile());
        registerTile(TileType.ICE, PixelArtSpriteFactory.createIceTile());
        registerTile(TileType.BRIDGE, PixelArtSpriteFactory.createBridgeTile());
        registerTile(TileType.BIRD, PixelArtSpriteFactory.createEagleBaseTile());
        registerTile(TileType.SPAWN_FOR_ENEMIES, PixelArtSpriteFactory.createSpawnEditorMarker());

        Image p1Preview = PixelArtSpriteFactory.createPlayerTank(
            Color.web("#f4a226"), Color.web("#ffe169"), Color.web("#8c510a"), 0, Direction.UP
        );
        Image p2Preview = PixelArtSpriteFactory.createPlayerTank(
            Color.web("#40916c"), Color.web("#95d5b2"), Color.web("#1b4332"), 0, Direction.UP
        );
        registerTile(TileType.TANK_PLAYER_UP, p1Preview);
        registerTile(TileType.TANK_PLAYER2_UP, p2Preview);

        for (int tier = 0; tier <= GameConfig.MAX_UPGRADE_TIER; tier++) {
            for (Direction dir : Direction.values()) {
                player1TierPatterns[tier][dir.ordinal()] = new ImagePattern(
                    PixelArtSpriteFactory.createPlayerTank(
                        Color.web("#f4a226"), Color.web("#ffe169"), Color.web("#8c510a"), tier, dir
                    )
                );
                player2TierPatterns[tier][dir.ordinal()] = new ImagePattern(
                    PixelArtSpriteFactory.createPlayerTank(
                        Color.web("#40916c"), Color.web("#95d5b2"), Color.web("#1b4332"), tier, dir
                    )
                );
            }
        }

        for (Direction dir : Direction.values()) {
            basicEnemyPatterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createEnemyTank(
                    EnemyType.BASIC, Color.web("#adb5bd"), Color.web("#f8f9fa"), Color.web("#495057"), dir
                )
            ));
            fastEnemyPatterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createEnemyTank(
                    EnemyType.FAST, Color.web("#48cae4"), Color.web("#caf0f8"), Color.web("#0077b6"), dir
                )
            ));
            sniperEnemyPatterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createEnemyTank(
                    EnemyType.SNIPER, Color.web("#f77f00"), Color.web("#fcbf49"), Color.web("#9b2226"), dir
                )
            ));
            heavyHp4Patterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createEnemyTank(
                    EnemyType.HEAVY, Color.web("#52b788"), Color.web("#b7e4c7"), Color.web("#1b4332"), dir
                )
            ));
            heavyHp3Patterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createEnemyTank(
                    EnemyType.HEAVY, Color.web("#e9c46a"), Color.web("#fff3b0"), Color.web("#9c6644"), dir
                )
            ));
            heavyHp2Patterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createEnemyTank(
                    EnemyType.HEAVY, Color.web("#e76f51"), Color.web("#f4a261"), Color.web("#6a040f"), dir
                )
            ));
            bonusCarrierPatterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createEnemyTank(
                    EnemyType.SNIPER, Color.web("#ff4d6d"), Color.web("#ffb3c1"), Color.web("#800f2f"), dir
                )
            ));

            bossNormalPatterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createMegaBossTank(false, dir)
            ));
            bossEnragedPatterns.put(dir, new ImagePattern(
                PixelArtSpriteFactory.createMegaBossTank(true, dir)
            ));
        }
    }

    public static TextureCache getInstance() {
        return INSTANCE;
    }

    public Image getTileImage(TileType type) {
        return tileImages.get(type);
    }

    public Image getWaterTileFrame(int frame) {
        return (frame % 2 == 0) ? waterFrame0 : waterFrame1;
    }

    public ImagePattern getTilePattern(TileType type) {
        return proportionalTilePatterns.get(type);
    }

    public ImagePattern getPlayerTankPattern(PlayerId playerId, int upgradeTier, Direction direction) {
        int clampedTier = Math.clamp(upgradeTier, 0, GameConfig.MAX_UPGRADE_TIER);
        if (playerId == PlayerId.PLAYER_2) {
            return player2TierPatterns[clampedTier][direction.ordinal()];
        }
        return player1TierPatterns[clampedTier][direction.ordinal()];
    }

    public ImagePattern getEnemyTankPattern(Tank enemy, long nowMs) {
        Direction dir = enemy.getDirection();
        EnemyType type = enemy.getEnemyType() != null ? enemy.getEnemyType() : EnemyType.BASIC;

        if (type == EnemyType.BOSS) {
            return enemy.isBossEnraged()
                ? bossEnragedPatterns.get(dir)
                : bossNormalPatterns.get(dir);
        }

        if (enemy.isBonusCarrier() && ((nowMs / 180L) % 2L == 0L)) {
            return bonusCarrierPatterns.get(dir);
        }

        return switch (type) {
            case BASIC -> basicEnemyPatterns.get(dir);
            case FAST -> fastEnemyPatterns.get(dir);
            case SNIPER -> sniperEnemyPatterns.get(dir);
            case HEAVY, BOSS -> switch (enemy.getHitPoints()) {
                case 4 -> heavyHp4Patterns.get(dir);
                case 3 -> heavyHp3Patterns.get(dir);
                case 2 -> heavyHp2Patterns.get(dir);
                default -> basicEnemyPatterns.get(dir);
            };
        };
    }

    private void registerTile(TileType type, Image img) {
        tileImages.put(type, img);
        proportionalTilePatterns.put(type, new ImagePattern(img));
    }
}
