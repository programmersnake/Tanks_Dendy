package com.dkostin.dendy.render;

import com.dkostin.dendy.model.Direction;
import com.dkostin.dendy.model.EnemyType;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/**
 * Procedural declarative 8-bit sprite synthesizer generating crisp, artifact-free,
 * true-RGBA transparent {@link Image}s on exact integer pixel grids (16x16 upscaled 4x to 64x64,
 * and 32x32 upscaled 4x to 128x128 for the 2x2 Mega-Tank Boss).
 *
 * Eliminates all white-background boxes, JPEG blur, and edge-bleed artifacts from legacy snips
 * without requiring external SVG rasterization libraries.
 */
public final class PixelArtSpriteFactory {

    private static final int SCALE = 4;

    private PixelArtSpriteFactory() {}

    // --- Terrain Tiles (64x64) ---

    public static Image createBrickTile() {
        int n = 16;
        Color[][] g = emptyGrid(n);
        Color mortar = Color.web("#6c6c6c");
        Color brick = Color.web("#b84a14");
        Color bevel = Color.web("#781a08");
        Color highlight = Color.web("#d96b27");

        // 4 courses of bricks (4 logical rows = 16px / 4 = 4px per course)
        for (int course = 0; course < 4; course++) {
            int y0 = course * 4;
            int offset = (course % 2 == 0) ? 0 : 4;
            for (int y = y0; y < y0 + 4; y++) {
                for (int x = 0; x < n; x++) {
                    if (y == y0 + 3 || ((x + offset) % 8 == 7)) {
                        g[y][x] = mortar;
                    } else if (y == y0 || ((x + offset) % 8 == 0)) {
                        g[y][x] = bevel;
                    } else if (y == y0 + 1) {
                        g[y][x] = highlight;
                    } else {
                        g[y][x] = brick;
                    }
                }
            }
        }
        return upscale(g, SCALE);
    }

    public static Image createSteelTile() {
        int n = 16;
        Color[][] g = emptyGrid(n);
        Color light = Color.web("#eef4f8");
        Color mid = Color.web("#a2aeb8");
        Color dark = Color.web("#525e6a");
        Color seam = Color.web("#2f3740");

        // 2x2 riveted steel sub-blocks
        for (int by = 0; by < 2; by++) {
            for (int bx = 0; bx < 2; bx++) {
                int x0 = bx * 8;
                int y0 = by * 8;
                for (int dy = 0; dy < 8; dy++) {
                    for (int dx = 0; dx < 8; dx++) {
                        int x = x0 + dx;
                        int y = y0 + dy;
                        if (dx == 7 || dy == 7) {
                            g[y][x] = seam;
                        } else if (dx == 0 || dy == 0) {
                            g[y][x] = light;
                        } else if (dx == 6 || dy == 6) {
                            g[y][x] = dark;
                        } else if (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4) {
                            g[y][x] = light;
                        } else {
                            g[y][x] = mid;
                        }
                    }
                }
            }
        }
        return upscale(g, SCALE);
    }

