# Tanks Dendy (Battle City / Tanks 1990 Remake)

A modular **Java 25 + JavaFX** remake of the classic NES/Dendy **Battle City (Tanks 1990)**, featuring **1P & 2P Local Co-op**, **Procedural True-Alpha 8-Bit Sprites**, **8-Bit Chiptune Audio**, **Tactical AI Pathfinding**, **Ice & Destructible Bridges**, **0★–3★ Tank Leveling**, **2×2 Mega-Tank Boss Stages**, **30 Campaign Stages with Save Checkpoints**, **Shareable Custom Map Stage Codes (`TD1-...`)**, and **Standalone Native Installers (`jpackage`)**.

## Requirements

- **JDK 25+** (for building from source; standalone installers bundle their own JRE)
- **Maven 3.9+**

## Build, Test & Run

```bash
# Run the full JUnit 5 test suite (domain, physics, tactical AI, audio, share codes, FXML & architecture)
mvn clean test

# Launch the game directly via JavaFX Maven plugin
mvn clean javafx:run
```

## Native Desktop Installer (`jpackage`)

`Tanks Dendy` ships with an explicit JPMS descriptor (`module-info.java`) and cross-platform `jpackage` scripts that link a minimal custom JRE and produce standalone double-clickable installers (`.dmg` on macOS, `.deb` on Linux, `.msi` on Windows):

```bash
# macOS (.dmg) or Linux (.deb)
./scripts/package-native.sh 1.0.0

# macOS standalone .app bundle (fast local build)
PACKAGE_TYPE=app-image ./scripts/package-native.sh 1.0.0
```

```powershell
# Windows (.msi)
.\scripts\package-native.ps1 -AppVersion 1.0.0 -PackageType msi
```

Pushing a version tag (`git tag v1.0.0 && git push origin v1.0.0`) triggers `.github/workflows/release.yml` to build `.dmg`, `.deb`, and `.msi` installers across macOS, Linux, and Windows and attach them to a GitHub Release automatically.

## Key Features

- **Crisp Procedural 8-Bit Pixel Art**: Resolution-clean `16×16`/`32×32` integer-upscaled RGBA sprites (`PixelArtSpriteFactory`) and procedural brick-and-steel `"TANKS 1990"` arcade title screen (`TitleBannerRenderer`) with zero legacy JPEG/PNG bloat.
- **Pure-Java 8-Bit Chiptune Synthesizer (`javax.sound.sampled`)**: Synthesizes NES pulse sweeps, arpeggios, and LFSR noise explosions in memory with zero external audio files (`M` to mute/unmute).
- **1P Campaign & 2P Local Co-op**: Simultaneous Gold P1 + Green P2 co-op, friendly-fire spark deflection, end-of-stage **Battle City Kill Tally** with **`+500` Co-op MVP Bonus**, and cross-stage carryover of lives, scores, and `★` upgrades.
- **30 Campaign Stages & Progressive Save Checkpoints**:
  - **6 Worlds (`STAGE 01`–`STAGE 30`)**: Bricklands, River Bridges, Deep Jungle, Glacier Drift, Steel Citadel, and Grand Finale, with a `2×2` Twin-Turret **Mega-Boss** (`16 HP`) every 5th stage.
  - **Save Checkpoints**: Clearing campaign stages automatically unlocks subsequent stages in `~/.tanks-dendy/custom_maps/.campaign_unlocked`, jumping straight to your latest unlocked stage while letting you replay any cleared stage freely.
- **Smarter Tactical AI**:
  - **Sniper & Boss Sightlines**: Scans horizontal/vertical corridors for unobstructed shots on living players or the Eagle Base and maintains trigger discipline.
  - **Bridge & River Pathfinding**: Weighted grid search routes `FAST` scouts and blocked tanks around impassable `Water` and `Steel` toward `Bridge` crossings.
- **Custom Map Editor & Shareable Stage Codes (`TD1-...`)**:
  - Build Small (`13×13`), Medium (`15×15`), or Large (`19×19`) custom maps stored cleanly under `~/.tanks-dendy/custom_maps/` (separate from Campaign, with Delete-with-Shift).
  - Click **Copy Code (`C`)** in the Map Editor to export any map as a compact `GZIP` + `CRC16` + `Base64` string (`TD1-...`) and share it over chat; friends can press **Import Code (`V`)** in either the Stage Picker or Map Editor to play immediately.
- **Fixed `820×600` Cabinet Viewport + Aspect-Ratio Fullscreen (`F11`)**: Consistent logical dimensions across `13×13`, `15×15`, and `19×19` maps, with crisp letterboxed/pillarboxed scaling and an unbroken 4-sided arcade cabinet frame in `F11` Fullscreen.

## Controls

| Action | 1-Player Mode | 2-Player Co-op Mode |
|---|---|---|
| **Player 1 Move / Fire** | `WASD` or `Arrows` / `Space` | `WASD` / `Space` or `F` |
| **Player 2 Move / Fire** | — | `Arrows` / `Enter`, `/`, or `Numpad 0` |
| **Pause / Mute / Retry / Menu** | `P` / `M` / `R` / `Esc` | `P` / `M` / `R` / `Esc` |
| **Fullscreen Toggle** | `F11` (any screen) | `F11` (any screen) |
| **Editor Copy / Paste Stage Code** | `C` / `V` | `C` / `V` |
