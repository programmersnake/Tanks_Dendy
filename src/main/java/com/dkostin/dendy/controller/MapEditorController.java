package com.dkostin.dendy.controller;

import com.dkostin.dendy.map.MapParser;
import com.dkostin.dendy.map.MapShareCodec;
import com.dkostin.dendy.model.*;
import com.dkostin.dendy.render.GridRenderer;
import com.dkostin.dendy.util.SceneManager;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/**
 * Controller for the Custom Map Editor supporting Small (13x13), Medium (15x15), and
 * Large (19x19) presets. Saves exclusively into {@link MapTrack#CUSTOM} (never mutating
 * the 30 built-in Campaign stages), while allowing Campaign stages to be cloned as templates.
 */
@Slf4j
public class MapEditorController {

    private static final Color GRID_STROKE_COLOR = Color.web("#2b2b2b");
    private static final Color CURSOR_STROKE_COLOR = Color.web("#ffcc00");

    private final MapParser mapParser = new MapParser();
    private final GridRenderer gridRenderer = new GridRenderer();

    private MapSize currentSize = MapSize.MEDIUM;
    private Integer editingCustomIndex = null; // non-null ONLY when editing an existing CUSTOM map
    private TileType[][] editorGrid;
    private final List<Rectangle> paletteSwatches = new ArrayList<>();
    private List<Rectangle> cellViews = List.of();

    private GridPos cursor = new GridPos(7, 7);
    private TileType activeBrush = TileType.BLOCKS;

    @FXML private AnchorPane gamePane;
    @FXML private AnchorPane editorViewportPane;
    @FXML private Pane canvasPane;
    @FXML private Label editorTitleLabel;
    @FXML private Button sizeSmallBtn;
    @FXML private Button sizeMediumBtn;
    @FXML private Button sizeLargeBtn;
    @FXML private FlowPane palettePane;
    @FXML private Rectangle activeBrushPreview;
    @FXML private Label activeBrushLabel;
    @FXML private Label statusLabel;
    @FXML private Button saveBtn;
    @FXML private Button saveAsNewBtn;

    @FXML
    void initialize() {
        editorViewportPane.setClip(
            new Rectangle(GameConfig.PLAYFIELD_SIZE, GameConfig.PLAYFIELD_SIZE)
        );
        buildPaletteUi();
        wireCanvasMousePainting();
        switchToMapSize(MapSize.MEDIUM);
        selectBrush(TileType.BLOCKS);
    }

