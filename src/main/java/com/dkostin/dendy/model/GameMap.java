package com.dkostin.dendy.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The game map supporting Small (13x13), Medium (15x15), and Large (19x19) preset sizes,
 * a 4x4 sub-brick bitmask per brick tile, destructible bridges over water, 1P & 2P spawns,
 * and base fortification. Pure model — no JavaFX dependency.
 */
public class GameMap {

    public static final int FULL_BRICK_MASK = 0xFFFF;

    private final MapSize mapSize;
    private final int gridSize;
    private final int pixelSize;
    private final TileType[][] grid;
    private final int[][] brickSubMask;
    private final int[][] bridgeHealth;

    private GridPos playerSpawnPos;
    private GridPos player2SpawnPos;
    private GridPos basePos;
    private boolean baseDestroyed;
    private final List<GridPos> enemySpawnPositions;

    public GameMap() {
        this(MapSize.MEDIUM);
    }

    public GameMap(MapSize mapSize) {
        this.mapSize = mapSize;
        this.gridSize = mapSize.getGridSize();
        this.pixelSize = mapSize.pixelSize();
        this.grid = new TileType[gridSize][gridSize];
        this.brickSubMask = new int[gridSize][gridSize];
        this.bridgeHealth = new int[gridSize][gridSize];
        this.enemySpawnPositions = new ArrayList<>();

        for (int row = 0; row < gridSize; row++) {
            for (int col = 0; col < gridSize; col++) {
                grid[row][col] = TileType.EMPTY;
            }
        }
    }

    public static GameMap fromFlatList(List<String> elements) {
        if (elements == null) {
            throw new IllegalArgumentException("Map elements must not be null");
        }
        MapSize detectedSize = MapSize.fromTotalCells(elements.size());
        GameMap map = new GameMap(detectedSize);

        int index = 0;
        for (int row = 0; row < map.gridSize; row++) {
            for (int col = 0; col < map.gridSize; col++) {
                TileType tile = TileType.fromStringId(elements.get(index));
                map.placeLoadedTile(col, row, tile);
                index++;
            }
        }
        return map;
    }

    private void placeLoadedTile(int col, int row, TileType tile) {
        GridPos pos = new GridPos(col, row);
        brickSubMask[row][col] = (tile == TileType.BLOCKS) ? FULL_BRICK_MASK : 0;
        bridgeHealth[row][col] = (tile == TileType.BRIDGE) ? GameConfig.BRIDGE_MAX_HEALTH : 0;

        switch (tile) {
            case TANK_PLAYER_UP -> {
                this.playerSpawnPos = pos;
                this.grid[row][col] = TileType.EMPTY;
            }
            case TANK_PLAYER2_UP -> {
                this.player2SpawnPos = pos;
                this.grid[row][col] = TileType.EMPTY;
            }
            case SPAWN_FOR_ENEMIES -> {
                this.enemySpawnPositions.add(pos);
                this.grid[row][col] = TileType.SPAWN_FOR_ENEMIES;
            }
            case BIRD -> {
                this.basePos = pos;
                this.baseDestroyed = false;
                this.grid[row][col] = TileType.BIRD;
            }
            default -> this.grid[row][col] = tile;
        }
    }

    public List<String> validatePlayable() {
        List<String> errors = new ArrayList<>();
        if (playerSpawnPos == null) {
            errors.add("Map must contain a P1 spawn (tile ID " + TileType.TANK_PLAYER_UP.getId() + ").");
        }
        if (basePos == null) {
            errors.add("Map must contain a base/bird (tile ID " + TileType.BIRD.getId() + ").");
        }
        if (enemySpawnPositions.isEmpty()) {
            errors.add("Map must contain at least one enemy spawn (tile ID " + TileType.SPAWN_FOR_ENEMIES.getId() + ").");
        }
        return errors;
    }

    public TileType getTileAt(int col, int row) {
        if (!isInBounds(col, row)) {
            return TileType.METAL;
        }
        return grid[row][col];
    }

