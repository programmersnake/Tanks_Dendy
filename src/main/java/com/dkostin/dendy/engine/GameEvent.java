package com.dkostin.dendy.engine;

import com.dkostin.dendy.model.*;

/**
 * Domain events emitted by {@link GameSession#update} so UI/render/VFX layers
 * can react cleanly without coupling core simulation logic to JavaFX.
 */
public sealed interface GameEvent {

    enum ImpactKind {
        BRICK_DEBRIS,
        METAL_SPARK,
        BULLET_CLASH,
        POWERUP_PICKUP,
        TANK_EXPLOSION,
        BASE_EXPLOSION
    }

    record TileUpdated(GridPos pos, TileType tile) implements GameEvent {}

    record ImpactEffect(
        double x,
        double y,
        Direction incomingDirection,
        ImpactKind kind
    ) implements GameEvent {}

    record BaseDestroyed(GridPos pos) implements GameEvent {}

    record EnemySpawned(Tank enemy) implements GameEvent {}

    record EnemyDamaged(Tank enemy, int remainingHp) implements GameEvent {}

    record EnemyDestroyed(Tank enemy, int pointsAwarded) implements GameEvent {}

    record PlayerHit(PlayerId playerId, int remainingLives, boolean gameOver) implements GameEvent {}

    record PlayerRespawned(PlayerId playerId, Tank player) implements GameEvent {}

    record PlayerUpgraded(PlayerId playerId, int newTier) implements GameEvent {}

    record PowerUpSpawned(PowerUp powerUp) implements GameEvent {}

    record PowerUpCollected(PlayerId collector, PowerUp powerUp) implements GameEvent {}

    record PowerUpRemoved(PowerUp powerUp) implements GameEvent {}

    record BulletSpawned(Bullet bullet) implements GameEvent {}

    record BulletRemoved(Bullet bullet) implements GameEvent {}

    record StateChanged(GameState newState) implements GameEvent {}
}
