package model;

public final class RoomSettings {

    public static final int DEFAULT_NIGHT_SECONDS = 45;
    public static final int DEFAULT_DISCUSSION_SECONDS = 60;
    public static final int DEFAULT_VOTING_SECONDS = 30;
    public static final int DEFAULT_MAX_PLAYERS = Room.MAX_PLAYERS;
    public static final boolean DEFAULT_EARLY_ADVANCE = true;

    public static final int MIN_PHASE_SECONDS = 15;
    public static final int MAX_NIGHT_SECONDS = 120;
    public static final int MAX_DISCUSSION_SECONDS = 180;
    public static final int MAX_VOTING_SECONDS = 120;

    private final int nightDurationSeconds;
    private final int discussionDurationSeconds;
    private final int votingDurationSeconds;
    private final int maxPlayers;
    private final boolean earlyAdvanceEnabled;

    public RoomSettings() {
        this(
            DEFAULT_NIGHT_SECONDS,
            DEFAULT_DISCUSSION_SECONDS,
            DEFAULT_VOTING_SECONDS,
            DEFAULT_MAX_PLAYERS,
            DEFAULT_EARLY_ADVANCE
        );
    }

    public RoomSettings(
            int nightDurationSeconds,
            int discussionDurationSeconds,
            int votingDurationSeconds,
            int maxPlayers,
            boolean earlyAdvanceEnabled
    ) {
        this.nightDurationSeconds = clamp(nightDurationSeconds, MIN_PHASE_SECONDS, MAX_NIGHT_SECONDS);
        this.discussionDurationSeconds = clamp(discussionDurationSeconds, MIN_PHASE_SECONDS, MAX_DISCUSSION_SECONDS);
        this.votingDurationSeconds = clamp(votingDurationSeconds, MIN_PHASE_SECONDS, MAX_VOTING_SECONDS);
        this.maxPlayers = clamp(maxPlayers, Room.MIN_PLAYERS, Room.MAX_PLAYERS);
        this.earlyAdvanceEnabled = earlyAdvanceEnabled;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public int getNightDurationSeconds() {
        return nightDurationSeconds;
    }

    public int getDiscussionDurationSeconds() {
        return discussionDurationSeconds;
    }

    public int getVotingDurationSeconds() {
        return votingDurationSeconds;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public boolean isEarlyAdvanceEnabled() {
        return earlyAdvanceEnabled;
    }

    public RoomSettings withMaxPlayers(int nextMaxPlayers) {
        return new RoomSettings(
            nightDurationSeconds,
            discussionDurationSeconds,
            votingDurationSeconds,
            nextMaxPlayers,
            earlyAdvanceEnabled
        );
    }
}
