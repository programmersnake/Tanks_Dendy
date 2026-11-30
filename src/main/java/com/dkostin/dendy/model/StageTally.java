package com.dkostin.dendy.model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Classic Battle City end-of-stage score breakdown per enemy archetype for 1P and 2P,
 * including the Co-op MVP bonus award.
 */
public record StageTally(
    int levelNumber,
    GameMode mode,
    Map<EnemyType, Integer> player1Kills,
    Map<EnemyType, Integer> player2Kills,
    int player1StagePoints,
    int player2StagePoints,
    PlayerId mvpWinner,
    int mvpBonusPoints,
    int campaignTotalScore
) {
    public StageTally {
        player1Kills = Collections.unmodifiableMap(new EnumMap<>(player1Kills));
        player2Kills = Collections.unmodifiableMap(new EnumMap<>(player2Kills));
    }

    public int totalKillsFor(PlayerId playerId) {
        Map<EnemyType, Integer> map = (playerId == PlayerId.PLAYER_2) ? player2Kills : player1Kills;
        return map.values().stream().mapToInt(Integer::intValue).sum();
    }

    /**
     * Format a clean multi-line monospace Battle City tally table for the stage-clear / game-over screen.
     */
    public String formatBreakdownTable() {
        StringBuilder sb = new StringBuilder();
        boolean twoP = mode.isTwoPlayer();

        if (twoP) {
            sb.append(String.format("%-12s %8s %10s%n", "ENEMY TYPE", "1P KILLS", "2P KILLS"));
            sb.append("----------------------------------\n");
        } else {
            sb.append(String.format("%-14s %6s %10s%n", "ENEMY TYPE", "KILLS", "POINTS"));
            sb.append("----------------------------------\n");
        }

        for (EnemyType type : EnemyType.values()) {
            int k1 = player1Kills.getOrDefault(type, 0);
            int k2 = player2Kills.getOrDefault(type, 0);
            if (type == EnemyType.BOSS && k1 == 0 && k2 == 0) {
                continue;
            }
            if (twoP) {
                sb.append(String.format(
                    "%-8s %3d  %2dx=%-4d  %2dx=%-4d%n",
                    type.getDisplayName(),
                    type.getScoreValue(),
                    k1, k1 * type.getScoreValue(),
                    k2, k2 * type.getScoreValue()
                ));
            } else {
                sb.append(String.format(
                    "%-10s %-4d %4d   %8d%n",
                    type.getDisplayName(),
                    type.getScoreValue(),
                    k1,
                    k1 * type.getScoreValue()
                ));
            }
        }

        sb.append("----------------------------------\n");
        if (twoP) {
            sb.append(String.format(
                "STAGE PTS     1P:%-5d  2P:%-5d%n", player1StagePoints, player2StagePoints
            ));
            if (mvpWinner != null && mvpBonusPoints > 0) {
                String tag = (mvpWinner == PlayerId.PLAYER_2) ? "2P GREEN" : "1P GOLD";
                sb.append(String.format("CO-OP MVP     %s +%d PTS!%n", tag, mvpBonusPoints));
            }
        }
        sb.append(String.format("TOTAL SCORE   %d", campaignTotalScore));
        return sb.toString();
    }
}
