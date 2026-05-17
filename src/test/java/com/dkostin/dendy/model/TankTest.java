package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TankTest {

    @Test
    void createPlayerHasDefaults() {
        Tank tank = Tank.createPlayer(100, 200);
        assertEquals(100, tank.getX());
        assertEquals(200, tank.getY());
        assertEquals(Direction.UP, tank.getDirection());
        assertEquals(GameConfig.DEFAULT_PLAYER_SPEED, tank.getSpeed());
        assertEquals(GameConfig.DEFAULT_PLAYER_POWER, tank.getPower());
        assertTrue(tank.isAlive());
    }

    @Test
    void createEnemyHasEnemyDefaults() {
        Tank enemy = Tank.createEnemy(100, 200);
        assertEquals(100, enemy.getX());
        assertEquals(200, enemy.getY());
        assertEquals(Direction.DOWN, enemy.getDirection());
        assertEquals(GameConfig.ENEMY_SPEED, enemy.getSpeed());
        assertEquals(GameConfig.ENEMY_POWER, enemy.getPower());
        assertTrue(enemy.isAlive());
    }

    @Test
    void applyMoveUpdatesPosition() {
        Tank tank = Tank.createPlayer(100, 100);
        tank.setDirection(Direction.RIGHT);
        tank.applyMove();
        assertEquals(100 + GameConfig.DEFAULT_PLAYER_SPEED, tank.getX());
        assertEquals(100, tank.getY());
    }

    @Test
    void undoMoveRevertsPosition() {
        Tank tank = Tank.createPlayer(100, 100);
        tank.setDirection(Direction.DOWN);
        tank.applyMove();
        tank.undoMove();
        assertEquals(100, tank.getX());
        assertEquals(100, tank.getY());
    }

    @Test
    void canShootRespectsColdown() {
        Tank tank = Tank.createPlayer(0, 0);
        assertTrue(tank.canShoot(), "Should be able to shoot initially");
        tank.recordShot();
        assertFalse(tank.canShoot(), "Should not be able to shoot immediately after");
    }

    @Test
    void deadTankCannotShoot() {
        Tank tank = Tank.createPlayer(0, 0);
        tank.kill();
        assertFalse(tank.canShoot());
        assertFalse(tank.isAlive());
    }

    @Test
    void nextXYDoesNotMutatePosition() {
        Tank tank = Tank.createPlayer(100, 100);
        tank.setDirection(Direction.LEFT);
        double nx = tank.nextX();
        double ny = tank.nextY();
        assertEquals(100, tank.getX());
        assertEquals(100, tank.getY());
        assertEquals(100 - GameConfig.DEFAULT_PLAYER_SPEED, nx);
        assertEquals(100, ny);
    }

    @Test
    void moveUpDecreasesY() {
        Tank tank = Tank.createPlayer(200, 200);
        tank.setDirection(Direction.UP);
        tank.applyMove();
        assertEquals(200 - GameConfig.DEFAULT_PLAYER_SPEED, tank.getY());
        assertEquals(200, tank.getX());
    }
}