    public static Image createGrassTile() {
        // True alpha-transparent gaps ('.') so tanks & shells peek through foliage!
        String[] pattern = {
            ".LL..dd..LL..dd.",
            "LllLddddLllLdddd",
            "LllL.dd.LllL.dd.",
            ".LL.LllL.LL.LllL",
            "dd..LllLdd..LllL",
            "dddd.LL.dddd.LL.",
            ".dd.LllL.dd.LllL",
            "LllLLllLLllLLllL",
            ".LL..dd..LL..dd.",
            "LllLddddLllLdddd",
            "LllL.dd.LllL.dd.",
            ".LL.LllL.LL.LllL",
            "dd..LllLdd..LllL",
            "dddd.LL.dddd.LL.",
            ".dd.LllL.dd.LllL",
            "LllL.LL.LllL.LL."
        };
        Color[][] g = emptyGrid(16);
        Color bright = Color.web("#7ae524");
        Color mid = Color.web("#45b618");
        Color shadow = Color.web("#196b12");

        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                g[y][x] = switch (pattern[y].charAt(x)) {
                    case 'l' -> bright;
                    case 'L' -> mid;
                    case 'd' -> shadow;
                    default -> Color.TRANSPARENT;
                };
            }
        }
        return upscale(g, SCALE);
    }

    public static Image createWaterTile(int frame) {
        int n = 16;
        Color[][] g = emptyGrid(n);
        Color deep = Color.web("#153cb4");
        Color mid = Color.web("#2563eb");
        Color foam = Color.web("#90e0ef");

        int shift = (frame % 2) * 4;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                g[y][x] = ((x + y) % 4 == 0) ? mid : deep;
            }
        }
        int[] waveRows = {2, 6, 10, 14};
        for (int r = 0; r < waveRows.length; r++) {
            int y = waveRows[r];
            int start = (r * 5 + shift) % n;
            for (int k = 0; k < 4; k++) {
                int wx = (start + k) % n;
                int wy = (k == 1 || k == 2) ? y - 1 : y;
                g[wy][wx] = foam;
            }
            int start2 = (start + 8) % n;
            for (int k = 0; k < 3; k++) {
                int wx = (start2 + k) % n;
                g[y][wx] = foam;
            }
        }
        return upscale(g, SCALE);
    }

    public static Image createRoadTile() {
        int n = 16;
        Color[][] g = emptyGrid(n);
        Color curb = Color.web("#5c6370");
        Color asphalt = Color.web("#2d3138");
        Color grain = Color.web("#383d46");
        Color lane = Color.web("#ffd166");

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (x == 0 || x == 15 || y == 0 || y == 15) {
                    g[y][x] = curb;
                } else if ((x == 7 || x == 8) && (y >= 2 && y <= 5 || y >= 10 && y <= 13)) {
                    g[y][x] = lane;
                } else if ((y == 7 || y == 8) && (x >= 2 && x <= 5 || x >= 10 && x <= 13)) {
                    g[y][x] = lane;
                } else {
                    g[y][x] = ((x * 3 + y * 5) % 7 == 0) ? grain : asphalt;
                }
            }
        }
        return upscale(g, SCALE);
    }

    public static Image createIceTile() {
        int n = 16;
        Color[][] g = emptyGrid(n);
        Color base = Color.web("#72ddf7");
        Color facet = Color.web("#a9ecfb");
        Color glint = Color.web("#f2fdff");
        Color border = Color.web("#48cae4");

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (x == 0 || y == 0 || x == 15 || y == 15) {
                    g[y][x] = border;
                } else if ((x + y == 6) || (x + y == 7) || (x + y == 18) || (x + y == 19)) {
                    g[y][x] = glint;
                } else if (((x / 4) + (y / 4)) % 2 == 0) {
                    g[y][x] = facet;
                } else {
                    g[y][x] = base;
                }
            }
        }
        return upscale(g, SCALE);
    }

    public static Image createBridgeTile() {
        int n = 16;
        Color[][] g = emptyGrid(n);
        Color waterPeek = Color.web("#153cb4");
        Color rail = Color.web("#adb5bd");
        Color railBolt = Color.web("#495057");
        Color plankLight = Color.web("#c68b59");
        Color plankDark = Color.web("#8d5524");

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (x <= 1 || x >= 14) {
                    g[y][x] = (y % 4 == 0) ? railBolt : rail;
                } else if (y % 4 == 3) {
                    g[y][x] = waterPeek;
                } else if (y % 4 == 0) {
                    g[y][x] = plankLight;
                } else {
                    g[y][x] = plankDark;
                }
            }
        }
        return upscale(g, SCALE);
    }

    public static Image createEagleBaseTile() {
        String[] eagle = {
            "......YYYY......",
            "..WW..YRRW..WW..",
            ".WWWW..WW..WWWW.",
            "WWWWWW.WW.WWWWWW",
            "WW.WWWWWWWWWW.WW",
            "W..WWWRWWRWWW..W",
            "...WWWWWWWWWW...",
            "....WWWWWWWW....",
            ".....WWWWWW.....",
            "....WWWWWWWW....",
            "...WWW.WW.WWW...",
            "...WW..WW..WW...",
            "......WWWW......",
            "....WWWWWWWW....",
            "...WWW.WW.WWW...",
            "..WWW......WWW.."
        };
        Color[][] g = emptyGrid(16);
        Color wing = Color.web("#c8d0d8");
        Color crown = Color.web("#ffd166");
        Color eye = Color.web("#e63946");

        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                g[y][x] = switch (eagle[y].charAt(x)) {
                    case 'W' -> wing;
                    case 'Y' -> crown;
                    case 'R' -> eye;
                    default -> Color.TRANSPARENT;
                };
            }
        }
        return upscale(g, SCALE);
    }

    public static Image createSpawnEditorMarker() {
        int n = 16;
        Color[][] g = emptyGrid(n);
        Color star = Color.web("#ffd166");
        Color rim = Color.web("#ff595e");

        for (int i = 1; i < 15; i++) {
            g[i][7] = star;
            g[i][8] = star;
            g[7][i] = star;
            g[8][i] = star;
        }
        for (int y = 5; y <= 10; y++) {
            for (int x = 5; x <= 10; x++) {
                if (Math.abs(x - 7.5) + Math.abs(y - 7.5) <= 4.0) {
                    g[y][x] = Color.WHITE;
                }
            }
        }
        g[0][0] = rim; g[0][1] = rim; g[1][0] = rim;
        g[0][15] = rim; g[0][14] = rim; g[1][15] = rim;
        g[15][0] = rim; g[15][1] = rim; g[14][0] = rim;
        g[15][15] = rim; g[15][14] = rim; g[14][15] = rim;
        return upscale(g, SCALE);
    }

    // --- Tank Sprites (64x64 with 4-direction exact matrix rotation) ---

    public static Image createPlayerTank(Color primary, Color highlight, Color shadow, int tier, Direction dir) {
        Color[][] up = emptyGrid(16);

        // Treads (left x=1..3, right x=12..14)
        for (int y = 2; y <= 14; y++) {
            Color treadTone = (y % 2 == 0) ? primary : shadow;
            for (int x = 1; x <= 3; x++) up[y][x] = treadTone;
            for (int x = 12; x <= 14; x++) up[y][x] = treadTone;
        }

        // Hull body (wider armored skirts at tier 3)
        int hullTop = (tier >= 3) ? 3 : 4;
        for (int y = hullTop; y <= 13; y++) {
            for (int x = 4; x <= 11; x++) {
                if (x == 4 || y == hullTop) {
                    up[y][x] = highlight;
                } else if (x == 11 || y == 13) {
                    up[y][x] = shadow;
                } else {
                    up[y][x] = primary;
                }
            }
        }

        // Turret dome
        for (int y = 6; y <= 11; y++) {
            for (int x = 5; x <= 10; x++) {
                up[y][x] = (x <= 7 && y <= 8) ? highlight : primary;
            }
        }
        up[8][7] = shadow;
        up[8][8] = shadow;

        // Cannon barrel (grows longer & reinforced with tier 1..3)
        int barrelTop = (tier >= 1) ? 0 : 1;
        for (int y = barrelTop; y <= 6; y++) {
            up[y][7] = highlight;
            up[y][8] = primary;
        }
        if (tier >= 2) {
            // Muzzle brake
            up[barrelTop][6] = highlight;
            up[barrelTop][9] = shadow;
        }
        if (tier >= 3) {
            // Heavy reinforced double collar
            up[4][6] = highlight;
            up[4][9] = highlight;
        }

        return upscale(rotateFromUp(up, dir), SCALE);
    }

    public static Image createEnemyTank(EnemyType type, Color primary, Color highlight, Color shadow, Direction dir) {
        Color[][] up = emptyGrid(16);

        switch (type) {
            case FAST -> {
                // Sleek scout wheeler
                for (int y = 2; y <= 14; y++) {
                    Color c = (y % 3 == 0) ? highlight : shadow;
                    up[y][2] = c; up[y][3] = primary;
                    up[y][12] = primary; up[y][13] = c;
                }
                for (int y = 4; y <= 13; y++) {
                    for (int x = 4; x <= 11; x++) {
                        up[y][x] = (x <= 6) ? highlight : primary;
                    }
                }
                for (int y = 1; y <= 6; y++) {
                    up[y][7] = highlight;
                    up[y][8] = primary;
                }
            }
            case SNIPER -> {
                // Long-barrel high-velocity artillery
                for (int y = 3; y <= 14; y++) {
                    Color c = (y % 2 == 0) ? primary : shadow;
                    for (int x = 1; x <= 3; x++) up[y][x] = c;
                    for (int x = 12; x <= 14; x++) up[y][x] = c;
                }
                for (int y = 5; y <= 13; y++) {
                    for (int x = 4; x <= 11; x++) {
                        up[y][x] = (y == 5 || x == 4) ? highlight : primary;
                    }
                }
                for (int y = 0; y <= 6; y++) {
                    up[y][7] = highlight;
                    up[y][8] = shadow;
                }
                up[0][6] = highlight;
                up[0][9] = highlight;
            }
            case HEAVY -> {
                // Broad heavy-armored juggernaut
                for (int y = 1; y <= 15; y++) {
                    Color c = (y % 2 == 0) ? primary : shadow;
                    for (int x = 0; x <= 3; x++) up[y][x] = c;
                    for (int x = 12; x <= 15; x++) up[y][x] = c;
                }
                for (int y = 3; y <= 14; y++) {
                    for (int x = 4; x <= 11; x++) {
                        if (y == 3 || x == 4) up[y][x] = highlight;
                        else if (y == 14 || x == 11) up[y][x] = shadow;
                        else up[y][x] = primary;
                    }
                }
                for (int y = 6; y <= 11; y++) {
                    for (int x = 5; x <= 10; x++) {
                        up[y][x] = highlight;
                    }
                }
                for (int y = 0; y <= 5; y++) {
                    up[y][6] = highlight;
                    up[y][7] = primary;
                    up[y][8] = primary;
                    up[y][9] = shadow;
                }
            }
            default -> {
                // Classic Basic scout
                for (int y = 3; y <= 14; y++) {
                    Color c = (y % 2 == 0) ? primary : shadow;
                    for (int x = 1; x <= 3; x++) up[y][x] = c;
                    for (int x = 12; x <= 14; x++) up[y][x] = c;
                }
                for (int y = 5; y <= 12; y++) {
                    for (int x = 4; x <= 11; x++) {
                        up[y][x] = (x <= 6 && y <= 8) ? highlight : primary;
                    }
                }
                for (int y = 1; y <= 5; y++) {
                    up[y][7] = highlight;
                    up[y][8] = shadow;
                }
            }
        }
        return upscale(rotateFromUp(up, dir), SCALE);
    }

    /**
     * 32x32 logical grid upscaled 4x -> 128x128 sprite for the 2x2-cell Twin-Turret Mega-Boss!
     */
    public static Image createMegaBossTank(boolean enraged, Direction dir) {
        int n = 32;
        Color[][] up = emptyGrid(n);

        Color primary = enraged ? Color.web("#e63946") : Color.web("#52b788");
        Color highlight = enraged ? Color.web("#ffb703") : Color.web("#b7e4c7");
        Color shadow = enraged ? Color.web("#6a040f") : Color.web("#1b4332");
        Color core = enraged ? Color.web("#fff3b0") : Color.web("#ffd166");

        // Massive outer dreadnought treads (x = 1..6 and x = 25..30)
        for (int y = 3; y <= 29; y++) {
            Color c = (y % 3 == 0) ? shadow : primary;
            for (int x = 1; x <= 6; x++) up[y][x] = c;
            for (int x = 25; x <= 30; x++) up[y][x] = c;
        }

        // Armored fortress deck
        for (int y = 6; y <= 28; y++) {
            for (int x = 7; x <= 24; x++) {
                if (y == 6 || x == 7) up[y][x] = highlight;
                else if (y == 28 || x == 24) up[y][x] = shadow;
                else up[y][x] = primary;
            }
        }

        // Command turret & glowing reactor core
        for (int y = 11; y <= 23; y++) {
            for (int x = 9; x <= 22; x++) {
                up[y][x] = (x == 9 || y == 11) ? highlight : shadow;
            }
        }
        for (int y = 14; y <= 19; y++) {
            for (int x = 13; x <= 18; x++) {
                up[y][x] = core;
            }
        }

        // Twin heavy parallel barrels at x = 9..11 and x = 20..22
        for (int y = 0; y <= 10; y++) {
            up[y][9] = highlight; up[y][10] = primary; up[y][11] = shadow;
            up[y][20] = highlight; up[y][21] = primary; up[y][22] = shadow;
        }
        // Muzzle brakes
        for (int x = 8; x <= 12; x++) up[0][x] = highlight;
        for (int x = 19; x <= 23; x++) up[0][x] = highlight;

        return upscale(rotateFromUp(up, dir), SCALE);
    }

    // --- Grid Rotation & Upscale Helpers ---

    private static Color[][] emptyGrid(int n) {
        Color[][] g = new Color[n][n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                g[y][x] = Color.TRANSPARENT;
            }
        }
        return g;
    }

    private static Color[][] rotateFromUp(Color[][] grid, Direction dir) {
        return switch (dir) {
            case UP -> grid;
            case RIGHT -> rotate90Clockwise(grid);
            case DOWN -> rotate90Clockwise(rotate90Clockwise(grid));
            case LEFT -> rotate90Clockwise(rotate90Clockwise(rotate90Clockwise(grid)));
        };
    }

    private static Color[][] rotate90Clockwise(Color[][] src) {
        int n = src.length;
        Color[][] dst = new Color[n][n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                dst[x][n - 1 - y] = src[y][x];
            }
        }
        return dst;
    }

    private static Image upscale(Color[][] grid, int factor) {
        int n = grid.length;
        int outSize = n * factor;
        WritableImage img = new WritableImage(outSize, outSize);
        PixelWriter pw = img.getPixelWriter();
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                Color c = grid[y][x];
                int ox = x * factor;
                int oy = y * factor;
                for (int dy = 0; dy < factor; dy++) {
                    for (int dx = 0; dx < factor; dx++) {
                        pw.setColor(ox + dx, oy + dy, c);
                    }
                }
            }
        }
        return img;
    }
}
