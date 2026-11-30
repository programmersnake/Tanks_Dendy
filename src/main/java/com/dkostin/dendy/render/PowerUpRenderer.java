package com.dkostin.dendy.render;

import com.dkostin.dendy.model.GameConfig;
import com.dkostin.dendy.model.PowerUp;
import com.dkostin.dendy.model.PowerUpType;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/**
 * Creates and updates Battle City-style battlefield {@link PowerUp} badge nodes,
 * including expiration warning blink during the final 3 seconds.
 */
public class PowerUpRenderer {

    public Node createPowerUpView(PowerUp model, Pane parent) {
        double size = GameConfig.POWERUP_SIZE;

        Rectangle bg = new Rectangle(size, size);
        bg.setArcWidth(6);
        bg.setArcHeight(6);
        bg.setFill(badgeBackground(model.getType()));
        bg.setStroke(Color.WHITE);
        bg.setStrokeWidth(2.0);

        Label icon = new Label(badgeGlyph(model.getType()));
        icon.setStyle(
            "-fx-text-fill: #ffffff; -fx-font-family: 'Monospaced'; -fx-font-size: 15px; -fx-font-weight: bold;"
        );

        StackPane badge = new StackPane(bg, icon);
        badge.setAlignment(Pos.CENTER);
        badge.setLayoutX(model.getX());
        badge.setLayoutY(model.getY());

        parent.getChildren().add(badge);
        return badge;
    }

    public void syncToView(PowerUp model, Node view, long nowMs) {
        if (model.isExpiringSoon(nowMs)) {
            view.setVisible((nowMs / 130L) % 2L == 0L);
        } else {
            view.setVisible(true);
        }
    }

    public void removePowerUpView(Node view, Pane parent) {
        if (view != null) {
            view.setVisible(false);
            parent.getChildren().remove(view);
        }
    }

    private static String badgeGlyph(PowerUpType type) {
        return switch (type) {
            case STAR -> "★";
            case TIME_FREEZE -> "⏱";
            case SHIELD -> "🛡";
            case GRENADE -> "💣";
            case FORTRESS -> "🧱";
            case EXTRA_LIFE -> "1UP";
        };
    }

    private static Color badgeBackground(PowerUpType type) {
        return switch (type) {
            case STAR -> Color.web("#b5830a");
            case TIME_FREEZE -> Color.web("#0077b6");
            case SHIELD -> Color.web("#0096c7");
            case GRENADE -> Color.web("#ae2012");
            case FORTRESS -> Color.web("#495057");
            case EXTRA_LIFE -> Color.web("#2d6a4f");
        };
    }
}
