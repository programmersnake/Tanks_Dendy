package com.dkostin.dendy.render;

import com.dkostin.dendy.engine.EnemyManager.PendingSpawn;
import com.dkostin.dendy.engine.GameEvent.ImpactKind;
import com.dkostin.dendy.model.Direction;
import com.dkostin.dendy.model.EnemyType;
import com.dkostin.dendy.model.GameConfig;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Pixel-art VFX renderer for brick debris chips, metal ricochet sparks, power-up sparkles,
 * tank/base explosions, and 1-second enemy warp-in spawn portals.
 */
public class ImpactEffectRenderer {

    private static final Color[] BRICK_CHIP_COLORS = {
        Color.web("#a34908"),
        Color.web("#6e1307"),
        Color.web("#c86419"),
        Color.web("#787878")
    };

    private static final Color[] SPARK_COLORS = {
        Color.web("#ffffff"),
        Color.web("#ffd166"),
        Color.web("#ff9f1c")
    };

    private static final Color[] PICKUP_COLORS = {
        Color.web("#ffd166"),
        Color.web("#06d6a0"),
        Color.web("#ffffff")
    };

    private static final Color[] EXPLOSION_COLORS = {
        Color.web("#fff3b0"),
        Color.web("#ff9f1c"),
        Color.web("#e71d36"),
        Color.web("#6e1307")
    };

    private static final class Particle {
        double x;
        double y;
        double vxPxPerSec;
        double vyPxPerSec;
        double size;
        double ageMs;
        double lifetimeMs;
        Color color;
    }

    private static final class FlashRing {
        double x;
        double y;
        double maxRadius;
        double ageMs;
        double lifetimeMs;
        Color coreColor;
        Color rimColor;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final List<FlashRing> flashes = new ArrayList<>();
    private Canvas canvas;
    private int canvasPixelSize = GameConfig.GRID_PIXELS;

    public Canvas attachCanvas(Pane vfxLayer, int mapPixelSize) {
        vfxLayer.getChildren().clear();
        particles.clear();
        flashes.clear();
        this.canvasPixelSize = mapPixelSize;

        canvas = new Canvas(mapPixelSize, mapPixelSize);
        canvas.setMouseTransparent(true);
        vfxLayer.getChildren().add(canvas);
        return canvas;
    }

    public void spawnImpact(double x, double y, Direction incomingDir, ImpactKind kind) {
        switch (kind) {
            case BRICK_DEBRIS -> spawnBrickDebris(x, y, incomingDir);
            case METAL_SPARK, BULLET_CLASH -> spawnSparks(x, y, incomingDir, SPARK_COLORS);
            case POWERUP_PICKUP -> spawnSparks(x, y, null, PICKUP_COLORS);
            case TANK_EXPLOSION -> spawnExplosion(x, y, 22.0, 14, 340.0);
            case BASE_EXPLOSION -> spawnExplosion(x, y, 32.0, 22, 480.0);
        }
    }

    public void updateAndRender(
            double dtMs, long simTimeMs, Optional<PendingSpawn> pendingSpawn) {
        if (canvas == null) {
            return;
        }
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, canvasPixelSize, canvasPixelSize);

        // 1. Render pulsing 4-star warp portal if an enemy is materializing
        pendingSpawn.ifPresent(portal -> drawSpawnPortal(gc, portal, simTimeMs));

        if (particles.isEmpty() && flashes.isEmpty()) {
            return;
        }

        double dtSec = dtMs / 1000.0;

        // 2. Expanding impact flashes / shockwaves
        Iterator<FlashRing> flashIt = flashes.iterator();
        while (flashIt.hasNext()) {
            FlashRing f = flashIt.next();
            f.ageMs += dtMs;
            if (f.ageMs >= f.lifetimeMs) {
                flashIt.remove();
                continue;
            }
            double t = f.ageMs / f.lifetimeMs;
            double radius = f.maxRadius * Math.sqrt(t);
            double alpha = Math.max(0.0, 1.0 - t);

            gc.setGlobalAlpha(alpha * 0.85);
            gc.setStroke(f.rimColor);
            gc.setLineWidth(2.0);
            gc.strokeOval(f.x - radius, f.y - radius, radius * 2, radius * 2);

            if (t < 0.55) {
                double coreR = radius * 0.55;
                gc.setFill(f.coreColor);
                gc.fillOval(f.x - coreR, f.y - coreR, coreR * 2, coreR * 2);
            }
        }

        // 3. Flying pixel-art fragments
        Iterator<Particle> partIt = particles.iterator();
        while (partIt.hasNext()) {
            Particle p = partIt.next();
            p.ageMs += dtMs;
            if (p.ageMs >= p.lifetimeMs) {
                partIt.remove();
                continue;
            }
            p.x += p.vxPxPerSec * dtSec;
            p.y += p.vyPxPerSec * dtSec;
            p.vxPxPerSec *= 0.92;
            p.vyPxPerSec *= 0.92;

            double alpha = Math.max(0.0, 1.0 - (p.ageMs / p.lifetimeMs));
            gc.setGlobalAlpha(alpha);
            gc.setFill(p.color);
            gc.fillRect(Math.round(p.x - p.size * 0.5), Math.round(p.y - p.size * 0.5), p.size, p.size);
        }

        gc.setGlobalAlpha(1.0);
    }

