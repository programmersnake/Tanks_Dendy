package com.dkostin.dendy.map;

import com.dkostin.dendy.model.GameMap;
import com.dkostin.dendy.model.LevelRef;
import com.dkostin.dendy.model.MapSize;
import com.dkostin.dendy.model.MapTrack;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Manages two strictly separated map tracks:
 * <ul>
 *   <li>{@link MapTrack#CAMPAIGN}: Read-only bundled campaign stages loaded directly from
 *       classpath {@code /maps/LVL0.map .. LVL29.map} (never shadowed by disk files).</li>
 *   <li>{@link MapTrack#CUSTOM}: User-created maps stored in {@code ~/.tanks-dendy/custom_maps/}
 *       as {@code CUSTOM0.map .. CUSTOM(N-1).map}, supporting create, in-place update, and
 *       delete with automatic downward index shifting.</li>
 * </ul>
 */
@Slf4j
public class MapParser {

    private static final String CLASSPATH_MAPS_PREFIX = "/maps/";
    private static final Pattern CUSTOM_FILE_PATTERN = Pattern.compile("^CUSTOM(\\d+)\\.map$");
    private static final String HIGH_SCORE_FILE = ".highscore";
    private static final String CAMPAIGN_UNLOCK_FILE = ".campaign_unlocked";
    private static final int MAX_BUNDLED_PROBE = 200;

    private final Path customMapsDir;
    private final boolean includeBundledCampaign;

    public MapParser() {
        this(
            Paths.get(System.getProperty("user.home"), ".tanks-dendy", "custom_maps"),
            true
        );
    }

    public MapParser(Path customMapsDir) {
        this(customMapsDir, true);
    }

    public MapParser(Path customMapsDir, boolean includeBundledCampaign) {
        this.customMapsDir = customMapsDir;
        this.includeBundledCampaign = includeBundledCampaign;
    }

    // --- Track-Aware Loading ---

    public GameMap loadMap(LevelRef ref) {
        List<String> elements = parseMapTokens(ref);
        GameMap map = GameMap.fromFlatList(elements);
        List<String> errors = map.validatePlayable();
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(
                "Invalid playable map " + ref + ": " + String.join(" ", errors)
            );
        }
        return map;
    }

    /** Convenience overload loading a {@link MapTrack#CAMPAIGN} stage (or custom if bundled disabled). */
    public GameMap loadMap(int index) {
        MapTrack track = includeBundledCampaign ? MapTrack.CAMPAIGN : MapTrack.CUSTOM;
        return loadMap(new LevelRef(track, index));
    }

    public MapSize peekMapSize(LevelRef ref) {
        List<String> tokens = parseMapTokens(ref);
        return MapSize.fromTotalCells(tokens.size());
    }

    public MapSize peekMapSize(int index) {
        MapTrack track = includeBundledCampaign ? MapTrack.CAMPAIGN : MapTrack.CUSTOM;
        return peekMapSize(new LevelRef(track, index));
    }

    public List<String> parseMapTokens(LevelRef ref) {
        if (ref.isCampaign()) {
            if (!includeBundledCampaign) {
                throw new IllegalArgumentException("Bundled campaign disabled in this parser instance");
            }
            String filename = campaignFileName(ref.index());
            InputStream is = getClass().getResourceAsStream(CLASSPATH_MAPS_PREFIX + filename);
            if (is == null) {
                throw new IllegalArgumentException("Campaign map not found: " + filename);
            }
            try (BufferedReader reader =
                    new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                return readTokens(reader, filename);
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to read campaign map " + filename, e);
            }
        } else {
            String filename = customFileName(ref.index());
            if (customMapsDir == null) {
                throw new IllegalArgumentException("Custom maps directory is not configured");
            }
            Path file = customMapsDir.resolve(filename);
            if (!Files.isRegularFile(file)) {
                throw new IllegalArgumentException("Custom map not found: " + filename);
            }
            try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                return readTokens(reader, filename);
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to read custom map " + filename, e);
            }
        }
    }

    public List<String> parseMapFile(int index) {
        MapTrack track = includeBundledCampaign ? MapTrack.CAMPAIGN : MapTrack.CUSTOM;
        return parseMapTokens(new LevelRef(track, index));
    }

    // --- Track Discovery ---

    public List<Integer> getCampaignLevels() {
        if (!includeBundledCampaign) {
            return List.of();
        }
        List<Integer> levels = new ArrayList<>();
        for (int i = 0; i < MAX_BUNDLED_PROBE; i++) {
            if (getClass().getResource(CLASSPATH_MAPS_PREFIX + campaignFileName(i)) != null) {
                levels.add(i);
            } else {
                break;
            }
        }
        return List.copyOf(levels);
    }

    public List<Integer> getCustomLevels() {
        if (customMapsDir == null || !Files.isDirectory(customMapsDir)) {
            return List.of();
        }
        Set<Integer> levels = new TreeSet<>();
        try (Stream<Path> paths = Files.list(customMapsDir)) {
            paths.filter(Files::isRegularFile)
                .map(path -> path.getFileName().toString())
                .forEach(name -> {
                    Matcher matcher = CUSTOM_FILE_PATTERN.matcher(name);
                    if (matcher.matches()) {
                        levels.add(Integer.parseInt(matcher.group(1)));
                    }
                });
        } catch (IOException e) {
            log.warn("Could not list custom maps directory: {}", customMapsDir, e);
        }
        return List.copyOf(levels);
    }

    public List<Integer> getLevels(MapTrack track) {
        return track.isCampaign() ? getCampaignLevels() : getCustomLevels();
    }

    public int getCampaignMapsCount() {
        return getCampaignLevels().size();
    }

    public int getCustomMapsCount() {
        return getCustomLevels().size();
    }

    // --- Custom Map Creation, Editing, & Shift-on-Delete ---

    public int saveCustomMap(GameMap map) {
        validateMapForSave(map);
        return saveNewCustomMap(map.toFlatList());
    }

    public int saveNewCustomMap(List<String> mapToSave) {
        GameMap validated = GameMap.fromFlatList(mapToSave);
        validateMapForSave(validated);

        int nextIndex = getCustomLevels().stream()
            .mapToInt(Integer::intValue)
            .max()
            .orElse(-1) + 1;

        writeCustomMapTokens(nextIndex, mapToSave, validated.getGridSize());
        log.info("Saved custom map CUSTOM{} ({}) to {}",
            nextIndex, validated.getMapSize().getDisplayName(), customMapsDir);
        return nextIndex;
    }

    public void overwriteCustomMap(int customIndex, List<String> mapToSave) {
        GameMap validated = GameMap.fromFlatList(mapToSave);
        validateMapForSave(validated);
        if (!getCustomLevels().contains(customIndex)) {
            throw new IllegalArgumentException("Custom map does not exist: CUSTOM" + customIndex);
        }
        writeCustomMapTokens(customIndex, mapToSave, validated.getGridSize());
        log.info("Updated custom map CUSTOM{} ({})", customIndex, validated.getMapSize().getDisplayName());
    }

    /**
     * Delete {@code customIndex} from the Custom Maps track and shift all higher custom maps
     * down by 1 ({@code CUSTOM(k+1).map -> CUSTOMk.map}). Never touches Campaign maps!
     */
    public void deleteCustomMap(int customIndex) {
        List<Integer> levels = getCustomLevels();
        if (!levels.contains(customIndex)) {
            throw new IllegalArgumentException("Cannot delete missing custom map: CUSTOM" + customIndex);
        }

        try {
            Files.deleteIfExists(customMapsDir.resolve(customFileName(customIndex)));

            for (int lvl : levels) {
                if (lvl > customIndex) {
                    Path source = customMapsDir.resolve(customFileName(lvl));
                    Path target = customMapsDir.resolve(customFileName(lvl - 1));
                    Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            log.info("Deleted CUSTOM{} and shifted subsequent custom maps down.", customIndex);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to delete and shift CUSTOM" + customIndex, e);
        }
    }

    // --- High Score Persistence ---

    public int loadHighScore() {
        if (customMapsDir == null) {
            return 0;
        }
        Path scoreFile = customMapsDir.resolve(HIGH_SCORE_FILE);
        if (!Files.isRegularFile(scoreFile)) {
            return 0;
        }
        try {
            String text = Files.readString(scoreFile, StandardCharsets.UTF_8).trim();
            return Math.max(0, Integer.parseInt(text));
        } catch (IOException | NumberFormatException e) {
            return 0;
        }
    }

    public int recordHighScore(int candidateScore) {
        int currentBest = loadHighScore();
        if (candidateScore <= currentBest || customMapsDir == null) {
            return currentBest;
        }
        try {
            Files.createDirectories(customMapsDir);
            Files.writeString(
                customMapsDir.resolve(HIGH_SCORE_FILE),
                String.valueOf(candidateScore),
                StandardCharsets.UTF_8
            );
            return candidateScore;
        } catch (IOException e) {
            log.warn("Could not persist high score", e);
            return candidateScore;
        }
    }

    // --- Campaign Checkpoint & Progressive Unlock Persistence ---

    /**
     * Returns the highest 0-based campaign stage index unlocked by the player (defaults to {@code 0},
     * meaning {@code STAGE 01} is unlocked immediately).
     */
    public int loadHighestUnlockedCampaignStage() {
        if (customMapsDir == null) {
            return 0;
        }
        Path unlockFile = customMapsDir.resolve(CAMPAIGN_UNLOCK_FILE);
        if (!Files.isRegularFile(unlockFile)) {
            return 0;
        }
        try {
            String text = Files.readString(unlockFile, StandardCharsets.UTF_8).trim();
            int parsed = Math.max(0, Integer.parseInt(text));
            int campaignCount = getCampaignMapsCount();
            if (campaignCount > 0) {
                parsed = Math.min(parsed, campaignCount - 1);
            }
            return parsed;
        } catch (IOException | NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Unlocks up to {@code candidateStageIndex} if higher than the current saved checkpoint.
     *
     * @return the updated highest unlocked 0-based campaign stage index
     */
    public int unlockCampaignStage(int candidateStageIndex) {
        int clamped = Math.max(0, candidateStageIndex);
        int campaignCount = getCampaignMapsCount();
        if (campaignCount > 0) {
            clamped = Math.min(clamped, campaignCount - 1);
        }
        int current = loadHighestUnlockedCampaignStage();
        if (clamped <= current || customMapsDir == null) {
            return current;
        }
        try {
            Files.createDirectories(customMapsDir);
            Files.writeString(
                customMapsDir.resolve(CAMPAIGN_UNLOCK_FILE),
                String.valueOf(clamped),
                StandardCharsets.UTF_8
            );
            log.info("Unlocked campaign checkpoint up to STAGE {}", String.format("%02d", clamped + 1));
            return clamped;
        } catch (IOException e) {
            log.warn("Could not persist campaign checkpoint", e);
            return clamped;
        }
    }

    public boolean isCampaignStageUnlocked(int stageIndex) {
        return stageIndex >= 0 && stageIndex <= loadHighestUnlockedCampaignStage();
    }

    public Path getCustomMapsDir() {
        return customMapsDir;
    }

    private void writeCustomMapTokens(int customIndex, List<String> tokens, int gridSize) {
        try {
            Files.createDirectories(customMapsDir);
            Path mapFile = customMapsDir.resolve(customFileName(customIndex));

            try (BufferedWriter writer = Files.newBufferedWriter(mapFile, StandardCharsets.UTF_8)) {
                for (int row = 0; row < gridSize; row++) {
                    if (row > 0) {
                        writer.newLine();
                    }
                    StringBuilder line = new StringBuilder();
                    int rowOffset = row * gridSize;
                    for (int col = 0; col < gridSize; col++) {
                        if (col > 0) {
                            line.append(' ');
                        }
                        line.append(tokens.get(rowOffset + col).trim());
                    }
                    writer.write(line.toString());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write custom map CUSTOM" + customIndex, e);
        }
    }

    private static void validateMapForSave(GameMap map) {
        List<String> errors = map.validatePlayable();
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Cannot save invalid map: " + String.join(" ", errors));
        }
    }

    private static List<String> readTokens(BufferedReader reader, String filename) throws IOException {
        List<String> elements = new ArrayList<>();
        String line;
        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] parts = trimmed.split("\\s+");
            for (String part : parts) {
                elements.add(part);
            }
        }
        MapSize.fromTotalCells(elements.size());
        return elements;
    }

    private static String campaignFileName(int index) {
        return "LVL" + index + ".map";
    }

    private static String customFileName(int index) {
        return "CUSTOM" + index + ".map";
    }
}