    public void setTileAt(int col, int row, TileType tile) {
        if (!isInBounds(col, row)) {
            return;
        }
        GridPos pos = new GridPos(col, row);
        enemySpawnPositions.remove(pos);
        if (pos.equals(basePos) && tile != TileType.BIRD) {
            basePos = null;
        }
        if (pos.equals(playerSpawnPos) && tile != TileType.TANK_PLAYER_UP && tile != TileType.EMPTY) {
            playerSpawnPos = null;
        }
        if (pos.equals(player2SpawnPos) && tile != TileType.TANK_PLAYER2_UP && tile != TileType.EMPTY) {
            player2SpawnPos = null;
        }

        brickSubMask[row][col] = (tile == TileType.BLOCKS) ? FULL_BRICK_MASK : 0;
        bridgeHealth[row][col] = (tile == TileType.BRIDGE) ? GameConfig.BRIDGE_MAX_HEALTH : 0;

        if (tile == TileType.TANK_PLAYER_UP) {
            playerSpawnPos = pos;
            grid[row][col] = TileType.EMPTY;
        } else if (tile == TileType.TANK_PLAYER2_UP) {
            player2SpawnPos = pos;
            grid[row][col] = TileType.EMPTY;
        } else {
            grid[row][col] = tile;
            if (tile == TileType.SPAWN_FOR_ENEMIES) {
                enemySpawnPositions.add(pos);
            } else if (tile == TileType.BIRD) {
                basePos = pos;
                baseDestroyed = false;
            }
        }
    }

    public GridPos resolvePlayer2SpawnPos() {
        if (player2SpawnPos != null) {
            return player2SpawnPos;
        }

        int bottomRow = basePos != null ? basePos.row() : gridSize - 1;
        int preferredCol = basePos != null ? basePos.col() + 3 : Math.min(gridSize - 2, 10);

        int[] dCols = {0, -1, 1, 2, -2, 3, -4};
        int[] dRows = {0, -1, 1};
        for (int dr : dRows) {
            int r = bottomRow + dr;
            if (r < 0 || r >= gridSize) continue;
            for (int dc : dCols) {
                int c = preferredCol + dc;
                if (c < 0 || c >= gridSize) continue;
                GridPos candidate = new GridPos(c, r);
                if (!candidate.equals(playerSpawnPos)
                        && !candidate.equals(basePos)
                        && isPassableAt(c, r)) {
                    return candidate;
                }
            }
        }
        return new GridPos(Math.min(gridSize - 1, 10), gridSize - 1);
    }

