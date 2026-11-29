package com.dkostin.dendy.model;

/**
 * Mutable bullet state carrying owner, originating player ID (for 1P/2P score & XP credit),
 * speed, and armor-piercing power. Pure Java — no JavaFX dependency.
 */
public class Bullet {

    private double x;
    private double y;
    private final Direction direction;
    private final int speed;
    private final BulletOwner owner;
    private final PlayerId sourcePlayerId;
    private final int power;
    private final RectBounds shooterFootprintAtFire;
    private boolean alive;

    public Bullet(double x, double y, Direction direction, int speed) {
        this(x, y, direction, speed, BulletOwner.PLAYER, PlayerId.PLAYER_1, GameConfig.DEFAULT_PLAYER_POWER, null);
    }

    public Bullet(double x, double y, Direction direction, int speed, BulletOwner owner, int power) {
        this(
            x, y, direction, speed, owner,
            owner == BulletOwner.PLAYER ? PlayerId.PLAYER_1 : null,
            power,
            null
        );
    }

    public Bullet(
            double x,
            double y,
            Direction direction,
            int speed,
            BulletOwner owner,
            PlayerId sourcePlayerId,
            int power) {
        this(x, y, direction, speed, owner, sourcePlayerId, power, null);
    }

    public Bullet(
            double x,
            double y,
            Direction direction,
            int speed,
            BulletOwner owner,
            PlayerId sourcePlayerId,
            int power,
            RectBounds shooterFootprintAtFire) {
        this.x = x;
        this.y = y;
        this.direction = direction;
        this.speed = speed;
        this.owner = owner;
        this.sourcePlayerId = sourcePlayerId;
        this.power = power;
        this.shooterFootprintAtFire = shooterFootprintAtFire;
        this.alive = true;
    }

    /**
     * Spawn a bullet symmetrically at the center of the tank's leading edge.
     */
    public static Bullet fromTank(Tank tank) {
        double half = tank.getSizePx() / 2.0;
        double bx = switch (tank.getDirection()) {
            case UP, DOWN -> tank.getX() + half;
            case LEFT -> tank.getX();
            case RIGHT -> tank.getX() + tank.getSizePx();
        };
        double by = switch (tank.getDirection()) {
            case LEFT, RIGHT -> tank.getY() + half;
            case UP -> tank.getY();
            case DOWN -> tank.getY() + tank.getSizePx();
        };

        RectBounds insetShooterFootprint = new RectBounds(
            tank.getX() + 2,
            tank.getY() + 2,
            Math.max(1, tank.getSizePx() - 4),
            Math.max(1, tank.getSizePx() - 4)
        );

        return new Bullet(
            bx,
            by,
            tank.getDirection(),
            tank.getBulletSpeed(),
            tank.getOwner(),
            tank.getPlayerId(),
            tank.getPower(),
            insetShooterFootprint
        );
    }

    /**
     * Returns {@code true} if {@code cell} is a grid cell the shooter's treads were physically
     * standing on when this bullet was fired (used so tanks standing on a {@link TileType#BRIDGE}
     * fire cleanly across their own bridge deck instead of shooting their own floorboards).
     */
    public boolean isStandingBridgeCellAtFire(GridPos cell) {
        if (shooterFootprintAtFire == null || cell == null) {
            return false;
        }
        RectBounds cellRect = new RectBounds(
            cell.pixelX(), cell.pixelY(), GameConfig.CELL_SIZE, GameConfig.CELL_SIZE
        );
        return shooterFootprintAtFire.intersects(cellRect);
    }

    public void move() {
        x += direction.getDx() * speed;
        y += direction.getDy() * speed;
    }

    public boolean isOutOfBounds() {
        return isOutOfBounds(GameConfig.GRID_PIXELS);
    }

    public boolean isOutOfBounds(int mapPixelSize) {
        return x <= 0 || x >= mapPixelSize || y <= 0 || y >= mapPixelSize;
    }

    public RectBounds bounds() {
        double r = GameConfig.BULLET_RADIUS;
        return new RectBounds(x - r, y - r, r * 2, r * 2);
    }

    public void kill() {
        alive = false;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public Direction getDirection() { return direction; }
    public int getSpeed() { return speed; }
    public BulletOwner getOwner() { return owner; }
    public PlayerId getSourcePlayerId() { return sourcePlayerId; }
    public int getPower() { return power; }
    public boolean isAlive() { return alive; }
}
