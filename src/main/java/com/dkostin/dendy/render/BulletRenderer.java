package com.dkostin.dendy.render;

import com.dkostin.dendy.model.Bullet;
import com.dkostin.dendy.model.GameConfig;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Creates and syncs Bullet model to Circle view nodes.
 */
public class BulletRenderer {

    /**
     * Create a new Circle node for a bullet and add it to the scene.
     */
    public Circle createBulletView(Bullet model, Pane parent) {
        Circle circle = new Circle();
        circle.setRadius(GameConfig.BULLET_RADIUS);
        circle.setFill(Color.WHITE);
        circle.setCenterX(model.getX());
        circle.setCenterY(model.getY());
        circle.setVisible(true);
        parent.getChildren().add(circle);
        return circle;
    }

    /**
     * Sync bullet model position to its Circle view.
     */
    public void syncToView(Bullet model, Circle view) {
        view.setCenterX(model.getX());
        view.setCenterY(model.getY());
    }

    /**
     * Mark bullet as hit (visual feedback) and remove from scene.
     */
    public void removeBullet(Circle view, Pane parent) {
        view.setFill(Color.YELLOW);
        view.setVisible(false);
        parent.getChildren().remove(view);
    }
}
