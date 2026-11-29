package com.dkostin.dendy.model;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Enemy tank archetypes from weak scouts up to the 2x2-cell Twin-Turret Mega-Boss.
 */
@Getter
@AllArgsConstructor
public enum EnemyType {
    BASIC("Basic", 1, 4, 1700, 1, 1, 100, GameConfig.TANK_SIZE),
    FAST("Scout", 2, 5, 1300, 1, 1, 200, GameConfig.TANK_SIZE),
    SNIPER("Sniper", 1, 7, 850, 1, 1, 300, GameConfig.TANK_SIZE),
    HEAVY("Armored", 1, 5, 1200, 4, 1, 400, GameConfig.TANK_SIZE),
    BOSS("Mega-Boss", 1, 6, 950, 16, 1, 1500, GameConfig.BOSS_TANK_SIZE);

    private final String displayName;
    private final int speed;
    private final int bulletSpeed;
    private final int shotCooldownMs;
    private final int maxHitPoints;
    private final int power;
    private final int scoreValue;
    private final int sizePx;

    public boolean isBoss() {
        return this == BOSS;
    }
}
