package com.dkostin.dendy.controller;

import com.dkostin.dendy.audio.ChiptuneSynthesizer;
import com.dkostin.dendy.audio.ChiptuneSynthesizer.SoundEffect;
import com.dkostin.dendy.engine.EnemyManager;
import com.dkostin.dendy.engine.GameEvent;
import com.dkostin.dendy.engine.GameSession;
import com.dkostin.dendy.map.MapParser;
import com.dkostin.dendy.model.*;
import com.dkostin.dendy.render.*;
import com.dkostin.dendy.util.DisposableController;
import com.dkostin.dendy.util.SceneManager;
import javafx.animation.AnimationTimer;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/**
 * Controller for the main game screen supporting separate {@link MapTrack#CAMPAIGN} (30 stages)
 * and {@link MapTrack#CUSTOM} playlists, locked 600x600 playfield clipping across 13x13 / 15x15 / 19x19
 * maps, 1P/2P Co-op, F11 Fullscreen, chiptune SFX, Mega-Boss HP bar, and End-of-Stage Tally.
 */
@Slf4j
public class GameController implements DisposableController {

    private final MapParser mapParser = new MapParser();
    private final GridRenderer gridRenderer = new GridRenderer();
    private final TankRenderer tankRenderer = new TankRenderer();
    private final BulletRenderer bulletRenderer = new BulletRenderer();
    private final PowerUpRenderer powerUpRenderer = new PowerUpRenderer();
    private final ImpactEffectRenderer impactEffectRenderer = new ImpactEffectRenderer();
    private final ChiptuneSynthesizer sound = ChiptuneSynthesizer.getInstance();

    private GameSession session;
    private LevelRef currentLevelRef = LevelRef.campaign(0);
    private long simulationTimeMs = 0L;
    private int lastWaterFrame = 0;
    private int bestHighScore = 0;
    private String recentToastText = "3 kills or ★ = Upgrade!";
    private long recentToastUntilMs = 0L;

    private Canvas groundCanvas;
    private Rectangle player1View;
    private Rectangle player2View;
    private final Map<Tank, Rectangle> enemyViews = new HashMap<>();
    private final Map<Bullet, Circle> bulletViews = new HashMap<>();
    private final Map<PowerUp, Node> powerUpViews = new HashMap<>();

    private final List<Direction> p1HeldDirections = new ArrayList<>(4);
    private final List<Direction> p2HeldDirections = new ArrayList<>(4);
    private boolean p1FireHeld = false;
    private boolean p2FireHeld = false;

    private AnimationTimer gameLoop;

    @FXML private AnchorPane gamePane;
    @FXML private AnchorPane playfieldPane;
    @FXML private Pane worldContainer;
    @FXML private Pane groundLayer;
    @FXML private Pane entityLayer;
    @FXML private Pane vfxLayer;
    @FXML private Pane canopyLayer;
    @FXML private VBox overlayPane;
    @FXML private Label overlayTitleLabel;
    @FXML private Label overlayTallyLabel;
    @FXML private Label overlaySubtitleLabel;

    @FXML private Label stageLabel;
    @FXML private Label highScoreLabel;
    @FXML private Label enemiesLabel;
    @FXML private Label activeBoostLabel;
    @FXML private VBox bossHudBox;
    @FXML private Label bossHpLabel;
    @FXML private VBox p1HudBox;
    @FXML private Label p1HeaderLabel;
    @FXML private Label livesLabel;
    @FXML private VBox p2HudBox;
    @FXML private Label p2HeaderLabel;
    @FXML private Label p2StatsLabel;
    @FXML private Button muteAudioBtn;
    @FXML private Label controlsHintLabel;

    @FXML
    public void initialize() {
        gamePane.setFocusTraversable(true);
        playfieldPane.setClip(
            new Rectangle(GameConfig.PLAYFIELD_SIZE, GameConfig.PLAYFIELD_SIZE)
        );
        bestHighScore = mapParser.loadHighScore();
        syncMuteButtonLabel();
        createLoopIfNeeded();
    }

