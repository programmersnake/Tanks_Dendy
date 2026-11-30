package com.dkostin.dendy.model;

/**
 * Carries player lives, upgrade stars, and cumulative score across stages in a campaign run.
 */
public record CampaignProgress(
    GameMode mode,
    int player1Lives,
    int player1UpgradeTier,
    int player1Score,
    int player2Lives,
    int player2UpgradeTier,
    int player2Score
) {
    public static CampaignProgress fresh(GameMode mode) {
        return new CampaignProgress(
            mode,
            GameConfig.DEFAULT_PLAYER_LIVES,
            0,
            0,
            mode.isTwoPlayer() ? GameConfig.DEFAULT_PLAYER_LIVES : 0,
            0,
            0
        );
    }

    public int totalScore() {
        return player1Score + player2Score;
    }
}
