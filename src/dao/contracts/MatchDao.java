package dao.contracts;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import model.MatchHistoryEntry;
import model.MatchResult;
import model.enums.Faction;
import model.enums.RoleType;

public interface MatchDao {

    boolean insert(MatchResult result) throws SQLException;

    MatchResult findById(int matchId) throws SQLException;

    ArrayList<MatchResult> findAll() throws SQLException;

    boolean update(MatchResult result) throws SQLException;

    boolean delete(int matchId) throws SQLException;

    boolean saveResult(
            MatchResult result,
            List<Integer> accountIds,
            List<Faction> factions,
            List<RoleType> roleTypes
    ) throws SQLException;

    ArrayList<MatchResult> getHistory(int accountId) throws SQLException;

    default ArrayList<MatchHistoryEntry> getDetailedHistory(int accountId, int limit) throws SQLException {
        ArrayList<MatchHistoryEntry> entries = new ArrayList<>();
        ArrayList<MatchResult> matches = getHistory(accountId);
        int max = Math.min(Math.max(1, limit), matches.size());
        for (int i = 0; i < max; i++) {
            MatchResult m = matches.get(i);
            entries.add(new MatchHistoryEntry(
                m.getMatchId(),
                m.getWinner(),
                m.getOutcome(),
                m.getStartedAt(),
                m.getFinishedAt(),
                m.getTotalRounds(),
                m.getDuration().getSeconds(),
                null,
                null,
                m.getOutcome() == null ? "DRAW" : m.getOutcome().name()
            ));
        }
        return entries;
    }
}
