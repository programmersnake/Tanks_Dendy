package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.random.RandomGenerator;

/**
 * Deterministic, archetype-aware tactical AI for enemy tanks:
 * <ul>
 *   <li><b>Bridge Preservation &amp; Crossing Intelligence</b>: Never fires into {@link TileType#BRIDGE}
 *       spans unless a player tank is directly in front of the bridge, turns 90&deg; onto bridge entrances
 *       immediately when skirting rivers (using corner-slide lane tolerances), stays committed while
 *       crossing multi-tile bridges, and supports both {@code 1x1} tanks and {@code 2x2} Mega-Bosses.</li>
 *   <li><b>SNIPER &amp; BOSS Line-of-Sight</b>: Scans horizontal and vertical corridors toward
 *       living players and the Eagle Base ({@link TileType#BIRD}), snapping aim and holding trigger
 *       discipline for instant high-velocity shots along clear lanes.</li>
 *   <li><b>Weighted Grid Pathfinding</b>: Routes around impassable {@link TileType#WATER} and
 *       {@link TileType#METAL} over {@link TileType#BRIDGE} crossings while preferring open lanes
 *       (cost {@code 1}) over breaching {@link TileType#BLOCKS} (cost {@code 6}).</li>
 * </ul>
 * Pure engine logic — zero JavaFX or wall-clock dependencies.
 */
public class EnemyAI {

    private static final int OPEN_STEP_COST = 1;
    private static final int BRICK_BREACH_COST = 6;
    private static final long LOS_SNAP_COOLDOWN_MS = 350L;
    private static final long WAYPOINT_TURN_MIN_INTERVAL_MS = 120L;

    private final CollisionDetector collisionDetector;
    private final RandomGenerator random;

    public EnemyAI(CollisionDetector collisionDetector) {
        this(collisionDetector, new Random());
    }

    public EnemyAI(CollisionDetector collisionDetector, RandomGenerator random) {
        this.collisionDetector = collisionDetector;
        this.random = random;
    }

    public long updateDirection(
            Tank enemy, GameMap map, long lastDirectionChangeTime, long currentTimeMs) {
        return updateDirection(enemy, map, Collections.emptyList(), lastDirectionChangeTime, currentTimeMs);
    }

    public long updateDirection(
            Tank enemy,
            GameMap map,
            Collection<Tank> otherTanks,
            long lastDirectionChangeTime,
            long currentTimeMs) {
        EnemyType type = enemy.getEnemyType() != null ? enemy.getEnemyType() : EnemyType.BASIC;

        // 1. SNIPER & BOSS opportunistic line-of-sight lock onto players or Eagle Base
        if ((type == EnemyType.SNIPER || type == EnemyType.BOSS)
                && (currentTimeMs - lastDirectionChangeTime) >= LOS_SNAP_COOLDOWN_MS) {
            Optional<Direction> losDir = findLineOfSightDirection(enemy, map, otherTanks);
            if (losDir.isPresent()) {
                if (enemy.getDirection() != losDir.get()) {
                    enemy.setDirection(losDir.get());
                    return currentTimeMs;
                }
                return lastDirectionChangeTime;
            }
        }

        boolean isBlocked = !collisionDetector.canTankMoveWithCornerSlide(
            enemy, enemy.getDirection(), map, otherTanks
        );

        // 2. Stay committed while actively crossing a BRIDGE so timers never turn tanks back mid-span!
        if (!isBlocked && map != null && isTankOverlappingBridge(enemy, map)) {
            GridPos goal = choosePrimaryObjective(enemy, map, otherTanks);
            Optional<Direction> opt = findShortestPathStepForTank(enemy, goal, map);
            if (opt.isEmpty() || opt.get() == enemy.getDirection()) {
                return lastDirectionChangeTime;
            }
        }

        // 3. Optimal Corner / Bridge-Column Turn Detection:
        //    Pathfinding breaks equal-cost ties in favor of enemy.getDirection(). Therefore,
        //    whenever optDir switches to a perpendicular 90° direction, the tank has just reached
        //    the exact column/row of its bridge or corridor opening and continuing straight would overshoot!
        if (!isBlocked
                && map != null
                && (currentTimeMs - lastDirectionChangeTime) >= WAYPOINT_TURN_MIN_INTERVAL_MS
                && isNearCellLaneForTurn(enemy)) {
            boolean riverMap = mapContainsWaterOrBridge(map);
            if (riverMap || type == EnemyType.FAST || isAdjacentToBarrier(enemy, map)) {
                GridPos goal = choosePrimaryObjective(enemy, map, otherTanks);
                Optional<Direction> optDir = findShortestPathStepForTank(
                    enemy, goal, map, enemy.getDirection()
                );
                if (optDir.isPresent()) {
                    Direction candidate = optDir.get();
                    Direction current = enemy.getDirection();
                    boolean isPerpendicularTurn = (candidate != current && candidate != current.opposite());
                    if (isPerpendicularTurn
                            && collisionDetector.canTankMoveWithCornerSlide(enemy, candidate, map, otherTanks)) {
                        enemy.setDirection(candidate);
                        return currentTimeMs;
                    }
                }
            }
        }

        boolean timeToChange =
            (currentTimeMs - lastDirectionChangeTime) >= GameConfig.ENEMY_DIRECTION_CHANGE_MS;

        if (isBlocked || timeToChange) {
            Direction newDir = pickDirection(enemy, type, map, otherTanks);
            enemy.setDirection(newDir);
            return currentTimeMs;
        }
        return lastDirectionChangeTime;
    }

