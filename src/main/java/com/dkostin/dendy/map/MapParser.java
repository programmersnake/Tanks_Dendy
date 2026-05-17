package com.dkostin.dendy.map;

import com.dkostin.dendy.model.GameConfig;
import com.dkostin.dendy.model.GameMap;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads and saves map files.
 * Maps are stored as space-separated tile IDs, 15 per line, 15 lines per file.
 */
@Slf4j
public class MapParser {

    private static final String MAPS_DIR = "src/main/resources/maps";

    /**
     * Parse a map file and return a GameMap model.
     */
    public GameMap loadMap(int mapLevel) {
        List<String> elements = parseMapFile(mapLevel);
        return GameMap.fromFlatList(elements);
    }

    /**
     * Parse a map file into a flat list of tile ID strings.
     */
    public List<String> parseMapFile(int mapLevel) {
        List<String> elements = new ArrayList<>();
        String filename = "LVL" + mapLevel + ".map";

        try {
            File localFile = new File(MAPS_DIR, filename);
            BufferedReader reader;

            if (localFile.exists()) {
                reader = new BufferedReader(new FileReader(localFile));
            } else {
                InputStream is = getClass().getResourceAsStream("/maps/" + filename);
                if (is == null) {
                    throw new FileNotFoundException("Map not found: " + filename);
                }
                reader = new BufferedReader(new InputStreamReader(is));
            }

            try (reader) {
                reader.lines().forEach(line -> {
                    String[] parts = line.trim().split("\\s+");
                    for (String part : parts) {
                        elements.add(part);
                    }
                });
            }
        } catch (IOException e) {
            log.error("Failed to load map: {}", filename, e);
        }

        return elements;
    }

    /**
     * Save a GameMap to disk.
     */
    public void saveMap(GameMap map) {
        saveNewMap(map.toFlatList());
    }

    /**
     * Save a flat list of tile IDs as a new map file.
     */
    public void saveNewMap(List<String> mapToSave) {
        try {
            File mapsDir = new File(MAPS_DIR);
            if (!mapsDir.exists()) {
                mapsDir.mkdirs();
            }

            File[] existing = mapsDir.listFiles();
            int mapLevel = existing != null ? existing.length : 0;
            File mapFile = new File(mapsDir, "LVL" + mapLevel + ".map");

            try (BufferedWriter writer = new BufferedWriter(new FileWriter(mapFile))) {
                int totalTiles = GameConfig.GRID_SIZE * GameConfig.GRID_SIZE;
                for (int i = 0; i < totalTiles; i += GameConfig.GRID_SIZE) {
                    if (i != 0) {
                        writer.newLine();
                    }
                    StringBuilder line = new StringBuilder();
                    for (int j = 0; j < GameConfig.GRID_SIZE; j++) {
                        if (j > 0) line.append(' ');
                        line.append(mapToSave.get(i + j));
                    }
                    writer.write(line.toString());
                }
            }

            log.info("Map saved: {}", mapFile.getPath());

        } catch (IOException e) {
            log.error("Failed to save map", e);
        }
    }

    /**
     * Count available maps on disk.
     */
    public int getAvailableMapsCount() {
        File mapsDir = new File(MAPS_DIR);
        File[] files = mapsDir.listFiles();
        int count = files != null ? files.length : 0;
        return count == 0 ? 0 : count - 1;
    }
}
