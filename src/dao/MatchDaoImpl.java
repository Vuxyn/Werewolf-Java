package dao;

import dao.contracts.MatchDao;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import model.MatchHistoryEntry;
import model.MatchResult;
import model.enums.Faction;
import model.enums.MatchOutcome;
import model.enums.RoleType;
import util.ValidationUtil;

public class MatchDaoImpl extends BaseDao implements MatchDao {

    private static final String SQL_INSERT =
            "INSERT INTO matches "
            + "(source_match_id, winner, outcome, started_at, finished_at, total_rounds, duration_seconds) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_FIND_BY_ID =
            "SELECT match_id, winner, outcome, started_at, finished_at, total_rounds "
            + "FROM matches WHERE match_id = ?";
    private static final String SQL_FIND_ALL =
            "SELECT match_id, winner, outcome, started_at, finished_at, total_rounds "
            + "FROM matches ORDER BY finished_at DESC, match_id DESC";
    private static final String SQL_UPDATE =
            "UPDATE matches SET winner = ?, outcome = ?, started_at = ?, finished_at = ?, "
            + "total_rounds = ?, duration_seconds = ? WHERE match_id = ?";
    private static final String SQL_DELETE =
            "DELETE FROM matches WHERE match_id = ?";
    private static final String SQL_INSERT_PARTICIPANT =
            "INSERT INTO match_participants "
            + "(match_id, account_id, faction, role_type, individual_result) "
            + "VALUES (?, ?, ?, ?, ?)";
    private static final String SQL_UPDATE_STATISTICS =
            "UPDATE player_statistics SET "
            + "total_matches = total_matches + 1, "
            + "wins = wins + ?, losses = losses + ?, draws = draws + ?, "
            + "hero_wins = hero_wins + ?, villain_wins = villain_wins + ? "
            + "WHERE account_id = ?";
    private static final String SQL_FIND_HISTORY =
            "SELECT m.match_id, m.winner, m.outcome, m.started_at, m.finished_at, m.total_rounds "
            + "FROM matches m "
            + "JOIN match_participants p ON p.match_id = m.match_id "
            + "WHERE p.account_id = ? "
            + "ORDER BY m.finished_at DESC, m.match_id DESC";
    private static final String SQL_FIND_DETAILED_HISTORY =
            "SELECT m.match_id, m.winner, m.outcome, m.started_at, m.finished_at, "
            + "m.total_rounds, m.duration_seconds, p.role_type, p.faction, p.individual_result "
            + "FROM matches m "
            + "JOIN match_participants p ON p.match_id = m.match_id "
            + "WHERE p.account_id = ? "
            + "ORDER BY m.finished_at DESC, m.match_id DESC LIMIT ?";

    @Override
    public boolean insert(MatchResult result) throws SQLException {
        validateResult(result);
        try (Connection conn = DatabaseManager.getConnection()) {
            return insertMatch(conn, result) > 0;
        }
    }

