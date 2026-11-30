package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.DoublePredicate;
import java.util.random.RandomGenerator;

/**
 * Pure-math collision detection supporting dynamic {@link MapSize}s, arbitrary tank footprints
 * (standard 38x38 tanks and 76x76 2x2 Mega-Boss), 4x4 sub-bricks, road boosts, and ice drift.
 * Zero JavaFX dependencies.
 */
public class CollisionDetector {

    private static final int TANK_COLLISION_INSET = 2;
    private static final double BULLET_CANCEL_RADIUS = GameConfig.BULLET_RADIUS + 3.0;

    public boolean canTankMove(Tank tank, GameMap map) {
        return canTankOccupyForMove(tank, tank.nextX(), tank.nextY(), map);
    }

    public boolean canTankMove(Tank tank, GameMap map, Collection<Tank> otherTanks) {
        double nx = tank.nextX();
        double ny = tank.nextY();
        return canTankOccupyForMove(tank, nx, ny, map)
            && !wouldCollideWithOtherTank(tank, nx, ny, otherTanks);
    }

    public boolean canTankMoveByStep(Tank tank, int step, GameMap map, Collection<Tank> otherTanks) {
        double nx = tank.nextX(step);
        double ny = tank.nextY(step);
        return canTankOccupyForMove(tank, nx, ny, map)
            && !wouldCollideWithOtherTank(tank, nx, ny, otherTanks);
    }

    /**
     * Non-mutating query checking whether {@code tank} could advance or corner-slide into
     * {@code candidateDir} on the current tick (essential for entering 1-cell bridges cleanly).
     */
    public boolean canTankMoveWithCornerSlide(
            Tank tank, Direction candidateDir, GameMap map, Collection<Tank> otherTanks) {
        double origX = tank.getX();
        double origY = tank.getY();
        Direction origDir = tank.getDirection();
        try {
            tank.setDirection(candidateDir);
            return tryMoveWithCornerSlide(tank, map, otherTanks);
        } finally {
            tank.setX(origX);
            tank.setY(origY);
            tank.setDirection(origDir);
        }
    }

    public TileType getTileUnderTankCenter(Tank tank, GameMap map) {
        double centerX = tank.getX() + tank.getSizePx() * 0.5;
        double centerY = tank.getY() + tank.getSizePx() * 0.5;
        GridPos cell = GridPos.fromPixel(centerX, centerY);
        return map.getTileAt(cell.col(), cell.row());
    }

    public boolean isTankOnIce(Tank tank, GameMap map) {
        return getTileUnderTankCenter(tank, map) == TileType.ICE;
    }

    public int computeEffectiveSpeed(Tank tank, GameMap map) {
        if (getTileUnderTankCenter(tank, map) == TileType.ROAD) {
            return tank.getSpeed() + GameConfig.ROAD_SPEED_BONUS;
        }
        return tank.getSpeed();
    }

    public boolean canTankOccupy(double candidateX, double candidateY, GameMap map) {
        return canTankOccupy(candidateX, candidateY, GameConfig.TANK_SIZE, map);
    }

