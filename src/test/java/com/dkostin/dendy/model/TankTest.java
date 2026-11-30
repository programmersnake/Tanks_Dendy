package com.dkostin.dendy.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TankTest {

    @Test
    void createPlayerHasDefaultsForPlayer1AndPlayer2() {
        Tank p1 = Tank.createPlayer(100, 200, PlayerId.PLAYER_1);
        Tank p2 = Tank.createPlayer(300, 200, PlayerId.PLAYER_2);

        assertEquals(PlayerId.PLAYER_1, p1.getPlayerId());
        assertEquals(PlayerId.PLAYER_2, p2.getPlayerId());
        assertEquals(0, p1.getUpgradeTier());
        assertEquals(GameConfig.DEFAULT_PLAYER_POWER, p1.getPower());
        assertTrue(p1.isAlive());
    }

    @Test
    void enemyArchetypesCarryDistinctStatsAndMultiHitArmor() {
        Tank basic = Tank.createEnemy(0, 0, EnemyType.BASIC, false);
        Tank fast = Tank.createEnemy(0, 0, EnemyType.FAST, false);
        Tank sniper = Tank.createEnemy(0, 0, EnemyType.SNIPER, true);
        Tank heavy = Tank.createEnemy(0, 0, EnemyType.HEAVY, false);

        assertTrue(fast.getSpeed() > basic.getSpeed());
        assertTrue(sniper.getBulletSpeed() > basic.getBulletSpeed());
        assertTrue(sniper.getShotCooldownMs() < basic.getShotCooldownMs());
        assertTrue(sniper.isBonusCarrier());

        // Heavy takes 4 hits to destroy
        assertEquals(4, heavy.getHitPoints());
        assertEquals(3, heavy.applyDamage(1));
        assertTrue(heavy.isAlive());
        assertEquals(2, heavy.applyDamage(1));
        assertEquals(1, heavy.applyDamage(1));
        assertEquals(0, heavy.applyDamage(1));
        assertFalse(heavy.isAlive());
    }

    @Test
    void starPromotionAndKillXpUnlockSteelPiercingAndReactiveArmor() {
        Tank tank = Tank.createPlayer(100, 100);

        // 3 enemy kills -> automatic promotion to 1★
        assertFalse(tank.recordEnemyKillForXp());
        assertFalse(tank.recordEnemyKillForXp());
        assertTrue(tank.recordEnemyKillForXp());
        assertEquals(1, tank.getUpgradeTier());
        assertTrue(tank.getBulletSpeed() > GameConfig.DEFAULT_BULLET_SPEED);

        // Promote to 2★ (rapid fire) and 3★ (steel-piercing + reactive armor)
        assertTrue(tank.promoteUpgradeTier());
        assertEquals(2, tank.getUpgradeTier());
        assertTrue(tank.promoteUpgradeTier());
        assertEquals(3, tank.getUpgradeTier());
        assertEquals(GameConfig.POWER_TO_DESTROY_METAL, tank.getPower());
        assertFalse(tank.promoteUpgradeTier(), "Cannot exceed MAX_UPGRADE_TIER");

        // Taking a hit at 3★ steps down to 2★ instead of killing the tank!
        int remainingHp = tank.applyDamage(1);
        assertTrue(remainingHp > 0 && tank.isAlive());
        assertEquals(2, tank.getUpgradeTier());
    }

    @Test
    void canShootUsesDeterministicSimulationClock() {
        Tank tank = Tank.createPlayer(0, 0);
        assertTrue(tank.canShoot(0L));

        tank.recordShot(1000L);
        assertFalse(tank.canShoot(1000L));
        assertFalse(tank.canShoot(1000L + GameConfig.DEFAULT_SHOT_COOLDOWN_MS - 1));
        assertTrue(tank.canShoot(1000L + GameConfig.DEFAULT_SHOT_COOLDOWN_MS));
    }

    @Test
    void respawnResetsUpgradeTierAndGrantsTemporaryShield() {
        Tank tank = Tank.createPlayer(300, 300);
        tank.setUpgradeTier(2);
        tank.kill();
        tank.respawn(161, 561, Direction.UP, 2500L);

        assertTrue(tank.isAlive());
        assertEquals(0, tank.getUpgradeTier());
        assertTrue(tank.isShielded(2499L));
        assertFalse(tank.isShielded(2500L));
    }
}