    public void startLevel(int campaignIndex) {
        startLevelWithProgress(
            LevelRef.campaign(campaignIndex),
            CampaignProgress.fresh(GameMode.SINGLE_PLAYER)
        );
    }

    public void startLevelWithProgress(LevelRef levelRef, CampaignProgress progress) {
        stopLoop();
        clearInputState();

        this.currentLevelRef = Objects.requireNonNull(levelRef, "levelRef");
        int stageIndex = levelRef.index();
        if (levelRef.isCampaign()) {
            mapParser.unlockCampaignStage(stageIndex);
        }
        this.simulationTimeMs = 0L;
        this.lastWaterFrame = 0;
        this.bestHighScore = Math.max(bestHighScore, mapParser.loadHighScore());
        this.recentToastText = EnemyManager.isBossStage(stageIndex)
            ? "⚠ BOSS STAGE! Watch twin cannons!"
            : "3 kills or ★ = Upgrade!";
        this.recentToastUntilMs = 3000L;

        GameMap map = mapParser.loadMap(levelRef);
        this.session = new GameSession(stageIndex, map, progress);

        // Unmanaged worldContainer resized & scaled into the locked 600x600 playfieldPane!
        int mapPixels = map.getPixelSize();
        worldContainer.resize(mapPixels, mapPixels);
        double scale = (double) GameConfig.PLAYFIELD_SIZE / mapPixels;
        worldContainer.getTransforms().setAll(new Scale(scale, scale, 0, 0));

        enemyViews.clear();
        bulletViews.clear();
        powerUpViews.clear();
        entityLayer.getChildren().clear();

        this.groundCanvas = gridRenderer.renderLayeredMapToCanvas(map, groundLayer, canopyLayer);
        this.impactEffectRenderer.attachCanvas(vfxLayer, mapPixels);
        this.player1View = tankRenderer.createTankView(session.getPlayerTank(), entityLayer);
        this.player2View = session.getPlayer2Tank() != null
            ? tankRenderer.createTankView(session.getPlayer2Tank(), entityLayer)
            : null;

        boolean twoPlayer = progress.mode().isTwoPlayer();
        p2HudBox.setManaged(twoPlayer);
        p2HudBox.setVisible(twoPlayer);
        controlsHintLabel.setText(twoPlayer
            ? "1P: WASD+Space | 2P: Arrows+Enter\nP: Pause | M: Mute | F11: Full"
            : "Move: Arrows/WASD | Fire: Space\nP: Pause | M: Mute | F11: Full"
        );

        syncHud();
        syncOverlay();
        sound.play(SoundEffect.STAGE_START);

        createLoopIfNeeded();
        gameLoop.start();
        gamePane.requestFocus();
    }

