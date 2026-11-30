package com.dkostin.dendy.render;

import com.dkostin.dendy.model.Bullet;
import com.dkostin.dendy.model.BulletOwner;
import com.dkostin.dendy.model.GameConfig;
import com.dkostin.dendy.model.PlayerId;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Creates and syncs {@link Bullet} models to {@link Circle} view nodes,
 * color-coding P1 (Gold), P2 (Spring Green), and Enemy (White) shells.
 */
public class BulletRenderer {

    public Circle createBulletView(Bullet model, Pane parent) {
        Circle circle = new Circle(
            model.getPower() >= GameConfig.POWER_TO_DESTROY_METAL
                ? GameConfig.BULLET_RADIUS + 1.0
                : GameConfig.BULLET_RADIUS
        );
        if (model.getOwner() == BulletOwner.PLAYER) {
            circle.setFill(
                model.getSourcePlayerId() == PlayerId.PLAYER_2
                    ? Color.SPRINGGREEN
                    : Color.GOLD
            );
        } else {
            circle.setFill(Color.WHITE);
        }
        circle.setCenterX(model.getX());
        circle.setCenterY(model.getY());
        parent.getChildren().add(circle);
        return circle;
    }

    public void syncToView(Bullet model, Circle view) {
        view.setCenterX(model.getX());
        view.setCenterY(model.getY());
    }

    public void removeBullet(Circle view, Pane parent) {
        if (view != null) {
            view.setVisible(false);
            parent.getChildren().remove(view);
        }
    }
}
