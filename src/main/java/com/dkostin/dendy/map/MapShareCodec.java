package com.dkostin.dendy.map;

import com.dkostin.dendy.model.GameMap;
import com.dkostin.dendy.model.MapSize;
import com.dkostin.dendy.model.TileType;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Compact, pure-Java codec converting any playable {@code 13x13}, {@code 15x15}, or {@code 19x19}
 * {@link GameMap} into a short, URL-safe shareable text string ({@code TD1-...}) suitable for
 * sharing custom stages over chat apps.
 *
 * <p>Binary payload before GZIP + URL-safe Base64:
 * <pre>
 *   byte 0     : version (0x01)
 *   byte 1     : gridSize (13, 15, or 19)
 *   byte 2..3  : lower 16 bits of CRC32 over unpacked cell IDs
 *   byte 4..N  : nibble-packed tile IDs (2 cells per byte, values 0..11)
 * </pre>
 */
public final class MapShareCodec {

    public static final String PREFIX = "TD1-";
    private static final int FORMAT_VERSION = 1;
    private static final int MAX_ENCODED_LENGTH = 2048;
    private static final int MAX_DECOMPRESSED_BYTES = 512;

    private MapShareCodec() {}

    public static String encode(GameMap map) {
        if (map == null) {
            throw new IllegalArgumentException("Map must not be null");
        }
        List<String> errors = map.validatePlayable();
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(errors.get(0));
        }
        return encodeTokens(map.toFlatList());
    }

    public static String encodeTokens(List<String> flatTokens) {
        GameMap validated = GameMap.fromFlatList(flatTokens);
        List<String> errors = validated.validatePlayable();
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(errors.get(0));
        }

        int gridSize = validated.getGridSize();
        int totalCells = gridSize * gridSize;
        byte[] cellIds = new byte[totalCells];
        for (int i = 0; i < totalCells; i++) {
            TileType tile = TileType.fromStringId(flatTokens.get(i));
            cellIds[i] = (byte) (tile.getId() & 0x0F);
        }

        int crc16 = computeCrc16(gridSize, cellIds);
        int packedLen = (totalCells + 1) / 2;
        byte[] raw = new byte[4 + packedLen];
        raw[0] = (byte) FORMAT_VERSION;
        raw[1] = (byte) gridSize;
        raw[2] = (byte) ((crc16 >>> 8) & 0xFF);
        raw[3] = (byte) (crc16 & 0xFF);

        for (int i = 0; i < totalCells; i += 2) {
            int high = cellIds[i] & 0x0F;
            int low = (i + 1 < totalCells) ? (cellIds[i + 1] & 0x0F) : 0;
            raw[4 + (i / 2)] = (byte) ((high << 4) | low);
        }

        byte[] compressed = gzip(raw);
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(compressed);
    }

    public static GameMap decode(String shareCode) {
        if (shareCode == null || shareCode.isBlank()) {
            throw new IllegalArgumentException("Clipboard does not contain a stage code.");
        }
        String cleaned = sanitizeCode(shareCode);
        if (cleaned.length() > MAX_ENCODED_LENGTH) {
            throw new IllegalArgumentException("Stage code is too long.");
        }
        if (!cleaned.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            throw new IllegalArgumentException("Stage code must start with '" + PREFIX + "'.");
        }

        String b64Payload = cleaned.substring(PREFIX.length());
        if (b64Payload.isEmpty()) {
            throw new IllegalArgumentException("Stage code payload is empty.");
        }

        byte[] compressed;
        try {
            compressed = Base64.getUrlDecoder().decode(b64Payload);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid Base64 characters in stage code.", e);
        }

        byte[] raw = gunzipBounded(compressed);
        if (raw.length < 5) {
            throw new IllegalArgumentException("Corrupted stage code header.");
        }

        int version = raw[0] & 0xFF;
        if (version != FORMAT_VERSION) {
            throw new IllegalArgumentException("Unsupported stage code version: " + version);
        }

        int gridSize = raw[1] & 0xFF;
        MapSize mapSize = MapSize.fromGridSize(gridSize);
        int totalCells = mapSize.totalCells();
        int expectedPackedLen = (totalCells + 1) / 2;
        if (raw.length != 4 + expectedPackedLen) {
            throw new IllegalArgumentException("Stage code payload size mismatch.");
        }

        int expectedCrc16 = ((raw[2] & 0xFF) << 8) | (raw[3] & 0xFF);
        byte[] cellIds = new byte[totalCells];
        List<String> flatTokens = new ArrayList<>(totalCells);

        for (int i = 0; i < totalCells; i++) {
            int packedByte = raw[4 + (i / 2)] & 0xFF;
            int nibble = (i % 2 == 0) ? ((packedByte >>> 4) & 0x0F) : (packedByte & 0x0F);
            TileType tile = TileType.fromId(nibble);
            cellIds[i] = (byte) tile.getId();
            flatTokens.add(String.valueOf(tile.getId()));
        }

        int actualCrc16 = computeCrc16(gridSize, cellIds);
        if (actualCrc16 != expectedCrc16) {
            throw new IllegalArgumentException("Stage code checksum mismatch (code was truncated or altered).");
        }

        GameMap map = GameMap.fromFlatList(flatTokens);
        List<String> errors = map.validatePlayable();
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Decoded stage is not playable: " + errors.get(0));
        }
        return map;
    }

    private static String sanitizeCode(String input) {
        String s = input.trim();
        while ((s.startsWith("`") && s.endsWith("`"))
                || (s.startsWith("\"") && s.endsWith("\""))
                || (s.startsWith("'") && s.endsWith("'"))) {
            if (s.length() < 2) {
                break;
            }
            s = s.substring(1, s.length() - 1).trim();
        }
        return s.replaceAll("\\s+", "");
    }

    private static int computeCrc16(int gridSize, byte[] cellIds) {
        CRC32 crc = new CRC32();
        crc.update(gridSize);
        crc.update(cellIds);
        return (int) (crc.getValue() & 0xFFFFL);
    }

    private static byte[] gzip(byte[] raw) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(raw.length);
        try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
            gzos.write(raw);
        } catch (IOException e) {
            throw new IllegalStateException("Unexpected GZIP compression failure", e);
        }
        return baos.toByteArray();
    }

    private static byte[] gunzipBounded(byte[] compressed) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(256);
        byte[] buf = new byte[128];
        int totalRead = 0;
        try (GZIPInputStream gzis = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
            int n;
            while ((n = gzis.read(buf)) != -1) {
                totalRead += n;
                if (totalRead > MAX_DECOMPRESSED_BYTES) {
                    throw new IllegalArgumentException("Stage code exceeds maximum map size.");
                }
                out.write(buf, 0, n);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Corrupted or invalid compressed stage code.", e);
        }
        return out.toByteArray();
    }
}