    private void createLoopIfNeeded() {
        if (gameLoop != null) {
            return;
        }
        gameLoop = new AnimationTimer() {
            private long lastFrameNs = -1L;
            private long accumulatorNs = 0L;

            @Override
            public void handle(long nowNs) {
                if (session == null) {
                    startLevel(0);
                    lastFrameNs = nowNs;
                    return;
                }

                if (lastFrameNs < 0L) {
                    lastFrameNs = nowNs;
                    return;
                }

                long deltaNs = Math.min(nowNs - lastFrameNs, GameConfig.MAX_FRAME_DELTA_NS);
                lastFrameNs = nowNs;
                double deltaMs = deltaNs / 1_000_000.0;

                if (session.getState() == GameState.PAUSED) {
                    accumulatorNs = 0L;
                    return;
                }

                if (session.getState() == GameState.PLAYING) {
                    accumulatorNs += deltaNs;
                    while (accumulatorNs >= GameConfig.FIXED_TIMESTEP_NS
                            && session.getState() == GameState.PLAYING) {
                        simulationTimeMs += GameConfig.FIXED_TIMESTEP_MS;

                        Direction p1Dir = latestDirection(p1HeldDirections);
                        Direction p2Dir = latestDirection(p2HeldDirections);

                        List<GameEvent> events = session.update(
                            simulationTimeMs, p1Dir, p1FireHeld, p2Dir, p2FireHeld
                        );
                        handleGameEvents(events);
                        accumulatorNs -= GameConfig.FIXED_TIMESTEP_NS;
                    }

                    int waterFrame = (int) ((simulationTimeMs / 450L) % 2L);
                    if (waterFrame != lastWaterFrame && groundCanvas != null) {
                        lastWaterFrame = waterFrame;
                        gridRenderer.refreshAnimatedWaterCells(
                            groundCanvas, session.getGameMap(), waterFrame
                        );
                    }

                    renderDynamicEntities();
                    syncActiveBoostAndBossHud();
                } else {
                    accumulatorNs = 0L;
                }

                impactEffectRenderer.updateAndRender(
                    deltaMs,
                    simulationTimeMs,
                    session.getState() == GameState.PLAYING
                        ? session.getEnemyManager().getPendingSpawn()
                        : Optional.empty()
                );
            }

            @Override
            public void start() {
                lastFrameNs = -1L;
                accumulatorNs = 0L;
                super.start();
            }
        };
    }

    private static Direction latestDirection(List<Direction> stack) {
        return stack.isEmpty() ? null : stack.get(stack.size() - 1);
    }