    private static void drawSpawnPortal(
            GraphicsContext gc, PendingSpawn portal, long simTimeMs) {
        boolean bossPortal = portal.enemyType() == EnemyType.BOSS;
        double halfSpan = bossPortal ? GameConfig.CELL_SIZE : GameConfig.HALF_CELL_SIZE;
        double cx = portal.pad().pixelX() + halfSpan;
        double cy = portal.pad().pixelY() + halfSpan;
        double pulse = 0.55 + 0.45 * Math.sin(simTimeMs * 0.025);
        double outerR = (bossPortal ? 18.0 : 8.0) + (bossPortal ? 16.0 : 10.0) * pulse;

        Color portalColor = portal.bonusCarrier()
            ? Color.web("#ff4d6d")
            : switch (portal.enemyType() != null ? portal.enemyType() : EnemyType.BASIC) {
                case BASIC -> Color.WHITE;
                case FAST -> Color.web("#64dfdf");
                case SNIPER -> Color.web("#ff8c61");
                case HEAVY -> Color.web("#52b788");
                case BOSS -> Color.web("#ffb703");
            };

        gc.setGlobalAlpha(0.9);
        gc.setStroke(portalColor);
        gc.setLineWidth(2.5);
        gc.strokeOval(cx - outerR, cy - outerR, outerR * 2, outerR * 2);

        // Classic 4-point Battle City sparkle cross
        gc.setFill(Color.WHITE);
        double arm = outerR + 3.0;
        gc.fillRect(cx - arm, cy - 1.5, arm * 2, 3.0);
        gc.fillRect(cx - 1.5, cy - arm, 3.0, arm * 2);
        gc.setGlobalAlpha(1.0);
    }

    public void clear() {
        particles.clear();
        flashes.clear();
        if (canvas != null) {
            canvas.getGraphicsContext2D().clearRect(0, 0, canvasPixelSize, canvasPixelSize);
        }
    }

    private void spawnBrickDebris(double x, double y, Direction incomingDir) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        FlashRing flash = new FlashRing();
        flash.x = x;
        flash.y = y;
        flash.maxRadius = 9.0;
        flash.lifetimeMs = 95.0;
        flash.coreColor = Color.web("#fff3b0");
        flash.rimColor = Color.web("#ff9f1c");
        flashes.add(flash);

        double backDx = incomingDir != null ? -incomingDir.getDx() : 0;
        double backDy = incomingDir != null ? -incomingDir.getDy() : 0;

        for (int i = 0; i < 8; i++) {
            Particle p = new Particle();
            p.x = x + rng.nextDouble(-4.0, 4.0);
            p.y = y + rng.nextDouble(-4.0, 4.0);
            double angle = rng.nextDouble(0, Math.PI * 2);
            double speed = rng.nextDouble(45.0, 135.0);
            p.vxPxPerSec = Math.cos(angle) * speed + backDx * 45.0;
            p.vyPxPerSec = Math.sin(angle) * speed + backDy * 45.0;
            p.size = rng.nextBoolean() ? 3.0 : 4.0;
            p.lifetimeMs = rng.nextDouble(160.0, 260.0);
            p.color = BRICK_CHIP_COLORS[i % BRICK_CHIP_COLORS.length];
            particles.add(p);
        }
    }

    private void spawnSparks(double x, double y, Direction incomingDir, Color[] palette) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        FlashRing flash = new FlashRing();
        flash.x = x;
        flash.y = y;
        flash.maxRadius = 8.5;
        flash.lifetimeMs = 90.0;
        flash.coreColor = Color.WHITE;
        flash.rimColor = palette[1 % palette.length];
        flashes.add(flash);

        double backDx = incomingDir != null ? -incomingDir.getDx() : 0;
        double backDy = incomingDir != null ? -incomingDir.getDy() : 0;

        for (int i = 0; i < 7; i++) {
            Particle p = new Particle();
            p.x = x;
            p.y = y;
            double angle = rng.nextDouble(0, Math.PI * 2);
            double speed = rng.nextDouble(70.0, 165.0);
            p.vxPxPerSec = Math.cos(angle) * speed + backDx * 55.0;
            p.vyPxPerSec = Math.sin(angle) * speed + backDy * 55.0;
            p.size = 2.5;
            p.lifetimeMs = rng.nextDouble(110.0, 185.0);
            p.color = palette[i % palette.length];
            particles.add(p);
        }
    }

    private void spawnExplosion(
            double x, double y, double maxRadius, int debrisCount, double durationMs) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        FlashRing outer = new FlashRing();
        outer.x = x;
        outer.y = y;
        outer.maxRadius = maxRadius;
        outer.lifetimeMs = durationMs * 0.75;
        outer.coreColor = Color.web("#fff3b0");
        outer.rimColor = Color.web("#ff595e");
        flashes.add(outer);

        for (int i = 0; i < debrisCount; i++) {
            Particle p = new Particle();
            p.x = x + rng.nextDouble(-5.0, 5.0);
            p.y = y + rng.nextDouble(-5.0, 5.0);
            double angle = rng.nextDouble(0, Math.PI * 2);
            double speed = rng.nextDouble(50.0, 190.0);
            p.vxPxPerSec = Math.cos(angle) * speed;
            p.vyPxPerSec = Math.sin(angle) * speed;
            p.size = rng.nextBoolean() ? 3.0 : 5.0;
            p.lifetimeMs = rng.nextDouble(durationMs * 0.55, durationMs);
            p.color = EXPLOSION_COLORS[i % EXPLOSION_COLORS.length];
            particles.add(p);
        }
    }
}
