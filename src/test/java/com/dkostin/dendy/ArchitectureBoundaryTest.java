package com.dkostin.dendy;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Architectural guardrail ensuring core packages (model, engine, map)
 * remain 100% pure Java with zero JavaFX or wall-clock leakage.
 */
class ArchitectureBoundaryTest {

    private static final List<String> PURE_PACKAGES = List.of("model", "engine", "map");

    @Test
    void corePackagesDoNotDependOnJavaFx() throws IOException {
        Path base = Paths.get("src/main/java/com/dkostin/dendy");
        List<String> violations = new ArrayList<>();

        for (String pkg : PURE_PACKAGES) {
            Path pkgDir = base.resolve(pkg);
            try (Stream<Path> files = Files.walk(pkgDir)) {
                files.filter(p -> p.toString().endsWith(".java")).forEach(file -> {
                    try {
                        String source = Files.readString(file, StandardCharsets.UTF_8);
                        if (source.contains("javafx.")) {
                            violations.add(file + " references javafx.*");
                        }
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                });
            }
        }

        assertTrue(
            violations.isEmpty(),
            "Core packages must remain JavaFX-free, but found: " + violations
        );
    }

    @Test
    void modelAndEngineDoNotCallSystemCurrentTimeMillisDirectly() throws IOException {
        Path base = Paths.get("src/main/java/com/dkostin/dendy");
        List<String> violations = new ArrayList<>();

        for (String pkg : List.of("model", "engine")) {
            Path pkgDir = base.resolve(pkg);
            try (Stream<Path> files = Files.walk(pkgDir)) {
                files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.getFileName().toString().equals("GameClock.java"))
                    .forEach(file -> {
                        try {
                            String source = Files.readString(file, StandardCharsets.UTF_8);
                            if (source.contains("System.currentTimeMillis")) {
                                violations.add(file + " calls System.currentTimeMillis() directly");
                            }
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    });
            }
        }

        assertTrue(
            violations.isEmpty(),
            "Model/engine must use simulation timestamps or GameClock, but found: " + violations
        );
    }
}