    private void handleGameEvents(List<GameEvent> events) {
        boolean hudDirty = false;
        int mapGrid = session.getGameMap().getGridSize();

        for (GameEvent event : events) {
            switch (event) {
                case GameEvent.TileUpdated(GridPos pos, TileType ignored) -> {
                    if (groundCanvas != null && pos.isInBounds(mapGrid)) {
                        gridRenderer.redrawGroundCell(
                            groundCanvas, session.getGameMap(), pos.col(), pos.row(), lastWaterFrame
                        );
                    }
                }
                case GameEvent.ImpactEffect(
                        double x, double y, Direction dir, GameEvent.ImpactKind kind) -> {
                    impactEffectRenderer.spawnImpact(x, y, dir, kind);
                    switch (kind) {
                        case BRICK_DEBRIS -> sound.play(SoundEffect.BRICK_CHIP);
                        case METAL_SPARK, BULLET_CLASH -> sound.play(SoundEffect.METAL_CLANG);
                        case TANK_EXPLOSION -> sound.play(SoundEffect.TANK_EXPLOSION);
                        case BASE_EXPLOSION -> sound.play(SoundEffect.BASE_EXPLOSION);
                        case POWERUP_PICKUP -> {}
                    }
                }
                case GameEvent.BaseDestroyed(GridPos pos) -> {
                    if (groundCanvas != null && pos.isInBounds(mapGrid)) {
                        gridRenderer.redrawGroundCell(
                            groundCanvas, session.getGameMap(), pos.col(), pos.row(), lastWaterFrame
                        );
                    }
                    hudDirty = true;
                }
                case GameEvent.EnemySpawned(Tank enemy) -> {
                    Rectangle view = tankRenderer.createTankView(enemy, entityLayer);
                    enemyViews.put(enemy, view);
                    if (enemy.isBoss()) {
                        showToast("⚠ MEGA-BOSS HAS ARRIVED!", 2800L);
                    }
                    hudDirty = true;
                }
                case GameEvent.EnemyDamaged(Tank enemy, int remainingHp) -> {
                    if (!enemy.isBoss()) {
                        showToast("Armored hit! " + remainingHp + " HP left", 1200L);
                    } else if (enemy.isBossEnraged() && remainingHp == enemy.getMaxHitPoints() / 2) {
                        showToast("⚠ BOSS ENRAGED! Twin AP Shells!", 2600L);
                    }
                }
                case GameEvent.EnemyDestroyed(Tank enemy, int ignoredPoints) -> {
                    Rectangle view = enemyViews.remove(enemy);
                    tankRenderer.removeTankView(view, entityLayer);
                    hudDirty = true;
                }
                case GameEvent.PlayerHit(PlayerId ignoredId, int ignoredLives, boolean ignoredOver) -> {
                    renderDynamicEntities();
                    hudDirty = true;
                }
                case GameEvent.PlayerRespawned(PlayerId ignoredId, Tank ignoredPlayer) -> hudDirty = true;
                case GameEvent.PlayerUpgraded(PlayerId pid, int newTier) -> {
                    String tag = (pid == PlayerId.PLAYER_2) ? "2P" : "1P";
                    showToast(tag + " TANK UPGRADE: " + formatStars(newTier), 2400L);
                    sound.play(SoundEffect.POWERUP_PICKUP);
                    hudDirty = true;
                }
                case GameEvent.PowerUpSpawned(PowerUp powerUp) -> {
                    Node view = powerUpRenderer.createPowerUpView(powerUp, entityLayer);
                    powerUpViews.put(powerUp, view);
                    sound.play(SoundEffect.POWERUP_SPAWN);
                    showToast("Bonus: " + powerUp.getType().getDisplayName() + "!", 1800L);
                }
                case GameEvent.PowerUpCollected(PlayerId pid, PowerUp powerUp) -> {
                    String tag = (pid == PlayerId.PLAYER_2) ? "2P" : "1P";
                    showToast(tag + " got " + powerUp.getType().getDisplayName() + "!", 2400L);
                    sound.play(powerUp.getType() == PowerUpType.TIME_FREEZE
                        ? SoundEffect.TIME_FREEZE
                        : SoundEffect.POWERUP_PICKUP);
                    hudDirty = true;
                }
                case GameEvent.PowerUpRemoved(PowerUp powerUp) -> {
                    Node view = powerUpViews.remove(powerUp);
                    powerUpRenderer.removePowerUpView(view, entityLayer);
                }
                case GameEvent.BulletSpawned(Bullet bullet) -> {
                    Circle view = bulletRenderer.createBulletView(bullet, entityLayer);
                    bulletViews.put(bullet, view);
                    if (bullet.getOwner() == BulletOwner.PLAYER) {
                        sound.play(SoundEffect.CANNON_FIRE);
                    }
                }
                case GameEvent.BulletRemoved(Bullet bullet) -> {
                    Circle view = bulletViews.remove(bullet);
                    bulletRenderer.removeBullet(view, entityLayer);
                }
                case GameEvent.StateChanged(GameState newState) -> {
                    if (newState == GameState.VICTORY) {
                        bestHighScore = mapParser.recordHighScore(session.getScore());
                        if (currentLevelRef.isCampaign()) {
                            findNextLevelInTrack().ifPresent(
                                nextRef -> mapParser.unlockCampaignStage(nextRef.index())
                            );
                        }
                        sound.play(SoundEffect.STAGE_CLEAR);
                    } else if (newState == GameState.GAME_OVER) {
                        bestHighScore = mapParser.recordHighScore(session.getScore());
                        sound.play(SoundEffect.GAME_OVER);
                    }
                    renderDynamicEntities();
                    hudDirty = true;
                    syncOverlay();
                }
            }
        }

        if (hudDirty) {
            if (session.getScore() > bestHighScore) {
                bestHighScore = mapParser.recordHighScore(session.getScore());
            }
            syncHud();
        }
    }

    private void showToast(String message, long durationMs) {
        this.recentToastText = message;
        this.recentToastUntilMs = simulationTimeMs + durationMs;
    }

