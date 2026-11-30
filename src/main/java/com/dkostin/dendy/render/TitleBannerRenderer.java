package com.dkostin.dendy.render;

import com.dkostin.dendy.model.Direction;
import com.dkostin.dendy.model.TileType;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import java.util.Map;

/**
 * Renders the crisp procedural pixel-art "TANKS 1990" Battle City brick-and-steel
 * arcade title banner onto a JavaFX {@link Canvas}, replacing blurry legacy JPEGs.
 */
public final class TitleBannerRenderer {

    private static final Map<Character, String[]> GLYPHS_6X7 = Map.of(
        'T', new String[]{
            "######",
            "######",
            "..##..",
            "..##..",
            "..##..",
            "..##..",
            "..##.."
        },
        'A', new String[]{
            ".####.",
            "######",
            "##..##",
            "######",
            "######",
            "##..##",
            "##..##"
        },
        'N', new String[]{
            "##..##",
            "###.##",
            "######",
            "##.###",
            "##..##",
            "##..##",
            "##..##"
        },
        'K', new String[]{
            "##..##",
            "##.##.",
            "####..",
            "####..",
            "##.##.",
            "##..##",
            "##..##"
        },
        'S', new String[]{
            ".#####",
            "##....",
            "#####.",
            ".#####",
            "....##",
            "##..##",
            ".####."
        },
        '1', new String[]{
            "..##..",
            ".###..",
            "..##..",
            "..##..",
            "..##..",
            "..##..",
            "######"
        },
        '9', new String[]{
            ".####.",
            "##..##",
            "##..##",
            ".#####",
            "....##",
            "##..##",
            ".####."
        },
        '0', new String[]{
            ".####.",
            "##..##",
            "##.###",
            "######",
            "###.##",
            "##..##",
            ".####."
        }
    );

    private TitleBannerRenderer() {}

    public static void render(Canvas canvas) {
        if (canvas == null) {
            return;
        }
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);
        gc.clearRect(0, 0, width, height);

        TextureCache cache = TextureCache.getInstance();
        Image brickTile = cache.getTileImage(TileType.BLOCKS);
        Image steelTile = cache.getTileImage(TileType.METAL);
        Image eagleTile = cache.getTileImage(TileType.BIRD);

        // Row 1: "TANKS" in 14px brick sub-blocks (38 cols * 14 = 532px wide, 7 * 14 = 98px tall)
        drawBrickWord(gc, brickTile, "TANKS", width, 8.0, 14.0);

        // Row 2: "1990" in 13px brick sub-blocks (30 cols * 13 = 390px wide, 7 * 13 = 91px tall)
        double row2Y = 122.0;
        drawBrickWord(gc, brickTile, "1990", width, row2Y, 13.0);

        // Symmetrical steel + tank/eagle arcade emblems flanking "1990"
        double word1990Width = wordWidth("1990", 13.0);
        double leftFlankX = Math.floor((width - word1990Width) / 2.0) - 72.0;
        double rightFlankX = Math.floor((width + word1990Width) / 2.0) + 32.0;

        Image p1Right = PixelArtSpriteFactory.createPlayerTank(
            Color.web("#f4a226"), Color.web("#ffe169"), Color.web("#8c510a"), 2, Direction.RIGHT
        );
        Image p2Left = PixelArtSpriteFactory.createPlayerTank(
            Color.web("#40916c"), Color.web("#95d5b2"), Color.web("#1b4332"), 2, Direction.LEFT
        );

        // Steel pedestals + facing tanks
        gc.drawImage(steelTile, leftFlankX, row2Y + 46, 40, 40);
        gc.drawImage(p1Right, leftFlankX, row2Y + 4, 40, 40);

        gc.drawImage(steelTile, rightFlankX, row2Y + 46, 40, 40);
        gc.drawImage(p2Left, rightFlankX, row2Y + 4, 40, 40);

        // Subtle Eagle crest centered at bottom of banner if height permits
        if (height >= 240) {
            gc.drawImage(eagleTile, Math.floor((width - 28.0) / 2.0), 220.0, 28.0, 28.0);
        }
    }

    private static double wordWidth(String text, double cellSize) {
        int glyphCols = 6;
        int gapCols = 2;
        int totalCols = text.length() * glyphCols + Math.max(0, text.length() - 1) * gapCols;
        return totalCols * cellSize;
    }

    private static void drawBrickWord(
            GraphicsContext gc, Image brickTile, String text, double canvasWidth, double startY, double cellSize) {
        int glyphCols = 6;
        int gapCols = 2;
        double totalW = wordWidth(text, cellSize);
        double originX = Math.floor((canvasWidth - totalW) / 2.0);
        double subSrc = brickTile.getWidth() / 2.0;

        int cursorCol = 0;
        for (int i = 0; i < text.length(); i++) {
            String[] glyph = GLYPHS_6X7.get(text.charAt(i));
            if (glyph != null) {
                for (int r = 0; r < glyph.length; r++) {
                    String line = glyph[r];
                    for (int c = 0; c < line.length(); c++) {
                        if (line.charAt(c) == '#') {
                            double dx = originX + (cursorCol + c) * cellSize;
                            double dy = startY + r * cellSize;

                            // Crisp retro drop shadow
                            gc.setFill(Color.web("#220902"));
                            gc.fillRect(dx + 3, dy + 3, cellSize, cellSize);

                            double sx = ((cursorCol + c) % 2) * subSrc;
                            double sy = (r % 2) * subSrc;
                            gc.drawImage(brickTile, sx, sy, subSrc, subSrc, dx, dy, cellSize, cellSize);
                        }
                    }
                }
            }
            cursorCol += glyphCols + gapCols;
        }
    }
}