    public void tryMove(Tank enemy, GameMap map) {
        tryMove(enemy, map, Collections.emptyList());
    }

    public void tryMove(Tank enemy, GameMap map, Collection<Tank> otherTanks) {
        collisionDetector.tryMoveWithCornerSlide(enemy, map, otherTanks);
    }

    public boolean shouldShoot(Tank enemy, long currentTimeMs) {
        return enemy.canShoot(currentTimeMs);
    }

    /**
     * Context-aware fire control:
     * <ul>
     *   <li><b>Bridge Fire-Discipline</b>: Enemies hold fire when their shell would strike a
     *       {@link TileType#BRIDGE} before any player tank, preventing enemies from blowing up
     *       their own river crossings!</li>
     *   <li><b>Sniper Trigger Discipline</b>: {@link EnemyType#SNIPER} fires immediately on
     *       sightline lock or brick cover, while saving cooldown briefly in empty corridors.</li>
     * </ul>
     */
    public boolean shouldShoot(
            Tank enemy, GameMap map, Collection<Tank> allTanks, long currentTimeMs) {
        if (!enemy.canShoot(currentTimeMs)) {
            return false;
        }
        if (map != null && wouldHitBridgeBeforePlayer(enemy, map, allTanks)) {
            return false;
        }

        EnemyType type = enemy.getEnemyType() != null ? enemy.getEnemyType() : EnemyType.BASIC;
        if (type != EnemyType.SNIPER || map == null) {
            return true;
        }

        if (hasLineOfSightAlong(enemy, enemy.getDirection(), map, allTanks)) {
            return true;
        }
        if (hasDestructibleObstacleAhead(enemy, map, 2)) {
            return true;
        }
        return (currentTimeMs - enemy.getLastShotTimeMs()) >= enemy.getShotCooldownMs() * 2L;
    }

    /**
     * Returns {@code true} if firing {@code enemy}'s cannon right now would hit a destructible
     * {@link TileType#BRIDGE} tile before hitting any living player tank or solid wall.
     */
    public boolean wouldHitBridgeBeforePlayer(
            Tank enemy, GameMap map, Collection<Tank> allTanks) {
        if (map == null) {
            return false;
        }
        int mapPixels = map.getPixelSize();
        Direction dir = enemy.getDirection();
        List<Bullet> testProjectiles = enemy.fireProjectiles();

        for (Bullet proj : testProjectiles) {
            double nearestPlayerDist = findNearestPlayerRayHitDistance(
                proj.getX(), proj.getY(), dir, allTanks
            );

            double x = proj.getX();
            double y = proj.getY();
            double stepPx = 8.0;
            double traveled = 0.0;

            while (x >= 0 && x < mapPixels && y >= 0 && y < mapPixels) {
                if (traveled >= nearestPlayerDist) {
                    break; // Hits a living player before reaching any bridge!
                }
                GridPos cell = GridPos.fromPixel(x, y);
                TileType tile = map.getTileAt(cell.col(), cell.row());
                if (tile == TileType.BRIDGE) {
                    return true;
                }
                if (tile == TileType.METAL || tile == TileType.BIRD) {
                    break;
                }
                if (tile == TileType.BLOCKS && map.hasSubBrickAtPixel(x, y)) {
                    break;
                }
                x += dir.getDx() * stepPx;
                y += dir.getDy() * stepPx;
                traveled += stepPx;
            }
        }
        return false;
    }