    private void syncActiveBoostAndBossHud() {
        long freezeMs = session.getEnemyManager().getRemainingFreezeMs(simulationTimeMs);
        long fortressMs = session.getRemainingFortressMs(simulationTimeMs);

        if (freezeMs > 0) {
            activeBoostLabel.setText(String.format("⏱ TIME FREEZE: %.1fs", freezeMs / 1000.0));
        } else if (fortressMs > 0) {
            activeBoostLabel.setText(String.format("🧱 STEEL BASE: %.1fs", fortressMs / 1000.0));
        } else if (simulationTimeMs < recentToastUntilMs) {
            activeBoostLabel.setText(recentToastText);
        } else {
            activeBoostLabel.setText("3 kills or ★ = Upgrade!");
        }

        Optional<Tank> activeBoss = session.getEnemyManager().getActiveBoss();
        if (activeBoss.isPresent()) {
            Tank boss = activeBoss.get();
            bossHudBox.setManaged(true);
            bossHudBox.setVisible(true);
            int hp = boss.getHitPoints();
            int max = boss.getMaxHitPoints();
            int filled = (int) Math.ceil((hp / (double) max) * 10.0);
            String bar = "█".repeat(Math.clamp(filled, 0, 10))
                + "░".repeat(Math.clamp(10 - filled, 0, 10));
            bossHpLabel.setText(String.format("[%s] %2d/%d", bar, hp, max));
        } else {
            bossHudBox.setManaged(false);
            bossHudBox.setVisible(false);
        }
    }

    private void renderDynamicEntities() {
        boolean frozen = session.getEnemyManager().isFrozen(simulationTimeMs);

        tankRenderer.syncToView(session.getPlayerTank(), player1View, simulationTimeMs, false);
        if (player2View != null && session.getPlayer2Tank() != null) {
            tankRenderer.syncToView(session.getPlayer2Tank(), player2View, simulationTimeMs, false);
        }

        for (Map.Entry<Tank, Rectangle> entry : enemyViews.entrySet()) {
            tankRenderer.syncToView(entry.getKey(), entry.getValue(), simulationTimeMs, frozen);
        }

        for (Map.Entry<Bullet, Circle> entry : bulletViews.entrySet()) {
            bulletRenderer.syncToView(entry.getKey(), entry.getValue());
        }

        for (Map.Entry<PowerUp, Node> entry : powerUpViews.entrySet()) {
            powerUpRenderer.syncToView(entry.getKey(), entry.getValue(), simulationTimeMs);
        }
    }

    private void syncHud() {
        if (session == null) {
            return;
        }
        int g = session.getGameMap().getGridSize();
        String prefix = currentLevelRef.isCampaign() ? "STG" : "CST";
        String bossTag = EnemyManager.isBossStage(currentLevelRef.index()) ? " ★" : "";
        stageLabel.setText(String.format("%s %02d (%dx%d)%s",
            prefix, currentLevelRef.index() + 1, g, g, bossTag));
        highScoreLabel.setText(String.format("HI-SCORE: %04d", Math.max(bestHighScore, session.getScore())));
        enemiesLabel.setText(String.format("ENEMIES: %2d", session.getEnemyManager().getRemainingCount()));

        Tank p1 = session.getPlayerTank();
        p1HeaderLabel.setText("1P GOLD   " + formatStars(p1.getUpgradeTier()));
        livesLabel.setText(String.format("LIVES: %d   PTS: %d",
            session.getPlayerLives(), session.getPlayer1Score()));

        if (session.getGameMode().isTwoPlayer() && session.getPlayer2Tank() != null) {
            Tank p2 = session.getPlayer2Tank();
            p2HeaderLabel.setText("2P GREEN  " + formatStars(p2.getUpgradeTier()));
            p2StatsLabel.setText(String.format("LIVES: %d   PTS: %d",
                session.getPlayer2Lives(), session.getPlayer2Score()));
        }
    }

    private static String formatStars(int tier) {
        StringBuilder sb = new StringBuilder(3);
        for (int i = 0; i < GameConfig.MAX_UPGRADE_TIER; i++) {
            sb.append(i < tier ? '★' : '☆');
        }
        return sb.toString();
    }

