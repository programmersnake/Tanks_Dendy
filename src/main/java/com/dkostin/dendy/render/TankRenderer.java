package com.dkostin.dendy.render;

import com.dkostin.dendy.model.Tank;
import javafx.scene.shape.Rectangle;

/**
 * Syncs a Tank model to its Rectangle view node.
 * Used for both player and enemy tanks.
 */
public class TankRenderer {

    private final TextureCache textures = TextureCache.getInstance();

    /**
     * Sync the player tank model's state to the visual Rectangle.
     */
    public void syncToView(Tank model, Rectangle view) {
        view.setLayoutX(model.getX());
        view.setLayoutY(model.getY());
        view.setFill(textures.getPlayerTankPattern(model.getDirection()));
    }

    /**
     * Sync an enemy tank model's state to the visual Rectangle.
     */
    public void syncEnemyToView(Tank model, Rectangle view) {
        view.setLayoutX(model.getX());
        view.setLayoutY(model.getY());
        view.setFill(textures.getEnemyTankPattern(model.getDirection()));
    }
}