    private static double findNearestPlayerRayHitDistance(
            double startX, double startY, Direction dir, Collection<Tank> allTanks) {
        if (allTanks == null) {
            return Double.POSITIVE_INFINITY;
        }
        double best = Double.POSITIVE_INFINITY;
        double pad = GameConfig.BULLET_RADIUS + 2.0;

        for (Tank t : allTanks) {
            if (!t.isPlayer() || !t.isAlive()) {
                continue;
            }
            RectBounds b = t.bounds();
            if (dir.isVertical()) {
                if (startX >= b.x() - pad && startX <= b.right() + pad) {
                    double d = (dir == Direction.DOWN) ? (b.y() - startY) : (startY - b.bottom());
                    if (d >= -t.getSizePx() && d < best) {
                        best = Math.max(0.0, d);
                    }
                }
            } else {
                if (startY >= b.y() - pad && startY <= b.bottom() + pad) {
                    double d = (dir == Direction.RIGHT) ? (b.x() - startX) : (startX - b.right());
                    if (d >= -t.getSizePx() && d < best) {
                        best = Math.max(0.0, d);
                    }
                }
            }
        }
        return best;
    }

    /**
     * Checks whether {@code enemy} is aligned horizontally or vertically with any living player
     * or the Eagle Base with an unobstructed bullet lane (no {@link TileType#METAL}, no
     * {@link TileType#BRIDGE} blocking the shell, and at most one thin {@link TileType#BLOCKS} wall).
     */
    public Optional<Direction> findLineOfSightDirection(
            Tank enemy, GameMap map, Collection<Tank> allTanks) {
        if (map == null) {
            return Optional.empty();
        }
        double ex = enemy.getX() + enemy.getSizePx() * 0.5;
        double ey = enemy.getY() + enemy.getSizePx() * 0.5;
        GridPos enemyCell = GridPos.fromPixel(ex, ey);
        boolean piercesMetal = enemy.getPower() >= GameConfig.POWER_TO_DESTROY_METAL;

        if (allTanks != null) {
            for (Tank candidate : allTanks) {
                if (candidate != enemy && candidate.isPlayer() && candidate.isAlive()) {
                    double tx = candidate.getX() + candidate.getSizePx() * 0.5;
                    double ty = candidate.getY() + candidate.getSizePx() * 0.5;
                    Optional<Direction> dir = checkAlignedRay(
                        ex, ey, enemyCell, tx, ty, GridPos.fromPixel(tx, ty), map, piercesMetal
                    );
                    if (dir.isPresent()) {
                        return dir;
                    }
                }
            }
        }

        GridPos basePos = map.getBasePos();
        if (basePos != null && !map.isBaseDestroyed()) {
            double bx = basePos.pixelX() + GameConfig.HALF_CELL_SIZE;
            double by = basePos.pixelY() + GameConfig.HALF_CELL_SIZE;
            return checkAlignedRay(ex, ey, enemyCell, bx, by, basePos, map, piercesMetal);
        }

        return Optional.empty();
    }

    public boolean hasLineOfSightAlong(
            Tank enemy, Direction direction, GameMap map, Collection<Tank> allTanks) {
        return findLineOfSightDirection(enemy, map, allTanks)
            .map(dir -> dir == direction)
            .orElse(false);
    }

