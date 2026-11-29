package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BulletTest {

    @Test
    void moveAdvancesInDirection() {
        Bullet bullet = new Bullet(100, 100, Direction.RIGHT, 4);
        bullet.move();
        assertEquals(104, bullet.getX());
        assertEquals(100, bullet.getY());
    }

    @Test
    void moveUpDecreasesY() {
        Bullet bullet = new Bullet(100, 100, Direction.UP, 3);
        bullet.move();
        assertEquals(100, bullet.getX());
        assertEquals(97, bullet.getY());
    }

    @Test
    void isOutOfBoundsChecksEdges() {
        assertTrue(new Bullet(0, 100, Direction.LEFT, 2).isOutOfBounds());
        assertTrue(new Bullet(100, GameConfig.GRID_PIXELS, Direction.DOWN, 2).isOutOfBounds());
        assertFalse(new Bullet(300, 300, Direction.UP, 2).isOutOfBounds());
    }

    @Test
    void killMarksBulletDead() {
        Bullet bullet = new Bullet(100, 100, Direction.UP, 2);
        assertTrue(bullet.isAlive());
        bullet.kill();
        assertFalse(bullet.isAlive());
    }

    @Test
    void fromTankSpawnsSymmetricallyOnLeadingEdgeInAllFourDirections() {
        Tank tank = Tank.createPlayer(100, 200);
        tank.setPower(3);
        double half = GameConfig.TANK_SIZE / 2.0;

        tank.setDirection(Direction.UP);
        Bullet up = Bullet.fromTank(tank);
        assertEquals(100 + half, up.getX());
        assertEquals(200, up.getY());
        assertEquals(BulletOwner.PLAYER, up.getOwner());
        assertEquals(3, up.getPower());

        tank.setDirection(Direction.DOWN);
        Bullet down = Bullet.fromTank(tank);
        assertEquals(100 + half, down.getX());
        assertEquals(200 + GameConfig.TANK_SIZE, down.getY());

        tank.setDirection(Direction.LEFT);
        Bullet left = Bullet.fromTank(tank);
        assertEquals(100, left.getX());
        assertEquals(200 + half, left.getY());

        tank.setDirection(Direction.RIGHT);
        Bullet right = Bullet.fromTank(tank);
        assertEquals(100 + GameConfig.TANK_SIZE, right.getX());
        assertEquals(200 + half, right.getY());
    }
}