    /**
     * Load either an existing {@link MapTrack#CUSTOM} map for in-place editing, or clone a
     * {@link MapTrack#CAMPAIGN} stage into the editor to save as a new Custom Map!
     */
    public void loadLevelIntoEditor(LevelRef ref) {
        List<String> tokens = mapParser.parseMapTokens(ref);
        MapSize detectedSize = MapSize.fromTotalCells(tokens.size());

        this.editingCustomIndex = ref.isCustom() ? ref.index() : null;
        this.currentSize = detectedSize;
        int n = detectedSize.getGridSize();
        this.editorGrid = new TileType[n][n];

        rebuildGridViews(detectedSize);

        int idx = 0;
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                editorGrid[row][col] = TileType.fromStringId(tokens.get(idx++));
            }
        }
        cursor = new GridPos(n / 2, n / 2);
        refreshAllCells();
        syncSizeButtons();

        if (ref.isCustom()) {
            editorTitleLabel.setText(String.format("EDIT CUSTOM %02d", ref.index() + 1));
            saveBtn.setText(String.format("Update Custom %02d", ref.index() + 1));
            saveAsNewBtn.setManaged(true);
            saveAsNewBtn.setVisible(true);
            statusLabel.setTextFill(Color.web("#64dfdf"));
            statusLabel.setText("Editing " + ref.shortLabel() + " (" + detectedSize.getDisplayName() + ")");
        } else {
            editorTitleLabel.setText("CLONE " + ref.shortLabel());
            saveBtn.setText("Save as Custom Map");
            saveAsNewBtn.setManaged(false);
            saveAsNewBtn.setVisible(false);
            statusLabel.setTextFill(Color.web("#ffd166"));
            statusLabel.setText("Cloned " + ref.shortLabel() + " — saves into Custom Maps!");
        }
        gamePane.requestFocus();
    }

    @FXML
    void onSelectSmallSize() {
        switchToMapSize(MapSize.SMALL);
    }

    @FXML
    void onSelectMediumSize() {
        switchToMapSize(MapSize.MEDIUM);
    }

    @FXML
    void onSelectLargeSize() {
        switchToMapSize(MapSize.LARGE);
    }

    private void switchToMapSize(MapSize newSize) {
        this.currentSize = newSize;
        int n = newSize.getGridSize();
        this.editorGrid = new TileType[n][n];
        this.cursor = new GridPos(n / 2, n / 2);

        rebuildGridViews(newSize);
        resetTemplate();
        syncSizeButtons();
    }

    private void rebuildGridViews(MapSize size) {
        int pixels = size.pixelSize();
        canvasPane.resize(pixels, pixels);
        canvasPane.setPrefSize(pixels, pixels);
        double scaleFactor = (double) GameConfig.PLAYFIELD_SIZE / pixels;
        canvasPane.getTransforms().setAll(new Scale(scaleFactor, scaleFactor, 0, 0));

        cellViews = gridRenderer.createGrid(canvasPane, size.getGridSize());
        for (Rectangle rect : cellViews) {
            rect.setStrokeType(StrokeType.INSIDE);
        }
    }

    private void syncSizeButtons() {
        styleSizeButton(sizeSmallBtn, currentSize == MapSize.SMALL);
        styleSizeButton(sizeMediumBtn, currentSize == MapSize.MEDIUM);
        styleSizeButton(sizeLargeBtn, currentSize == MapSize.LARGE);
    }

    private static void styleSizeButton(Button btn, boolean active) {
        if (active) {
            btn.setStyle(
                "-fx-background-color: #ffcc00; -fx-text-fill: #111111; -fx-font-family: 'Monospaced'; -fx-font-size: 11px; -fx-font-weight: bold;"
            );
        } else {
            btn.setStyle(
                "-fx-background-color: #3b3b3b; -fx-text-fill: #dddddd; -fx-font-family: 'Monospaced'; -fx-font-size: 11px; -fx-font-weight: bold;"
            );
        }
    }

    private void buildPaletteUi() {
        palettePane.getChildren().clear();
        paletteSwatches.clear();

        List<TileType> palette = TileType.EDITOR_PALETTE;
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "="};
        for (int i = 0; i < palette.size(); i++) {
            TileType tile = palette.get(i);
            Rectangle swatch = new Rectangle(27, 27);
            swatch.setStrokeType(StrokeType.INSIDE);
            swatch.setCursor(Cursor.HAND);
            gridRenderer.renderEditorTile(swatch, tile);

            String shortcut = i < keys.length ? keys[i] : String.valueOf(i + 1);
            Tooltip.install(swatch, new Tooltip(shortcut + ": " + tile.getDisplayName()));
            swatch.setOnMouseClicked(e -> {
                selectBrush(tile);
                gamePane.requestFocus();
            });

            paletteSwatches.add(swatch);
            palettePane.getChildren().add(swatch);
        }
    }

    private void wireCanvasMousePainting() {
        canvasPane.addEventHandler(MouseEvent.MOUSE_PRESSED, this::handleCanvasMouse);
        canvasPane.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::handleCanvasMouse);
    }

    private void handleCanvasMouse(MouseEvent event) {
        int col = (int) (event.getX() / GameConfig.CELL_SIZE);
        int row = (int) (event.getY() / GameConfig.CELL_SIZE);
        GridPos target = new GridPos(col, row);
        if (!target.isInBounds(currentSize.getGridSize())) {
            return;
        }

        moveCursorTo(target);
        if (event.getButton() == MouseButton.SECONDARY || event.isSecondaryButtonDown()) {
            paintCell(target, TileType.EMPTY);
        } else if (event.getButton() == MouseButton.PRIMARY || event.isPrimaryButtonDown()) {
            paintCell(target, activeBrush);
        }
        gamePane.requestFocus();
    }

    @FXML
    public void keyPressed(KeyEvent event) {
        KeyCode code = event.getCode();

        switch (code) {
            case UP, W -> moveCursorBy(0, -1);
            case DOWN, S -> moveCursorBy(0, 1);
            case LEFT, A -> moveCursorBy(-1, 0);
            case RIGHT, D -> moveCursorBy(1, 0);
            case SPACE -> {
                if (editorGrid[cursor.row()][cursor.col()] == activeBrush) {
                    advanceBrush(1);
                }
                paintCell(cursor, activeBrush);
            }
            case BACK_SPACE, DELETE -> paintCell(cursor, TileType.EMPTY);
            case C -> copyShareCode();
            case V -> pasteShareCode();
            case TAB -> advanceBrush(event.isShiftDown() ? -1 : 1);
            case ESCAPE -> backToMenu();
            default -> {
                int digitIndex = digitKeyToPaletteIndex(code);
                if (digitIndex >= 0 && digitIndex < TileType.EDITOR_PALETTE.size()) {
                    selectBrush(TileType.EDITOR_PALETTE.get(digitIndex));
                }
            }
        }
        event.consume();
    }

    @FXML
    void resetTemplate() {
        int n = currentSize.getGridSize();
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                editorGrid[row][col] = TileType.EMPTY;
            }
        }

        int mid = n / 2;
        int bottom = n - 1;

        editorGrid[0][0] = TileType.SPAWN_FOR_ENEMIES;
        editorGrid[0][mid] = TileType.SPAWN_FOR_ENEMIES;
        editorGrid[0][n - 1] = TileType.SPAWN_FOR_ENEMIES;

        editorGrid[bottom][Math.max(1, mid - 3)] = TileType.TANK_PLAYER_UP;
        editorGrid[bottom][Math.min(n - 2, mid + 3)] = TileType.TANK_PLAYER2_UP;
        editorGrid[bottom][mid] = TileType.BIRD;

        editorGrid[bottom][mid - 1] = TileType.BLOCKS;
        editorGrid[bottom - 1][mid - 1] = TileType.BLOCKS;
        editorGrid[bottom - 1][mid] = TileType.BLOCKS;
        editorGrid[bottom - 1][mid + 1] = TileType.BLOCKS;
        editorGrid[bottom][mid + 1] = TileType.BLOCKS;

        refreshAllCells();
        statusLabel.setTextFill(Color.web("#ffd166"));
        statusLabel.setText(currentSize.getDisplayName() + " template ready.");
        if (gamePane != null) {
            gamePane.requestFocus();
        }
    }

    @FXML
    void copyShareCode() {
        try {
            String code = MapShareCodec.encodeTokens(serializeGrid());
            ClipboardContent content = new ClipboardContent();
            content.putString(code);
            Clipboard.getSystemClipboard().setContent(content);
            statusLabel.setTextFill(Color.web("#66ff99"));
            statusLabel.setText("Copied " + code.length() + "-char stage code to clipboard!");
        } catch (IllegalArgumentException e) {
            statusLabel.setTextFill(Color.web("#ff595e"));
            statusLabel.setText(e.getMessage());
        }
        if (gamePane != null) {
            gamePane.requestFocus();
        }
    }

    @FXML
    void pasteShareCode() {
        try {
            String clip = Clipboard.getSystemClipboard().getString();
            GameMap imported = MapShareCodec.decode(clip);
            List<String> tokens = imported.toFlatList();
            MapSize importedSize = imported.getMapSize();

            this.currentSize = importedSize;
            int n = importedSize.getGridSize();
            this.editorGrid = new TileType[n][n];
            rebuildGridViews(importedSize);

            int idx = 0;
            for (int row = 0; row < n; row++) {
                for (int col = 0; col < n; col++) {
                    editorGrid[row][col] = TileType.fromStringId(tokens.get(idx++));
                }
            }
            this.cursor = new GridPos(n / 2, n / 2);
            refreshAllCells();
            syncSizeButtons();

            statusLabel.setTextFill(Color.web("#66ff99"));
            statusLabel.setText("Imported " + importedSize.getDisplayName() + " stage code!");
        } catch (IllegalArgumentException e) {
            statusLabel.setTextFill(Color.web("#ff595e"));
            statusLabel.setText(e.getMessage());
        }
        if (gamePane != null) {
            gamePane.requestFocus();
        }
    }

    @FXML
    void saveMap() {
        OptionalInt savedCustomIdx = validateAndPersist(false);
        if (savedCustomIdx.isPresent()) {
            int idx = savedCustomIdx.getAsInt();
            Stage stage = (Stage) gamePane.getScene().getWindow();
            SceneManager.<MainMenuController>switchScene(
                stage,
                "Main.fxml",
                menu -> menu.openCustomTrackAfterSave(idx)
            );
        }
    }

    @FXML
    void saveAsNewMap() {
        OptionalInt savedCustomIdx = validateAndPersist(true);
        if (savedCustomIdx.isPresent()) {
            int idx = savedCustomIdx.getAsInt();
            Stage stage = (Stage) gamePane.getScene().getWindow();
            SceneManager.<MainMenuController>switchScene(
                stage,
                "Main.fxml",
                menu -> menu.openCustomTrackAfterSave(idx)
            );
        }
    }

    @FXML
    void saveAndPlay() {
        OptionalInt savedCustomIdx = validateAndPersist(false);
        if (savedCustomIdx.isPresent()) {
            LevelRef customRef = LevelRef.custom(savedCustomIdx.getAsInt());
            Stage stage = (Stage) gamePane.getScene().getWindow();
            SceneManager.<GameController>switchScene(
                stage,
                "GameRootParent.fxml",
                controller -> controller.startLevelWithProgress(
                    customRef, CampaignProgress.fresh(GameMode.SINGLE_PLAYER)
                )
            );
        }
    }

    @FXML
    void backToMenu() {
        Stage stage = (Stage) gamePane.getScene().getWindow();
        SceneManager.switchScene(stage, "Main.fxml");
    }

    private OptionalInt validateAndPersist(boolean forceNewCopy) {
        List<String> flat = serializeGrid();
        GameMap candidate = GameMap.fromFlatList(flat);
        List<String> errors = candidate.validatePlayable();
        if (!errors.isEmpty()) {
            statusLabel.setTextFill(Color.web("#ff595e"));
            statusLabel.setText(errors.get(0));
            gamePane.requestFocus();
            return OptionalInt.empty();
        }

        if (!forceNewCopy && editingCustomIndex != null) {
            mapParser.overwriteCustomMap(editingCustomIndex, flat);
            return OptionalInt.of(editingCustomIndex);
        }

        int savedCustomIdx = mapParser.saveNewCustomMap(flat);
        return OptionalInt.of(savedCustomIdx);
    }

    private List<String> serializeGrid() {
        int n = currentSize.getGridSize();
        List<String> result = new ArrayList<>(n * n);
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                result.add(String.valueOf(editorGrid[row][col].getId()));
            }
        }
        return result;
    }

    private void paintCell(GridPos pos, TileType newTile) {
        if (newTile == TileType.BIRD
                || newTile == TileType.TANK_PLAYER_UP
                || newTile == TileType.TANK_PLAYER2_UP) {
            clearExistingSingleMarker(newTile);
        }

        editorGrid[pos.row()][pos.col()] = newTile;
        syncCellView(pos);
    }

    private void clearExistingSingleMarker(TileType singletonType) {
        int n = currentSize.getGridSize();
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                if (editorGrid[row][col] == singletonType) {
                    editorGrid[row][col] = TileType.EMPTY;
                    syncCellView(new GridPos(col, row));
                }
            }
        }
    }

    private void moveCursorBy(int dCol, int dRow) {
        int n = currentSize.getGridSize();
        int nextCol = Math.clamp(cursor.col() + dCol, 0, n - 1);
        int nextRow = Math.clamp(cursor.row() + dRow, 0, n - 1);
        moveCursorTo(new GridPos(nextCol, nextRow));
    }

    private void moveCursorTo(GridPos next) {
        if (next.equals(cursor)) {
            return;
        }
        GridPos prev = cursor;
        cursor = next;
        if (prev.isInBounds(currentSize.getGridSize())) {
            syncCellView(prev);
        }
        syncCellView(cursor);
    }

    private void selectBrush(TileType brush) {
        this.activeBrush = brush;
        gridRenderer.renderEditorTile(activeBrushPreview, brush);
        activeBrushLabel.setText(brush.getDisplayName());

        List<TileType> palette = TileType.EDITOR_PALETTE;
        for (int i = 0; i < paletteSwatches.size(); i++) {
            Rectangle swatch = paletteSwatches.get(i);
            boolean selected = palette.get(i) == brush;
            swatch.setStroke(selected ? CURSOR_STROKE_COLOR : Color.web("#555555"));
            swatch.setStrokeWidth(selected ? 2.5 : 1.0);
        }
    }

    private void advanceBrush(int delta) {
        List<TileType> palette = TileType.EDITOR_PALETTE;
        int currentIdx = palette.indexOf(activeBrush);
        int nextIdx = (currentIdx + delta + palette.size()) % palette.size();
        selectBrush(palette.get(nextIdx));
    }

    private void refreshAllCells() {
        int n = currentSize.getGridSize();
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                syncCellView(new GridPos(col, row));
            }
        }
    }

    private void syncCellView(GridPos pos) {
        int n = currentSize.getGridSize();
        Rectangle view = cellViews.get(pos.toFlatIndex(n));
        TileType tile = editorGrid[pos.row()][pos.col()];
        gridRenderer.renderEditorTile(view, tile);

        boolean isCursor = pos.equals(cursor);
        view.setStroke(isCursor ? CURSOR_STROKE_COLOR : GRID_STROKE_COLOR);
        view.setStrokeWidth(isCursor ? 2.5 : 1.0);
    }

    private static int digitKeyToPaletteIndex(KeyCode code) {
        return switch (code) {
            case DIGIT1, NUMPAD1 -> 0;
            case DIGIT2, NUMPAD2 -> 1;
            case DIGIT3, NUMPAD3 -> 2;
            case DIGIT4, NUMPAD4 -> 3;
            case DIGIT5, NUMPAD5 -> 4;
            case DIGIT6, NUMPAD6 -> 5;
            case DIGIT7, NUMPAD7 -> 6;
            case DIGIT8, NUMPAD8 -> 7;
            case DIGIT9, NUMPAD9 -> 8;
            case DIGIT0, NUMPAD0 -> 9;
            case MINUS -> 10;
            case EQUALS -> 11;
            default -> -1;
        };
    }
}
