package service;

import static org.junit.jupiter.api.Assertions.*;

import dao.contracts.MatchDao;
import dao.contracts.StatisticsDao;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import model.MatchHistoryEntry;
import model.MatchResult;
import model.PlayerStatistics;
import model.enums.Faction;
import model.enums.MatchOutcome;
import model.enums.RoleType;
import org.junit.jupiter.api.Test;

class LeaderboardServiceTest {

    @Test
    void returnsLeaderboardAndDetailedMatchHistory() {
        StatisticsDao statsDao = new StatisticsDao() {
            @Override public boolean insert(PlayerStatistics stats) { return false; }
            @Override public PlayerStatistics findById(int accountId) { return null; }
            @Override public ArrayList<PlayerStatistics> findAll() { return new ArrayList<>(); }
            @Override public boolean update(PlayerStatistics stats) { return false; }
            @Override public boolean delete(int accountId) { return false; }

            @Override
            public ArrayList<PlayerStatistics> getLeaderboard(int limit) {
                ArrayList<PlayerStatistics> list = new ArrayList<>();
                list.add(new PlayerStatistics(1, "Alice", 10, 8, 1, 1));
                list.add(new PlayerStatistics(2, "Bob", 6, 3, 2, 1));
                return list;
            }
        };

        MatchDao matchDao = new MatchDao() {
            @Override public boolean insert(MatchResult result) { return false; }
            @Override public MatchResult findById(int matchId) { return null; }
            @Override public ArrayList<MatchResult> findAll() { return new ArrayList<>(); }
            @Override public boolean update(MatchResult result) { return false; }
            @Override public boolean delete(int matchId) { return false; }
            @Override public boolean saveResult(MatchResult r, List<Integer> a, List<Faction> f, List<RoleType> rt) { return false; }
            @Override public ArrayList<MatchResult> getHistory(int accountId) { return new ArrayList<>(); }

            @Override
            public ArrayList<MatchHistoryEntry> getDetailedHistory(int accountId, int limit) throws SQLException {
                ArrayList<MatchHistoryEntry> list = new ArrayList<>();
                list.add(new MatchHistoryEntry(
                    9,
                    Faction.HERO,
                    MatchOutcome.HERO_WIN,
                    LocalDateTime.now().minusMinutes(5),
                    LocalDateTime.now(),
                    3,
                    300,
                    RoleType.SEER,
                    Faction.HERO,
                    "WIN"
                ));
                return list;
            }
        };

        LeaderboardService service = new LeaderboardService(statsDao, matchDao);
        ArrayList<PlayerStatistics> board = service.getLeaderboard(10);
        assertNotNull(board);
        assertEquals(2, board.size());
        assertEquals("Alice", board.get(0).getDisplayName());
        assertEquals(80.0, board.get(0).getWinRate(), 0.01);

        ArrayList<MatchHistoryEntry> history = service.getPlayerHistory(1, 5);
        assertNotNull(history);
        assertEquals(1, history.size());
        assertEquals("WIN", history.get(0).getIndividualResult());
        assertEquals(RoleType.SEER, history.get(0).getPlayerRole());
    }
}
