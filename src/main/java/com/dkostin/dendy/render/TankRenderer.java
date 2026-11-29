package com.dkostin.dendy.render;

import com.dkostin.dendy.model.BulletOwner;
import com.dkostin.dendy.model.Tank;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;

/**
 * Syncs a {@link Tank} model (38x38 player/enemy or 76x76 2x2 Mega-Boss) to its
 * {@link Rectangle} view node, reflecting upgrade-tier silhouettes, shield forcefields,
 * Boss enraged aura, and {@code TIME_FREEZE} frost outlines.
 */
public class TankRenderer {

    private final TextureCache textures = TextureCache.getInstance();

    public Rectangle createTankView(Tank model, Pane entityLayer) {
        Rectangle view = new Rectangle(model.getSizePx(), model.getSizePx());
        view.setStrokeType(StrokeType.INSIDE);
        entityLayer.getChildren().add(view);
        syncToView(model, view, 0L, false);
        return view;
    }

    public void syncToView(Tank model, Rectangle view, long nowMs, boolean enemiesFrozen) {
        if (model == null || !model.isAlive()) {
            view.setVisible(false);
            return;
        }
        view.setVisible(true);
        view.setWidth(model.getSizePx());
        view.setHeight(model.getSizePx());
        view.setLayoutX(model.getX());
        view.setLayoutY(model.getY());

        if (model.getOwner() == BulletOwner.PLAYER) {
            view.setFill(textures.getPlayerTankPattern(
                model.getPlayerId(), model.getUpgradeTier(), model.getDirection()
            ));

            if (model.isShielded(nowMs)) {
                boolean pulse = ((nowMs / 90L) % 2L == 0L);
                view.setStroke(pulse ? Color.AQUA : Color.WHITE);
                view.setStrokeWidth(2.5);
            } else {
                view.setStrokeWidth(0.0);
            }
        } else {
            view.setFill(textures.getEnemyTankPattern(model, nowMs));

            if (enemiesFrozen) {
                view.setStroke(Color.DEEPSKYBLUE);
                view.setStrokeWidth(2.0);
            } else if (model.isBossEnraged() && ((nowMs / 120L) % 2L == 0L)) {
                view.setStroke(Color.web("#ffb703"));
                view.setStrokeWidth(2.5);
            } else {
                view.setStrokeWidth(0.0);
            }
        }
    }

    public void removeTankView(Rectangle view, Pane entityLayer) {
        if (view != null) {
            view.setVisible(false);
            entityLayer.getChildren().remove(view);
        }
    }
}