    public List<GridPos> fortifyBaseRing(TileType ringTile) {
        if (basePos == null || baseDestroyed) {
            return List.of();
        }
        List<GridPos> changed = new ArrayList<>(8);
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int c = basePos.col() + dc;
                int r = basePos.row() + dr;
                if (!isInBounds(c, r)) continue;
                GridPos pos = new GridPos(c, r);
                if (pos.equals(playerSpawnPos) || pos.equals(player2SpawnPos)
                        || enemySpawnPositions.contains(pos)) {
                    continue;
                }
                setTileAt(c, r, ringTile);
                changed.add(pos);
            }
        }
        return changed;
    }

    public int getBrickSubMask(int col, int row) {
        if (!isInBounds(col, row) || grid[row][col] != TileType.BLOCKS) {
            return 0;
        }
        return brickSubMask[row][col];
    }

    public boolean hasSubBrick(int col, int row, int subCol, int subRow) {
        if (!isInBounds(col, row) || grid[row][col] != TileType.BLOCKS) {
            return false;
        }
        if (subCol < 0 || subCol >= GameConfig.BRICK_SUBGRID
                || subRow < 0 || subRow >= GameConfig.BRICK_SUBGRID) {
            return false;
        }
        int bitIndex = subRow * GameConfig.BRICK_SUBGRID + subCol;
        return ((brickSubMask[row][col] >>> bitIndex) & 1) != 0;
    }

    public boolean hasSubBrickAtPixel(double px, double py) {
        int col = (int) Math.floor(px / GameConfig.CELL_SIZE);
        int row = (int) Math.floor(py / GameConfig.CELL_SIZE);
        if (!isInBounds(col, row) || grid[row][col] != TileType.BLOCKS) {
            return false;
        }
        int subCol = (int) ((px - col * GameConfig.CELL_SIZE) / GameConfig.BRICK_SUBCELL_PX);
        int subRow = (int) ((py - row * GameConfig.CELL_SIZE) / GameConfig.BRICK_SUBCELL_PX);
        return hasSubBrick(col, row,
            Math.clamp(subCol, 0, GameConfig.BRICK_SUBGRID - 1),
            Math.clamp(subRow, 0, GameConfig.BRICK_SUBGRID - 1));
    }

    public int getHealthAt(int col, int row) {
        if (!isInBounds(col, row)) {
            return 0;
        }
        if (grid[row][col] == TileType.BRIDGE) {
            return bridgeHealth[row][col];
        }
        int mask = getBrickSubMask(col, row);
        if (mask == 0) {
            return 0;
        }
        int subCount = Integer.bitCount(mask);
        return (subCount + GameConfig.BRICK_SUBGRID - 1) / GameConfig.BRICK_SUBGRID;
    }

    /**
     * Damage a destructible {@link TileType#BRIDGE} span. When its HP reaches 0,
     * the bridge collapses into impassable {@link TileType#WATER}!
     *
     * @return remaining bridge HP (0 if collapsed into WATER)
     */
    public int damageBridgeAt(int col, int row, int damage) {
        if (!isInBounds(col, row) || grid[row][col] != TileType.BRIDGE) {
            return 0;
        }
        bridgeHealth[row][col] = Math.max(0, bridgeHealth[row][col] - Math.max(1, damage));
        if (bridgeHealth[row][col] == 0) {
            grid[row][col] = TileType.WATER;
            return 0;
        }
        return bridgeHealth[row][col];
    }

    public int damageAt(int col, int row) {
        return damageAt(col, row, Direction.DOWN);
    }

    public int damageAt(int col, int row, Direction bulletDirection) {
        double centerX = col * GameConfig.CELL_SIZE + GameConfig.HALF_CELL_SIZE;
        double centerY = row * GameConfig.CELL_SIZE + GameConfig.HALF_CELL_SIZE;
        return damageAt(col, row, bulletDirection, centerX, centerY);
    }

    public int damageAt(
            int col, int row, Direction bulletDirection, double impactX, double impactY) {
        if (!isInBounds(col, row)) {
            return 0;
        }
        if (grid[row][col] == TileType.BRIDGE) {
            return damageBridgeAt(col, row, 1);
        }
        if (grid[row][col] != TileType.BLOCKS) {
            return 0;
        }

        int mask = brickSubMask[row][col];
        double baseX = col * GameConfig.CELL_SIZE;
        double baseY = row * GameConfig.CELL_SIZE;
        double blast = GameConfig.BULLET_BRICK_BLAST_RADIUS_PX;
        int n = GameConfig.BRICK_SUBGRID;
        int subPx = GameConfig.BRICK_SUBCELL_PX;

        if (bulletDirection.isVertical()) {
            double minBlastX = impactX - blast;
            double maxBlastX = impactX + blast;
            int targetColsMask = 0;
            for (int sc = 0; sc < n; sc++) {
                double scLeft = baseX + sc * subPx;
                double scRight = scLeft + subPx;
                if (maxBlastX > scLeft && minBlastX < scRight) {
                    targetColsMask |= (1 << sc);
                }
            }
            if (targetColsMask != 0) {
                if (bulletDirection == Direction.DOWN) {
                    for (int sr = 0; sr < n; sr++) {
                        int rowSlice = (mask >>> (sr * n)) & targetColsMask;
                        if (rowSlice != 0) {
                            mask &= ~(targetColsMask << (sr * n));
                            break;
                        }
                    }
                } else {
                    for (int sr = n - 1; sr >= 0; sr--) {
                        int rowSlice = (mask >>> (sr * n)) & targetColsMask;
                        if (rowSlice != 0) {
                            mask &= ~(targetColsMask << (sr * n));
                            break;
                        }
                    }
                }
            }
        } else {
            double minBlastY = impactY - blast;
            double maxBlastY = impactY + blast;
            boolean[] targetRows = new boolean[n];
            boolean anyRow = false;
            for (int sr = 0; sr < n; sr++) {
                double srTop = baseY + sr * subPx;
                double srBottom = srTop + subPx;
                if (maxBlastY > srTop && minBlastY < srBottom) {
                    targetRows[sr] = true;
                    anyRow = true;
                }
            }
            if (anyRow) {
                if (bulletDirection == Direction.RIGHT) {
                    for (int sc = 0; sc < n; sc++) {
                        if (hasAnyRowInCol(mask, sc, targetRows)) {
                            mask = clearColInRows(mask, sc, targetRows);
                            break;
                        }
                    }
                } else {
                    for (int sc = n - 1; sc >= 0; sc--) {
                        if (hasAnyRowInCol(mask, sc, targetRows)) {
                            mask = clearColInRows(mask, sc, targetRows);
                            break;
                        }
                    }
                }
            }
        }

        brickSubMask[row][col] = mask;
        if (mask == 0) {
            grid[row][col] = TileType.EMPTY;
            return 0;
        }
        return getHealthAt(col, row);
    }

    private static boolean hasAnyRowInCol(int mask, int sc, boolean[] targetRows) {
        for (int sr = 0; sr < GameConfig.BRICK_SUBGRID; sr++) {
            if (targetRows[sr] && ((mask >>> (sr * GameConfig.BRICK_SUBGRID + sc)) & 1) != 0) {
                return true;
            }
        }
        return false;
    }

    private static int clearColInRows(int mask, int sc, boolean[] targetRows) {
        for (int sr = 0; sr < GameConfig.BRICK_SUBGRID; sr++) {
            if (targetRows[sr]) {
                mask &= ~(1 << (sr * GameConfig.BRICK_SUBGRID + sc));
            }
        }
        return mask;
    }

    public void destroyBaseAt(int col, int row) {
        if (isInBounds(col, row) && grid[row][col] == TileType.BIRD) {
            grid[row][col] = TileType.EMPTY;
            baseDestroyed = true;
        }
    }

    public RectBounds getTileBounds(int col, int row) {
        double baseX = col * GameConfig.CELL_SIZE;
        double baseY = row * GameConfig.CELL_SIZE;
        if (!isInBounds(col, row)) {
            return new RectBounds(baseX, baseY, GameConfig.CELL_SIZE, GameConfig.CELL_SIZE);
        }
        if (grid[row][col] == TileType.BLOCKS) {
            int mask = brickSubMask[row][col];
            if (mask == 0) {
                return new RectBounds(baseX, baseY, 0, 0);
            }
            int n = GameConfig.BRICK_SUBGRID;
            int minSc = n, maxSc = -1, minSr = n, maxSr = -1;
            for (int sr = 0; sr < n; sr++) {
                for (int sc = 0; sc < n; sc++) {
                    if (((mask >>> (sr * n + sc)) & 1) != 0) {
                        minSc = Math.min(minSc, sc);
                        maxSc = Math.max(maxSc, sc);
                        minSr = Math.min(minSr, sr);
                        maxSr = Math.max(maxSr, sr);
                    }
                }
            }
            int subPx = GameConfig.BRICK_SUBCELL_PX;
            return new RectBounds(
                baseX + minSc * subPx,
                baseY + minSr * subPx,
                (maxSc - minSc + 1) * subPx,
                (maxSr - minSr + 1) * subPx
            );
        }
        return new RectBounds(baseX, baseY, GameConfig.CELL_SIZE, GameConfig.CELL_SIZE);
    }

    public boolean isPassableAt(int col, int row) {
        return getTileAt(col, row).isPassable();
    }

    public boolean isBulletPassableAt(int col, int row) {
        return getTileAt(col, row).isBulletPassable();
    }

    public List<String> toFlatList() {
        List<String> result = new ArrayList<>(gridSize * gridSize);
        for (int row = 0; row < gridSize; row++) {
            for (int col = 0; col < gridSize; col++) {
                GridPos pos = new GridPos(col, row);
                if (pos.equals(playerSpawnPos) && grid[row][col] == TileType.EMPTY) {
                    result.add(String.valueOf(TileType.TANK_PLAYER_UP.getId()));
                } else if (pos.equals(player2SpawnPos) && grid[row][col] == TileType.EMPTY) {
                    result.add(String.valueOf(TileType.TANK_PLAYER2_UP.getId()));
                } else {
                    result.add(String.valueOf(grid[row][col].getId()));
                }
            }
        }
        return result;
    }

    public boolean isInBounds(int col, int row) {
        return col >= 0 && col < gridSize && row >= 0 && row < gridSize;
    }

    public MapSize getMapSize() { return mapSize; }
    public int getGridSize() { return gridSize; }
    public int getPixelSize() { return pixelSize; }

    public double getPlayerSpawnX() {
        return playerSpawnPos != null ? playerSpawnPos.pixelX() + 1 : 0;
    }

    public double getPlayerSpawnY() {
        return playerSpawnPos != null ? playerSpawnPos.pixelY() + 1 : 0;
    }

    public double getPlayer2SpawnX() {
        return resolvePlayer2SpawnPos().pixelX() + 1;
    }

    public double getPlayer2SpawnY() {
        return resolvePlayer2SpawnPos().pixelY() + 1;
    }

    public GridPos getPlayerSpawnPos() { return playerSpawnPos; }
    public void setPlayerSpawnPos(GridPos pos) { this.playerSpawnPos = pos; }

    public GridPos getPlayer2SpawnPos() { return player2SpawnPos; }
    public void setPlayer2SpawnPos(GridPos pos) { this.player2SpawnPos = pos; }

    public GridPos getBasePos() { return basePos; }
    public boolean isBaseDestroyed() { return baseDestroyed; }

    public List<GridPos> getEnemySpawnPositions() {
        return Collections.unmodifiableList(enemySpawnPositions);
    }
}