    private void syncOverlay() {
        if (session == null) {
            overlayPane.setVisible(false);
            return;
        }

        switch (session.getState()) {
            case PLAYING, MENU -> overlayPane.setVisible(false);
            case PAUSED -> {
                overlayTitleLabel.setText("PAUSED");
                overlayTitleLabel.setTextFill(Color.web("#ffcc00"));
                overlayTallyLabel.setManaged(false);
                overlayTallyLabel.setVisible(false);
                overlaySubtitleLabel.setText("P: Resume  |  M: Mute  |  F11: Fullscreen  |  Esc: Menu");
                overlayPane.setVisible(true);
            }
            case VICTORY -> {
                overlayTitleLabel.setText(
                    EnemyManager.isBossStage(currentLevelRef.index())
                        ? "BOSS DEFEATED!"
                        : currentLevelRef.shortLabel() + " CLEAR!"
                );
                overlayTitleLabel.setTextFill(Color.web("#66ff99"));
                overlayTallyLabel.setText(session.getStageTally().formatBreakdownTable());
                overlayTallyLabel.setManaged(true);
                overlayTallyLabel.setVisible(true);

                Optional<LevelRef> next = findNextLevelInTrack();
                if (next.isPresent()) {
                    overlaySubtitleLabel.setText(
                        "Press ENTER for " + next.get().shortLabel()
                            + " (Upgrades & Lives Carry Over!)"
                    );
                } else {
                    String doneTitle = currentLevelRef.isCampaign()
                        ? "ALL 30 CAMPAIGN STAGES COMPLETE!"
                        : "CUSTOM PLAYLIST COMPLETE!";
                    overlaySubtitleLabel.setText(doneTitle + "  —  Press ENTER for Menu");
                }
                overlayPane.setVisible(true);
            }
            case GAME_OVER -> {
                overlayTitleLabel.setText("GAME OVER");
                overlayTitleLabel.setTextFill(Color.web("#ff595e"));
                overlayTallyLabel.setText(session.getStageTally().formatBreakdownTable());
                overlayTallyLabel.setManaged(true);
                overlayTallyLabel.setVisible(true);
                overlaySubtitleLabel.setText("Press ENTER or R to retry  |  Esc for Main Menu");
                overlayPane.setVisible(true);
            }
        }
    }

    private Optional<LevelRef> findNextLevelInTrack() {
        List<Integer> levels = mapParser.getLevels(currentLevelRef.track());
        for (int candidate : levels) {
            if (candidate > currentLevelRef.index()) {
                return Optional.of(new LevelRef(currentLevelRef.track(), candidate));
            }
        }
        return Optional.empty();
    }

    @FXML
    public void keyPressed(KeyEvent event) {
        KeyCode code = event.getCode();
        boolean twoPlayer = session != null && session.getGameMode().isTwoPlayer();

        if (code == KeyCode.ENTER && session != null && session.getState() != GameState.PLAYING) {
            if (session.getState() == GameState.VICTORY) {
                Optional<LevelRef> next = findNextLevelInTrack();
                if (next.isPresent()) {
                    startLevelWithProgress(next.get(), session.exportNextStageProgress());
                } else {
                    onMenuClicked();
                }
            } else if (session.getState() == GameState.GAME_OVER) {
                startLevelWithProgress(currentLevelRef, CampaignProgress.fresh(session.getGameMode()));
            }
            event.consume();
            return;
        }

        if (twoPlayer) {
            Direction p1Dir = mapWasdDirection(code);
            if (p1Dir != null) {
                pushDirection(p1HeldDirections, p1Dir);
                event.consume();
                return;
            }
            Direction p2Dir = mapArrowDirection(code);
            if (p2Dir != null) {
                pushDirection(p2HeldDirections, p2Dir);
                event.consume();
                return;
            }
            if (code == KeyCode.SPACE || code == KeyCode.F) {
                p1FireHeld = true;
                event.consume();
                return;
            }
            if (code == KeyCode.ENTER || code == KeyCode.SLASH || code == KeyCode.NUMPAD0) {
                p2FireHeld = true;
                event.consume();
                return;
            }
        } else {
            Direction dir = mapWasdDirection(code) != null ? mapWasdDirection(code) : mapArrowDirection(code);
            if (dir != null) {
                pushDirection(p1HeldDirections, dir);
                event.consume();
                return;
            }
            if (code == KeyCode.SPACE) {
                p1FireHeld = true;
                event.consume();
                return;
            }
        }

        switch (code) {
            case P -> {
                onPauseClicked();
                event.consume();
            }
            case M -> {
                onMuteClicked();
                event.consume();
            }
            case R -> {
                onRestartClicked();
                event.consume();
            }
            case ESCAPE -> {
                onMenuClicked();
                event.consume();
            }
            default -> {}
        }
    }