    /**
     * Check if a tank of footprint {@code sizePx x sizePx} at (candidateX, candidateY)
     * fits within {@code map.getPixelSize()} and does not overlap solid tiles or sub-bricks.
     */
    public boolean canTankOccupy(double candidateX, double candidateY, int sizePx, GameMap map) {
        int mapPixels = map.getPixelSize();
        int gridSize = map.getGridSize();

        if (candidateX < 0
                || candidateX + sizePx > mapPixels
                || candidateY < 0
                || candidateY + sizePx > mapPixels) {
            return false;
        }

        double minX = candidateX + TANK_COLLISION_INSET;
        double minY = candidateY + TANK_COLLISION_INSET;
        double maxX = candidateX + sizePx - TANK_COLLISION_INSET;
        double maxY = candidateY + sizePx - TANK_COLLISION_INSET;

        int startCol = Math.max(0, (int) (minX / GameConfig.CELL_SIZE));
        int endCol = Math.min(gridSize - 1, (int) (maxX / GameConfig.CELL_SIZE));
        int startRow = Math.max(0, (int) (minY / GameConfig.CELL_SIZE));
        int endRow = Math.min(gridSize - 1, (int) (maxY / GameConfig.CELL_SIZE));

        for (int row = startRow; row <= endRow; row++) {
            for (int col = startCol; col <= endCol; col++) {
                TileType tile = map.getTileAt(col, row);
                if (tile.isPassable()) {
                    continue;
                }
                if (tile == TileType.BLOCKS) {
                    if (overlapsAnySubBrick(minX, minY, maxX, maxY, map, col, row)) {
                        return false;
                    }
                } else {
                    RectBounds tileBounds = map.getTileBounds(col, row);
                    if (overlapsTile(minX, minY, maxX, maxY, tileBounds)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Movement-aware occupancy check with anti-soft-lock depenetration: if {@code tank} already
     * overlaps an impassable tile (e.g. a {@code FORTRESS} wall or collapsed {@code BRIDGE}),
     * permits moves that strictly increase separation from that tile without entering new obstacles.
     */
    public boolean canTankOccupyForMove(Tank tank, double candidateX, double candidateY, GameMap map) {
        int sizePx = tank.getSizePx();
        int mapPixels = map.getPixelSize();
        int gridSize = map.getGridSize();

        if (candidateX < 0
                || candidateX + sizePx > mapPixels
                || candidateY < 0
                || candidateY + sizePx > mapPixels) {
            return false;
        }

        double minX = candidateX + TANK_COLLISION_INSET;
        double minY = candidateY + TANK_COLLISION_INSET;
        double maxX = candidateX + sizePx - TANK_COLLISION_INSET;
        double maxY = candidateY + sizePx - TANK_COLLISION_INSET;

        double curMinX = tank.getX() + TANK_COLLISION_INSET;
        double curMinY = tank.getY() + TANK_COLLISION_INSET;
        double curMaxX = tank.getX() + sizePx - TANK_COLLISION_INSET;
        double curMaxY = tank.getY() + sizePx - TANK_COLLISION_INSET;

        int startCol = Math.max(0, (int) (minX / GameConfig.CELL_SIZE));
        int endCol = Math.min(gridSize - 1, (int) (maxX / GameConfig.CELL_SIZE));
        int startRow = Math.max(0, (int) (minY / GameConfig.CELL_SIZE));
        int endRow = Math.min(gridSize - 1, (int) (maxY / GameConfig.CELL_SIZE));

        for (int row = startRow; row <= endRow; row++) {
            for (int col = startCol; col <= endCol; col++) {
                TileType tile = map.getTileAt(col, row);
                if (tile.isPassable()) {
                    continue;
                }
                if (tile == TileType.BLOCKS) {
                    if (overlapsAnySubBrick(minX, minY, maxX, maxY, map, col, row)) {
                        return false;
                    }
                } else {
                    RectBounds tileBounds = map.getTileBounds(col, row);
                    if (overlapsTile(minX, minY, maxX, maxY, tileBounds)) {
                        boolean alreadyOverlapping = overlapsTile(
                            curMinX, curMinY, curMaxX, curMaxY, tileBounds
                        );
                        if (alreadyOverlapping) {
                            double tileCx = tileBounds.x() + tileBounds.width() * 0.5;
                            double tileCy = tileBounds.y() + tileBounds.height() * 0.5;
                            double curDistSq = centerDistSq(
                                tank.getX() + sizePx * 0.5, tank.getY() + sizePx * 0.5, tileCx, tileCy
                            );
                            double nextDistSq = centerDistSq(
                                candidateX + sizePx * 0.5, candidateY + sizePx * 0.5, tileCx, tileCy
                            );
                            if (nextDistSq > curDistSq) {
                                continue;
                            }
                        }
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public boolean doesTankInsetOverlapCell(Tank tank, GridPos cell) {
        if (tank == null || !tank.isAlive() || cell == null) {
            return false;
        }
        int sizePx = tank.getSizePx();
        double minX = tank.getX() + TANK_COLLISION_INSET;
        double minY = tank.getY() + TANK_COLLISION_INSET;
        double maxX = tank.getX() + sizePx - TANK_COLLISION_INSET;
        double maxY = tank.getY() + sizePx - TANK_COLLISION_INSET;
        RectBounds cellBounds = new RectBounds(
            cell.pixelX(), cell.pixelY(), GameConfig.CELL_SIZE, GameConfig.CELL_SIZE
        );
        return overlapsTile(minX, minY, maxX, maxY, cellBounds);
    }

    /**
     * Pushes a partially overhanging tank cleanly onto adjacent solid ground away from
     * {@code blockedCell} (used when a {@link TileType#BRIDGE} collapses while only a tank's
     * bumper/edge was touching it).
     */
    public boolean tryNudgeTankOutOfCell(
            Tank tank, GridPos blockedCell, GameMap map, Collection<Tank> otherTanks) {
        if (!doesTankInsetOverlapCell(tank, blockedCell)) {
            return true;
        }
        int sizePx = tank.getSizePx();
        double wx = blockedCell.pixelX();
        double wy = blockedCell.pixelY();
        double cx = tank.getX() + sizePx * 0.5;
        double cy = tank.getY() + sizePx * 0.5;

        double pushLeftX = wx - sizePx + TANK_COLLISION_INSET - 1.0;
        double pushRightX = wx + GameConfig.CELL_SIZE - TANK_COLLISION_INSET;
        double pushUpY = wy - sizePx + TANK_COLLISION_INSET - 1.0;
        double pushDownY = wy + GameConfig.CELL_SIZE - TANK_COLLISION_INSET;

        List<double[]> candidates = new ArrayList<>(8);
        if (cx < wx) {
            candidates.add(new double[]{pushLeftX, tank.getY()});
        } else if (cx >= wx + GameConfig.CELL_SIZE) {
            candidates.add(new double[]{pushRightX, tank.getY()});
        }
        if (cy < wy) {
            candidates.add(new double[]{tank.getX(), pushUpY});
        } else if (cy >= wy + GameConfig.CELL_SIZE) {
            candidates.add(new double[]{tank.getX(), pushDownY});
        }

        // Diagonal corner-graze fallbacks + cardinal pushes
        candidates.add(new double[]{pushLeftX, tank.getY()});
        candidates.add(new double[]{pushRightX, tank.getY()});
        candidates.add(new double[]{tank.getX(), pushUpY});
        candidates.add(new double[]{tank.getX(), pushDownY});
        candidates.add(new double[]{pushLeftX, pushUpY});
        candidates.add(new double[]{pushRightX, pushUpY});
        candidates.add(new double[]{pushLeftX, pushDownY});
        candidates.add(new double[]{pushRightX, pushDownY});

        candidates.sort((a, b) -> Double.compare(
            centerDistSq(a[0], a[1], tank.getX(), tank.getY()),
            centerDistSq(b[0], b[1], tank.getX(), tank.getY())
        ));

        for (double[] cand : candidates) {
            double nx = cand[0];
            double ny = cand[1];
            if (canTankOccupy(nx, ny, sizePx, map)
                    && !wouldCollideWithOtherTank(tank, nx, ny, otherTanks)) {
                tank.setX(nx);
                tank.setY(ny);
                tank.clearIceMomentum();
                return true;
            }
        }
        return false;
    }

    private static boolean overlapsAnySubBrick(
            double minX, double minY, double maxX, double maxY, GameMap map, int col, int row) {
        double baseX = col * GameConfig.CELL_SIZE;
        double baseY = row * GameConfig.CELL_SIZE;
        int subPx = GameConfig.BRICK_SUBCELL_PX;
        int n = GameConfig.BRICK_SUBGRID;

        for (int sr = 0; sr < n; sr++) {
            double sbTop = baseY + sr * subPx;
            double sbBottom = sbTop + subPx;
            if (maxY < sbTop || minY >= sbBottom) {
                continue;
            }
            for (int sc = 0; sc < n; sc++) {
                if (!map.hasSubBrick(col, row, sc, sr)) {
                    continue;
                }
                double sbLeft = baseX + sc * subPx;
                double sbRight = sbLeft + subPx;
                if (maxX >= sbLeft && minX < sbRight) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean tryMoveWithCornerSlide(Tank tank, GameMap map, Collection<Tank> otherTanks) {
        int desiredStep = computeEffectiveSpeed(tank, map);
        int sizePx = tank.getSizePx();

        for (int s = desiredStep; s >= 1; s--) {
            if (canTankMoveByStep(tank, s, map, otherTanks)) {
                tank.applyMove(s);
                return true;
            }
        }

        Direction dir = tank.getDirection();
        int step = tank.getSpeed();
        int mapPixels = map.getPixelSize();
        double laneOffset = (sizePx == GameConfig.BOSS_TANK_SIZE) ? 2.0 : 1.0;

        if (dir.isVertical()) {
            double forwardY = tank.getY() + dir.getDy() * step;
            Double alignedX = findNearestPassableLane(
                tank.getX(),
                candX -> canTankOccupy(candX, forwardY, sizePx, map)
                    && !wouldCollideWithOtherTank(tank, candX, forwardY, otherTanks),
                sizePx,
                laneOffset,
                mapPixels
            );
            if (alignedX != null) {
                double diff = alignedX - tank.getX();
                double nudge = Math.copySign(Math.min(step, Math.abs(diff)), diff);
                double nudgedX = tank.getX() + nudge;
                if (canTankOccupy(nudgedX, tank.getY(), sizePx, map)
                        && !wouldCollideWithOtherTank(tank, nudgedX, tank.getY(), otherTanks)) {
                    tank.setX(nudgedX);
                    if (Math.abs(alignedX - tank.getX()) < 0.001
                            && canTankMoveByStep(tank, step, map, otherTanks)) {
                        tank.applyMove(step);
                    }
                    return true;
                }
            }
        } else {
            double forwardX = tank.getX() + dir.getDx() * step;
            Double alignedY = findNearestPassableLane(
                tank.getY(),
                candY -> canTankOccupy(forwardX, candY, sizePx, map)
                    && !wouldCollideWithOtherTank(tank, forwardX, candY, otherTanks),
                sizePx,
                laneOffset,
                mapPixels
            );
            if (alignedY != null) {
                double diff = alignedY - tank.getY();
                double nudge = Math.copySign(Math.min(step, Math.abs(diff)), diff);
                double nudgedY = tank.getY() + nudge;
                if (canTankOccupy(tank.getX(), nudgedY, sizePx, map)
                        && !wouldCollideWithOtherTank(tank, tank.getX(), nudgedY, otherTanks)) {
                    tank.setY(nudgedY);
                    if (Math.abs(alignedY - tank.getY()) < 0.001
                            && canTankMoveByStep(tank, step, map, otherTanks)) {
                        tank.applyMove(step);
                    }
                    return true;
                }
            }
        }

        return false;
    }

    public boolean wouldCollideWithOtherTank(
            Tank mover, double nextX, double nextY, Collection<Tank> others) {
        if (others == null || others.isEmpty()) {
            return false;
        }
        RectBounds nextBounds = mover.boundsAt(nextX, nextY);
        RectBounds currentBounds = mover.bounds();

        for (Tank other : others) {
            if (other == mover || !other.isAlive()) {
                continue;
            }
            RectBounds otherBounds = other.bounds();
            if (nextBounds.intersects(otherBounds)) {
                if (currentBounds.intersects(otherBounds)) {
                    double currentDistSq = centerDistSq(mover.getX(), mover.getY(), other.getX(), other.getY());
                    double nextDistSq = centerDistSq(nextX, nextY, other.getX(), other.getY());
                    if (nextDistSq > currentDistSq) {
                        continue;
                    }
                }
                return true;
            }
        }
        return false;
    }

    public boolean isSpawnAreaClear(double spawnX, double spawnY, Collection<Tank> tanks) {
        return isSpawnAreaClear(spawnX, spawnY, GameConfig.TANK_SIZE, tanks);
    }

    public boolean isSpawnAreaClear(double spawnX, double spawnY, int sizePx, Collection<Tank> tanks) {
        if (tanks == null || tanks.isEmpty()) {
            return true;
        }
        RectBounds pad = new RectBounds(spawnX, spawnY, sizePx, sizePx);
        for (Tank tank : tanks) {
            if (tank.isAlive() && pad.intersects(tank.bounds())) {
                return false;
            }
        }
        return true;
    }

    public Optional<GridPos> findRandomPassableCellForPowerUp(GameMap map, RandomGenerator random) {
        List<GridPos> candidates = new ArrayList<>();
        int size = map.getGridSize();
        for (int row = 1; row < size - 1; row++) {
            for (int col = 0; col < size; col++) {
                TileType t = map.getTileAt(col, row);
                if (t == TileType.EMPTY || t == TileType.ROAD || t == TileType.GRASS || t == TileType.ICE) {
                    GridPos pos = new GridPos(col, row);
                    if (!pos.equals(map.getBasePos())) {
                        candidates.add(pos);
                    }
                }
            }
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(candidates.get(random.nextInt(candidates.size())));
    }

    public boolean checkTankVsPowerUp(Tank tank, PowerUp powerUp, long nowMs) {
        if (tank == null || !tank.isAlive() || powerUp == null || powerUp.isExpired(nowMs)) {
            return false;
        }
        return tank.bounds().intersects(powerUp.bounds());
    }

    public List<GridPos> findBulletHitCells(Bullet bullet, GameMap map) {
        double bx = bullet.getX();
        double by = bullet.getY();
        double r = GameConfig.BULLET_RADIUS;
        int mapPixels = map.getPixelSize();

        double[] sampleX;
        double[] sampleY;
        if (bullet.getDirection().isVertical()) {
            sampleX = new double[]{bx, bx - r, bx + r};
            sampleY = new double[]{by, by, by};
        } else {
            sampleX = new double[]{bx, bx, bx};
            sampleY = new double[]{by, by - r, by + r};
        }

        List<GridPos> hitCells = new ArrayList<>(2);
        for (int i = 0; i < sampleX.length; i++) {
            double sx = sampleX[i];
            double sy = sampleY[i];
            if (sx < 0 || sx >= mapPixels || sy < 0 || sy >= mapPixels) {
                continue;
            }
            GridPos cell = GridPos.fromPixel(sx, sy);
            if (map.isBulletPassableAt(cell.col(), cell.row())) {
                continue;
            }
            TileType tile = map.getTileAt(cell.col(), cell.row());
            if (tile == TileType.BRIDGE && bullet.isStandingBridgeCellAtFire(cell)) {
                continue;
            }
            boolean solidHit = (tile == TileType.BLOCKS)
                ? map.hasSubBrickAtPixel(sx, sy)
                : true;
            if (solidHit && !hitCells.contains(cell)) {
                hitCells.add(cell);
            }
        }
        return hitCells;
    }

    public TileType checkBulletCollision(Bullet bullet, GameMap map) {
        List<GridPos> hits = findBulletHitCells(bullet, map);
        if (hits.isEmpty()) {
            return null;
        }
        GridPos primary = hits.get(0);
        return map.getTileAt(primary.col(), primary.row());
    }

    public GridPos getBulletGridPos(Bullet bullet) {
        return GridPos.fromPixel(bullet.getX(), bullet.getY());
    }

    public boolean checkBulletVsTank(Bullet bullet, Tank tank) {
        if (tank == null || !tank.isAlive()) {
            return false;
        }
        return tank.bounds().containsPoint(bullet.getX(), bullet.getY())
            || bullet.bounds().intersects(tank.bounds());
    }

    public Tank checkBulletVsEnemies(Bullet bullet, List<Tank> enemies) {
        for (Tank enemy : enemies) {
            if (checkBulletVsTank(bullet, enemy)) {
                return enemy;
            }
        }
        return null;
    }

    public boolean checkBulletVsBullet(Bullet first, Bullet second) {
        if (!first.isAlive() || !second.isAlive() || first.getOwner() == second.getOwner()) {
            return false;
        }
        double dx = first.getX() - second.getX();
        double dy = first.getY() - second.getY();
        double maxDist = BULLET_CANCEL_RADIUS * 2;
        return (dx * dx + dy * dy) <= (maxDist * maxDist);
    }

    /**
     * Searches all half-cell lane coordinates within {@link GameConfig#TURN_SNAP_TOLERANCE_PX}
     * of {@code pos} (closest first) and returns the nearest lane whose forward entrance is passable.
     * Prevents half-cell water seams from rejecting valid full-cell bridge turns!
     */
    private static Double findNearestPassableLane(
            double pos,
            DoublePredicate isLanePassable,
            int sizePx,
            double offset,
            int mapPixels) {
        long centerIdx = Math.round((pos - offset) / GameConfig.HALF_CELL_SIZE);
        Double bestLane = null;
        double bestDist = Double.MAX_VALUE;

        for (long k = centerIdx - 1; k <= centerIdx + 1; k++) {
            double candidate = Math.clamp(
                k * GameConfig.HALF_CELL_SIZE + offset, 0.0, mapPixels - sizePx
            );
            double dist = Math.abs(candidate - pos);
            if (dist > 0.0 && dist <= GameConfig.TURN_SNAP_TOLERANCE_PX && dist < bestDist) {
                if (isLanePassable.test(candidate)) {
                    bestDist = dist;
                    bestLane = candidate;
                }
            }
        }
        return bestLane;
    }

    private static boolean overlapsTile(
            double minX, double minY, double maxX, double maxY, RectBounds tileBounds) {
        return tileBounds.width() > 0
            && tileBounds.height() > 0
            && maxX >= tileBounds.x()
            && minX < tileBounds.right()
            && maxY >= tileBounds.y()
            && minY < tileBounds.bottom();
    }

    private static double centerDistSq(double x1, double y1, double x2, double y2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        return dx * dx + dy * dy;
    }
}