    @Override
    public MatchResult findById(int matchId) throws SQLException {
        ValidationUtil.checkPositive(matchId, "Match ID must be positive.");
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, matchId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapMatch(rs) : null;
            }
        }
    }

    @Override
    public ArrayList<MatchResult> findAll() throws SQLException {
        ArrayList<MatchResult> matches = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                matches.add(mapMatch(rs));
            }
        }
        return matches;
    }

    @Override
    public boolean update(MatchResult result) throws SQLException {
        validateResult(result);
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            setWinnerParam(ps, 1, result.getWinner());
            ps.setString(2, result.getOutcome().name());
            ps.setTimestamp(3, Timestamp.valueOf(result.getStartedAt()));
            ps.setTimestamp(4, Timestamp.valueOf(result.getFinishedAt()));
            ps.setInt(5, result.getTotalRounds());
            ps.setLong(6, result.getDuration().getSeconds());
            ps.setInt(7, result.getMatchId());
            return ps.executeUpdate() == 1;
        }
    }

    @Override
    public boolean delete(int matchId) throws SQLException {
        ValidationUtil.checkPositive(matchId, "Match ID must be positive.");
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, matchId);
            return ps.executeUpdate() == 1;
        }
    }

    @Override
    public boolean saveResult(
            MatchResult result,
            List<Integer> accountIds,
            List<Faction> factions,
            List<RoleType> roleTypes
    ) throws SQLException {
        validateResult(result);
        validateParticipants(accountIds, factions, roleTypes);

        Connection conn = null;
        try {
            conn = DatabaseManager.getConnection();
            conn.setAutoCommit(false);

            int matchId = insertMatch(conn, result);
            for (int i = 0; i < accountIds.size(); i++) {
                int accountId = accountIds.get(i);
                Faction faction = factions.get(i);
                RoleType roleType = roleTypes.get(i);
                String statusHasil = getIndividualResult(result, faction);

                insertParticipant(conn, matchId, accountId, faction, roleType, statusHasil);
                updateStatistics(conn, accountId, faction, statusHasil);
            }

            conn.commit();
            return true;
        } catch (SQLException | RuntimeException e) {
            rollback(conn);
            throw e;
        } finally {
            close(conn);
        }
    }

    @Override
    public ArrayList<MatchResult> getHistory(int accountId) throws SQLException {
        ValidationUtil.checkPositive(accountId, "Account ID must be positive.");
        ArrayList<MatchResult> history = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement ps = conn.prepareStatement(SQL_FIND_HISTORY)) {
            ps.setInt(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    history.add(mapMatch(rs));
                }
            }
        }
        return history;
    }

    @Override
    public ArrayList<MatchHistoryEntry> getDetailedHistory(int accountId, int limit) throws SQLException {
        ValidationUtil.checkPositive(accountId, "Account ID must be positive.");
        ValidationUtil.checkRange(limit, 1, 100, "History limit must be between 1 and 100.");
        ArrayList<MatchHistoryEntry> history = new ArrayList<>();
        try (Connection conn = DatabaseManager.getConnection();
                PreparedStatement ps = conn.prepareStatement(SQL_FIND_DETAILED_HISTORY)) {
            ps.setInt(1, accountId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp startedAt = rs.getTimestamp("started_at");
                    Timestamp finishedAt = rs.getTimestamp("finished_at");
                    String winnerText = rs.getString("winner");
                    String roleText = rs.getString("role_type");
                    String factionText = rs.getString("faction");
                    history.add(new MatchHistoryEntry(
                        rs.getInt("match_id"),
                        winnerText == null ? null : Faction.valueOf(winnerText),
                        MatchOutcome.valueOf(rs.getString("outcome")),
                        startedAt == null ? null : startedAt.toLocalDateTime(),
                        finishedAt == null ? null : finishedAt.toLocalDateTime(),
                        rs.getInt("total_rounds"),
                        rs.getLong("duration_seconds"),
                        roleText == null ? null : RoleType.valueOf(roleText),
                        factionText == null ? null : Faction.valueOf(factionText),
                        rs.getString("individual_result")
                    ));
                }
            }
        }
        return history;
    }

    private int insertMatch(Connection conn, MatchResult result) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, result.getMatchId());
            setWinnerParam(ps, 2, result.getWinner());
            ps.setString(3, result.getOutcome().name());
            ps.setTimestamp(4, Timestamp.valueOf(result.getStartedAt()));
            ps.setTimestamp(5, Timestamp.valueOf(result.getFinishedAt()));
            ps.setInt(6, result.getTotalRounds());
            ps.setLong(7, result.getDuration().getSeconds());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Database tidak mengembalikan match_id baru.");
    }

    private void insertParticipant(
            Connection conn,
            int matchId,
            int accountId,
            Faction faction,
            RoleType roleType,
            String individualResult
    ) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT_PARTICIPANT)) {
            ps.setInt(1, matchId);
            ps.setInt(2, accountId);
            ps.setString(3, faction.name());
            ps.setString(4, roleType.name());
            ps.setString(5, individualResult);
            ps.executeUpdate();
        }
    }

    private void updateStatistics(
            Connection conn,
            int accountId,
            Faction faction,
            String individualResult
    ) throws SQLException {
        int win = "WIN".equals(individualResult) ? 1 : 0;
        int loss = "LOSS".equals(individualResult) ? 1 : 0;
        int draw = "DRAW".equals(individualResult) ? 1 : 0;
        int heroWin = (win == 1 && faction == Faction.HERO) ? 1 : 0;
        int villainWin = (win == 1 && faction == Faction.VILLAIN) ? 1 : 0;

        try (PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_STATISTICS)) {
            ps.setInt(1, win);
            ps.setInt(2, loss);
            ps.setInt(3, draw);
            ps.setInt(4, heroWin);
            ps.setInt(5, villainWin);
            ps.setInt(6, accountId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Baris statistik tidak ditemukan untuk account_id " + accountId);
            }
        }
    }

    private void setWinnerParam(PreparedStatement ps, int index, Faction winner) throws SQLException {
        if (winner == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, winner.name());
        }
    }

    private String getIndividualResult(MatchResult result, Faction faction) {
        if (result.getOutcome() == MatchOutcome.DRAW) {
            return "DRAW";
        }
        return (faction == result.getWinner()) ? "WIN" : "LOSS";
    }

    private MatchResult mapMatch(ResultSet rs) throws SQLException {
        Timestamp startedAt = rs.getTimestamp("started_at");
        Timestamp finishedAt = rs.getTimestamp("finished_at");
        String winnerText = rs.getString("winner");

        return new MatchResult(
            rs.getInt("match_id"),
            winnerText == null ? null : Faction.valueOf(winnerText),
            MatchOutcome.valueOf(rs.getString("outcome")),
            startedAt == null ? null : startedAt.toLocalDateTime(),
            finishedAt == null ? null : finishedAt.toLocalDateTime(),
            rs.getInt("total_rounds")
        );
    }

    private void validateResult(MatchResult result) {
        ValidationUtil.checkNotNull(result, "MatchResult must not be null.");
        ValidationUtil.checkPositive(result.getMatchId(), "Match ID must be positive.");
        ValidationUtil.checkNotNull(result.getOutcome(), "Match outcome must not be null.");
        ValidationUtil.checkNotNull(result.getStartedAt(), "Start time must not be null.");
        ValidationUtil.checkNotNull(result.getFinishedAt(), "Finish time must not be null.");

        if (result.getOutcome() == MatchOutcome.ONGOING) {
            throw new IllegalArgumentException("Match belum selesai.");
        }
        if (result.getFinishedAt().isBefore(result.getStartedAt()) || result.getTotalRounds() < 0) {
            throw new IllegalArgumentException("Waktu atau jumlah ronde tidak valid.");
        }
        if (result.getOutcome() == MatchOutcome.HERO_WIN && result.getWinner() != Faction.HERO) {
            throw new IllegalArgumentException("Winner harus HERO.");
        }
        if (result.getOutcome() == MatchOutcome.VILLAIN_WIN && result.getWinner() != Faction.VILLAIN) {
            throw new IllegalArgumentException("Winner harus VILLAIN.");
        }
        if (result.getOutcome() == MatchOutcome.DRAW && result.getWinner() != null) {
            throw new IllegalArgumentException("Winner harus null saat DRAW.");
        }
    }

    private void validateParticipants(
            List<Integer> accountIds,
            List<Faction> factions,
            List<RoleType> roleTypes
    ) {
        if (accountIds == null || factions == null || roleTypes == null || accountIds.isEmpty()) {
            throw new IllegalArgumentException("Daftar peserta tidak boleh kosong.");
        }
        if (accountIds.size() != factions.size() || accountIds.size() != roleTypes.size()) {
            throw new IllegalArgumentException("Jumlah data peserta tidak cocok.");
        }

        ArrayList<Integer> seen = new ArrayList<>();
        for (int i = 0; i < accountIds.size(); i++) {
            Integer id = accountIds.get(i);
            if (id == null || id <= 0 || factions.get(i) == null || roleTypes.get(i) == null) {
                throw new IllegalArgumentException("Data peserta tidak valid.");
            }
            if (seen.contains(id)) {
                throw new IllegalArgumentException("Account ID peserta duplikat.");
            }
            seen.add(id);
        }
    }
}