    @FXML
    public void keyReleased(KeyEvent event) {
        KeyCode code = event.getCode();
        boolean twoPlayer = session != null && session.getGameMode().isTwoPlayer();

        if (twoPlayer) {
            Direction p1Dir = mapWasdDirection(code);
            if (p1Dir != null) {
                p1HeldDirections.remove(p1Dir);
                event.consume();
                return;
            }
            Direction p2Dir = mapArrowDirection(code);
            if (p2Dir != null) {
                p2HeldDirections.remove(p2Dir);
                event.consume();
                return;
            }
            if (code == KeyCode.SPACE || code == KeyCode.F) {
                p1FireHeld = false;
                event.consume();
                return;
            }
            if (code == KeyCode.ENTER || code == KeyCode.SLASH || code == KeyCode.NUMPAD0) {
                p2FireHeld = false;
                event.consume();
            }
        } else {
            Direction dir = mapWasdDirection(code) != null ? mapWasdDirection(code) : mapArrowDirection(code);
            if (dir != null) {
                p1HeldDirections.remove(dir);
                event.consume();
            } else if (code == KeyCode.SPACE) {
                p1FireHeld = false;
                event.consume();
            }
        }
    }

    private static void pushDirection(List<Direction> stack, Direction dir) {
        stack.remove(dir);
        stack.add(dir);
    }

    @FXML
    void onPauseClicked() {
        if (session != null && session.togglePause()) {
            clearInputState();
            syncOverlay();
        }
        gamePane.requestFocus();
    }

    @FXML
    void onMuteClicked() {
        sound.toggleMute();
        syncMuteButtonLabel();
        if (gamePane != null) {
            gamePane.requestFocus();
        }
    }

    private void syncMuteButtonLabel() {
        if (muteAudioBtn != null) {
            muteAudioBtn.setText(sound.isMuted() ? "SFX: MUTED (M)" : "SFX: ON (M)");
        }
    }

    @FXML
    void onRestartClicked() {
        GameMode mode = session != null ? session.getGameMode() : GameMode.SINGLE_PLAYER;
        startLevelWithProgress(currentLevelRef, CampaignProgress.fresh(mode));
    }

    @FXML
    void onMenuClicked() {
        Stage stage = (Stage) gamePane.getScene().getWindow();
        SceneManager.switchScene(stage, "Main.fxml");
    }

    @Override
    public void dispose() {
        stopLoop();
        clearInputState();
        impactEffectRenderer.clear();
    }

    private void stopLoop() {
        if (gameLoop != null) {
            gameLoop.stop();
        }
    }

    private void clearInputState() {
        p1HeldDirections.clear();
        p2HeldDirections.clear();
        p1FireHeld = false;
        p2FireHeld = false;
    }

    private static Direction mapWasdDirection(KeyCode code) {
        return switch (code) {
            case W -> Direction.UP;
            case S -> Direction.DOWN;
            case A -> Direction.LEFT;
            case D -> Direction.RIGHT;
            default -> null;
        };
    }

    private static Direction mapArrowDirection(KeyCode code) {
        return switch (code) {
            case UP -> Direction.UP;
            case DOWN -> Direction.DOWN;
            case LEFT -> Direction.LEFT;
            case RIGHT -> Direction.RIGHT;
            default -> null;
        };
    }
}
