package model;

import java.time.LocalDateTime;
import model.enums.Faction;
import model.enums.MatchOutcome;
import model.enums.RoleType;

public final class MatchHistoryEntry {

    private final int matchId;
    private final Faction winner;
    private final MatchOutcome outcome;
    private final LocalDateTime startedAt;
    private final LocalDateTime finishedAt;
    private final int totalRounds;
    private final long durationSeconds;
    private final RoleType playerRole;
    private final Faction playerFaction;
    private final String individualResult;

    public MatchHistoryEntry(
            int matchId,
            Faction winner,
            MatchOutcome outcome,
            LocalDateTime startedAt,
            LocalDateTime finishedAt,
            int totalRounds,
            long durationSeconds,
            RoleType playerRole,
            Faction playerFaction,
            String individualResult
    ) {
        this.matchId = matchId;
        this.winner = winner;
        this.outcome = outcome;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.totalRounds = totalRounds;
        this.durationSeconds = Math.max(0L, durationSeconds);
        this.playerRole = playerRole;
        this.playerFaction = playerFaction;
        this.individualResult = individualResult == null ? "DRAW" : individualResult;
    }

    public int getMatchId() {
        return matchId;
    }

    public Faction getWinner() {
        return winner;
    }

    public MatchOutcome getOutcome() {
        return outcome;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public int getTotalRounds() {
        return totalRounds;
    }

    public long getDurationSeconds() {
        return durationSeconds;
    }

    public RoleType getPlayerRole() {
        return playerRole;
    }

    public Faction getPlayerFaction() {
        return playerFaction;
    }

    public String getIndividualResult() {
        return individualResult;
    }
}