    private Optional<Direction> checkAlignedRay(
            double ex,
            double ey,
            GridPos startCell,
            double tx,
            double ty,
            GridPos targetCell,
            GameMap map,
            boolean piercesMetal) {
        double tolerance = GameConfig.HALF_CELL_SIZE;
        Direction rayDir = null;
        if (Math.abs(ex - tx) <= tolerance && Math.abs(ey - ty) > 4.0) {
            rayDir = (ty > ey) ? Direction.DOWN : Direction.UP;
        } else if (Math.abs(ey - ty) <= tolerance && Math.abs(ex - tx) > 4.0) {
            rayDir = (tx > ex) ? Direction.RIGHT : Direction.LEFT;
        }
        if (rayDir == null) {
            return Optional.empty();
        }
        if (map.getTileAt(startCell.col(), startCell.row()) == TileType.BRIDGE) {
            return Optional.empty();
        }

        int col = startCell.col();
        int row = startCell.row();
        int brickCount = 0;
        int maxSteps = map.getGridSize();

        for (int step = 0; step < maxSteps; step++) {
            col += rayDir.getDx();
            row += rayDir.getDy();
            if (!map.isInBounds(col, row)) {
                return Optional.empty();
            }
            if (col == targetCell.col() && row == targetCell.row()) {
                return Optional.of(rayDir);
            }
            TileType tile = map.getTileAt(col, row);
            // BRIDGE stops bullets (bulletPassable == false) and would destroy our own bridge!
            if (tile == TileType.BRIDGE) {
                return Optional.empty();
            }
            if (tile == TileType.METAL && !piercesMetal) {
                return Optional.empty();
            }
            if (tile == TileType.BLOCKS) {
                brickCount++;
                if (brickCount > 1) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    private boolean hasDestructibleObstacleAhead(Tank enemy, GameMap map, int lookaheadCells) {
        double cx = enemy.getX() + enemy.getSizePx() * 0.5;
        double cy = enemy.getY() + enemy.getSizePx() * 0.5;
        GridPos cell = GridPos.fromPixel(cx, cy);
        Direction dir = enemy.getDirection();
        for (int i = 1; i <= lookaheadCells; i++) {
            int c = cell.col() + dir.getDx() * i;
            int r = cell.row() + dir.getDy() * i;
            if (!map.isInBounds(c, r)) {
                return false;
            }
            TileType t = map.getTileAt(c, r);
            if (t == TileType.BRIDGE) {
                return false; // Never treat BRIDGE as an obstacle to shoot!
            }
            if (t == TileType.BLOCKS) {
                return true;
            }
            if (t == TileType.METAL) {
                return enemy.getPower() >= GameConfig.POWER_TO_DESTROY_METAL;
            }
        }
        return false;
    }

    private Direction pickDirection(
            Tank enemy, EnemyType type, GameMap map, Collection<Tank> otherTanks) {
        if (type == EnemyType.SNIPER || type == EnemyType.BOSS) {
            Optional<Direction> los = findLineOfSightDirection(enemy, map, otherTanks);
            if (los.isPresent()) {
                return los.get();
            }
        }

        // Strongly commit to tactical pathfinding whenever the map contains WATER/BRIDGE barriers!
        boolean riverMap = map != null && mapContainsWaterOrBridge(map);
        int tacticalPct = riverMap ? 95 : switch (type) {
            case FAST -> 85;
            case SNIPER -> 70;
            case HEAVY -> 65;
            case BOSS -> 75;
            case BASIC -> 55;
        };

        if (map != null && random.nextInt(100) < tacticalPct) {
            GridPos target = chooseNavigationGoal(enemy, type, map, otherTanks);
            if (target != null) {
                Optional<Direction> bfsDir = findShortestPathStepForTank(
                    enemy, target, map, enemy.getDirection()
                );
                if (bfsDir.isPresent()) {
                    Direction stepDir = bfsDir.get();
                    if (collisionDetector.canTankMoveWithCornerSlide(enemy, stepDir, map, otherTanks)) {
                        return stepDir;
                    }
                    // If blocked only by destructible bricks right on the optimal path, face it to breach!
                    GridPos anchor = tankAnchorCell(enemy, map.getGridSize());
                    int nc = anchor.col() + stepDir.getDx();
                    int nr = anchor.row() + stepDir.getDy();
                    if (type != EnemyType.FAST && map.getTileAt(nc, nr) == TileType.BLOCKS) {
                        return stepDir;
                    }
                }
            }
        }

        return pickPassableRandomDirection(enemy, type, map, otherTanks);
    }

    private GridPos choosePrimaryObjective(
            Tank enemy, GameMap map, Collection<Tank> otherTanks) {
        if (map.getBasePos() != null && !map.isBaseDestroyed()) {
            return map.getBasePos();
        }
        return findNearestPlayerCell(enemy, otherTanks);
    }

    private GridPos chooseNavigationGoal(
            Tank enemy, EnemyType type, GameMap map, Collection<Tank> otherTanks) {
        if (type == EnemyType.FAST && otherTanks != null && random.nextBoolean()) {
            GridPos nearestPlayer = findNearestPlayerCell(enemy, otherTanks);
            if (nearestPlayer != null) {
                return nearestPlayer;
            }
        }
        return choosePrimaryObjective(enemy, map, otherTanks);
    }

    private static GridPos findNearestPlayerCell(Tank enemy, Collection<Tank> allTanks) {
        if (allTanks == null) {
            return null;
        }
        double ex = enemy.getX() + enemy.getSizePx() * 0.5;
        double ey = enemy.getY() + enemy.getSizePx() * 0.5;
        GridPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Tank t : allTanks) {
            if (t != enemy && t.isPlayer() && t.isAlive()) {
                double px = t.getX() + t.getSizePx() * 0.5;
                double py = t.getY() + t.getSizePx() * 0.5;
                double d2 = (px - ex) * (px - ex) + (py - ey) * (py - ey);
                if (d2 < bestDistSq) {
                    bestDistSq = d2;
                    best = GridPos.fromPixel(px, py);
                }
            }
        }
        return best;
    }

    public Optional<Direction> findShortestPathStep(GridPos start, GridPos goal, GameMap map) {
        return findShortestPathStep(start, goal, map, 1, null);
    }

    public Optional<Direction> findShortestPathStepForTank(Tank enemy, GridPos goal, GameMap map) {
        return findShortestPathStepForTank(enemy, goal, map, enemy != null ? enemy.getDirection() : null);
    }

    public Optional<Direction> findShortestPathStepForTank(
            Tank enemy, GridPos goal, GameMap map, Direction preferredInitialDir) {
        if (enemy == null || goal == null || map == null) {
            return Optional.empty();
        }
        int footprintCells = enemy.isBoss() ? 2 : 1;
        GridPos start = tankAnchorCell(enemy, map.getGridSize());
        GridPos adjustedGoal = goal;
        if (footprintCells == 2) {
            int maxCoord = Math.max(0, map.getGridSize() - 2);
            adjustedGoal = new GridPos(
                Math.clamp(goal.col(), 0, maxCoord),
                Math.clamp(goal.row(), 0, maxCoord)
            );
        }
        return findShortestPathStep(start, adjustedGoal, map, footprintCells, preferredInitialDir);
    }

    /**
     * Computes the optimal initial {@link Direction} from {@code start} to {@code goal}
     * on {@code map} for a tank occupying {@code footprintCells x footprintCells} cells,
     * routing around {@link TileType#WATER} and {@link TileType#METAL} over {@link TileType#BRIDGE} spans.
     * Breaks equal-cost ties at {@code start} in favor of {@code preferredInitialDir} so tanks move
     * in smooth straight lines until reaching the exact turn column/row!
     */
    public Optional<Direction> findShortestPathStep(
            GridPos start,
            GridPos goal,
            GameMap map,
            int footprintCells,
            Direction preferredInitialDir) {
        if (start == null || goal == null || map == null || start.equals(goal)) {
            return Optional.empty();
        }
        int n = map.getGridSize();
        int limit = n - footprintCells + 1;
        if (limit <= 0
                || start.col() < 0 || start.col() >= limit
                || start.row() < 0 || start.row() >= limit
                || goal.col() < 0 || goal.col() >= limit
                || goal.row() < 0 || goal.row() >= limit) {
            return Optional.empty();
        }

        int total = n * n;
        int[] dist = new int[total];
        Direction[] firstMove = new Direction[total];
        Arrays.fill(dist, Integer.MAX_VALUE);

        int startIdx = start.row() * n + start.col();
        int goalIdx = goal.row() * n + goal.col();
        dist[startIdx] = 0;

        PriorityQueue<Integer> pq = new PriorityQueue<>();
        pq.add(startIdx);

        Direction[] defaultDirs = {Direction.DOWN, Direction.LEFT, Direction.RIGHT, Direction.UP};
        Direction[] startDirs = orderedDirectionsPreferring(defaultDirs, preferredInitialDir);

        while (!pq.isEmpty()) {
            int packed = pq.poll();
            int costSoFar = packed >>> 12;
            int idx = packed & 0xFFF;

            if (costSoFar > dist[idx]) {
                continue;
            }
            if (idx == goalIdx) {
                return Optional.ofNullable(firstMove[goalIdx]);
            }

            int r = idx / n;
            int c = idx % n;
            Direction[] dirs = (idx == startIdx) ? startDirs : defaultDirs;

            for (Direction dir : dirs) {
                int nc = c + dir.getDx();
                int nr = r + dir.getDy();
                if (nc < 0 || nc >= limit || nr < 0 || nr >= limit) {
                    continue;
                }
                boolean reachesGoal = (nc == goal.col() && nr == goal.row());
                int stepCost = footprintStepCost(map, nc, nr, footprintCells, reachesGoal);
                if (stepCost < 0) {
                    continue;
                }

                int nextIdx = nr * n + nc;
                int newCost = costSoFar + stepCost;
                boolean strictlyBetter = newCost < dist[nextIdx];
                boolean tiePrefersCurrent = (newCost == dist[nextIdx])
                    && preferredInitialDir != null
                    && firstMove[nextIdx] != preferredInitialDir
                    && ((idx == startIdx ? dir : firstMove[idx]) == preferredInitialDir);

                if (strictlyBetter || tiePrefersCurrent) {
                    dist[nextIdx] = newCost;
                    firstMove[nextIdx] = (idx == startIdx) ? dir : firstMove[idx];
                    if (strictlyBetter) {
                        pq.add((newCost << 12) | nextIdx);
                    }
                }
            }
        }

        return Optional.empty();
    }

    private static Direction[] orderedDirectionsPreferring(Direction[] base, Direction preferred) {
        if (preferred == null) {
            return base;
        }
        Direction[] out = new Direction[base.length];
        out[0] = preferred;
        int idx = 1;
        for (Direction d : base) {
            if (d != preferred) {
                out[idx++] = d;
            }
        }
        return out;
    }

    private static int footprintStepCost(
            GameMap map, int topCol, int topRow, int footprintCells, boolean isGoal) {
        int maxCost = OPEN_STEP_COST;
        GridPos basePos = map.getBasePos();
        for (int dr = 0; dr < footprintCells; dr++) {
            for (int dc = 0; dc < footprintCells; dc++) {
                int cellCol = topCol + dc;
                int cellRow = topRow + dr;
                TileType tile = map.getTileAt(cellCol, cellRow);
                boolean isFortressPerimeter = tile == TileType.METAL
                    && basePos != null
                    && Math.abs(cellCol - basePos.col()) <= 1
                    && Math.abs(cellRow - basePos.row()) <= 1;
                int c = isFortressPerimeter ? 12 : tileNavigationCost(tile, isGoal);
                if (c < 0) {
                    return -1;
                }
                maxCost = Math.max(maxCost, c);
            }
        }
        return maxCost;
    }

    private static int tileNavigationCost(TileType tile, boolean isGoal) {
        if (isGoal && tile == TileType.BIRD) {
            return OPEN_STEP_COST;
        }
        return switch (tile) {
            case EMPTY, ROAD, GRASS, ICE, BRIDGE, SPAWN_FOR_ENEMIES,
                 TANK_PLAYER_UP, TANK_PLAYER2_UP, BIRD -> OPEN_STEP_COST;
            case BLOCKS -> BRICK_BREACH_COST;
            case WATER, METAL -> -1;
        };
    }

    private static GridPos tankAnchorCell(Tank enemy, int gridSize) {
        if (enemy.isBoss()) {
            int col = Math.clamp((int) Math.round(enemy.getX() / GameConfig.CELL_SIZE), 0, Math.max(0, gridSize - 2));
            int row = Math.clamp((int) Math.round(enemy.getY() / GameConfig.CELL_SIZE), 0, Math.max(0, gridSize - 2));
            return new GridPos(col, row);
        }
        return GridPos.fromPixel(
            enemy.getX() + enemy.getSizePx() * 0.5,
            enemy.getY() + enemy.getSizePx() * 0.5
        );
    }

    private static boolean isNearCellLaneForTurn(Tank enemy) {
        double laneOffset = enemy.isBoss() ? 2.0 : 1.0;
        double coord = enemy.getDirection().isHorizontal() ? enemy.getX() : enemy.getY();
        double nearestCellOrigin = Math.round((coord - laneOffset) / GameConfig.CELL_SIZE)
            * GameConfig.CELL_SIZE + laneOffset;
        return Math.abs(coord - nearestCellOrigin) <= GameConfig.TURN_SNAP_TOLERANCE_PX;
    }

    private static boolean isTankOverlappingBridge(Tank enemy, GameMap map) {
        int n = map.getGridSize();
        int c0 = Math.clamp((int) ((enemy.getX() + 3) / GameConfig.CELL_SIZE), 0, n - 1);
        int c1 = Math.clamp((int) ((enemy.getX() + enemy.getSizePx() - 4) / GameConfig.CELL_SIZE), 0, n - 1);
        int r0 = Math.clamp((int) ((enemy.getY() + 3) / GameConfig.CELL_SIZE), 0, n - 1);
        int r1 = Math.clamp((int) ((enemy.getY() + enemy.getSizePx() - 4) / GameConfig.CELL_SIZE), 0, n - 1);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                if (map.getTileAt(c, r) == TileType.BRIDGE) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean leadsTowardBridge(Tank enemy, Direction dir, GameMap map, int lookahead) {
        GridPos anchor = tankAnchorCell(enemy, map.getGridSize());
        int span = enemy.isBoss() ? 2 : 1;
        for (int step = 1; step <= lookahead; step++) {
            int baseC = anchor.col() + dir.getDx() * step;
            int baseR = anchor.row() + dir.getDy() * step;
            for (int dr = 0; dr < span; dr++) {
                for (int dc = 0; dc < span; dc++) {
                    if (map.isInBounds(baseC + dc, baseR + dr)
                            && map.getTileAt(baseC + dc, baseR + dr) == TileType.BRIDGE) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isAdjacentToBarrier(Tank enemy, GameMap map) {
        GridPos anchor = tankAnchorCell(enemy, map.getGridSize());
        for (Direction d : Direction.values()) {
            int c = anchor.col() + d.getDx() * (enemy.isBoss() && (d == Direction.RIGHT || d == Direction.DOWN) ? 2 : 1);
            int r = anchor.row() + d.getDy() * (enemy.isBoss() && (d == Direction.RIGHT || d == Direction.DOWN) ? 2 : 1);
            if (map.isInBounds(c, r)) {
                TileType t = map.getTileAt(c, r);
                if (t == TileType.WATER || t == TileType.METAL) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean mapContainsWaterOrBridge(GameMap map) {
        int n = map.getGridSize();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                TileType t = map.getTileAt(c, r);
                if (t == TileType.WATER || t == TileType.BRIDGE) {
                    return true;
                }
            }
        }
        return false;
    }

    private Direction pickPassableRandomDirection(
            Tank enemy, EnemyType type, GameMap map, Collection<Tank> otherTanks) {
        Direction original = enemy.getDirection();
        Direction[] shuffled = Direction.values().clone();

        for (int i = shuffled.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Direction tmp = shuffled[i];
            shuffled[i] = shuffled[j];
            shuffled[j] = tmp;
        }

        int downwardBiasPct = switch (type) {
            case BASIC -> 30;
            case FAST -> 50;
            case SNIPER -> 45;
            case HEAVY -> 45;
            case BOSS -> 55;
        };

        if (random.nextInt(100) < downwardBiasPct
                && collisionDetector.canTankMoveWithCornerSlide(enemy, Direction.DOWN, map, otherTanks)) {
            return Direction.DOWN;
        }

        for (Direction candidate : shuffled) {
            if (collisionDetector.canTankMoveWithCornerSlide(enemy, candidate, map, otherTanks)) {
                return candidate;
            }
        }

        return original;
    }
}
