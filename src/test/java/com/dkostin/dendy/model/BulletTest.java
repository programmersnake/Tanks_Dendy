package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BulletTest {

    @Test
    void moveAdvancesInDirection() {
        Bullet bullet = new Bullet(100, 100, Direction.RIGHT, 2);
        bullet.move();
        assertEquals(102, bullet.getX());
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
    void isOutOfBoundsDetectsLeftEdge() {
        Bullet bullet = new Bullet(0, 100, Direction.LEFT, 2);
        assertTrue(bullet.isOutOfBounds());
    }

    @Test
    void isOutOfBoundsDetectsBottomEdge() {
        Bullet bullet = new Bullet(100, GameConfig.GRID_PIXELS, Direction.DOWN, 2);
        assertTrue(bullet.isOutOfBounds());
    }

    @Test
    void isNotOutOfBoundsInCenter() {
        Bullet bullet = new Bullet(300, 300, Direction.UP, 2);
        assertFalse(bullet.isOutOfBounds());
    }

    @Test
    void killMarksBulletDead() {
        Bullet bullet = new Bullet(100, 100, Direction.UP, 2);
        assertTrue(bullet.isAlive());
        bullet.kill();
        assertFalse(bullet.isAlive());
    }

    @Test
    void fromTankCreatesCorrectPosition() {
        Tank tank = Tank.createPlayer(160, 560);
        tank.setDirection(Direction.UP);
        Bullet bullet = Bullet.fromTank(tank);
        assertEquals(Direction.UP, bullet.getDirection());
        assertTrue(bullet.isAlive());
        // Bullet should be near tank's top-center
        assertTrue(bullet.getX() > tank.getX());
        assertTrue(bullet.getY() <= tank.getY());
    }
}
