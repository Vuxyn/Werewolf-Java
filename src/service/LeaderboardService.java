package service;

import dao.MatchDaoImpl;
import dao.StatisticsDaoImpl;
import dao.contracts.MatchDao;
import dao.contracts.StatisticsDao;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.MatchHistoryEntry;
import model.PlayerStatistics;
import util.AppLogger;

public class LeaderboardService {

    private static final Logger LOGGER = AppLogger.getLogger(LeaderboardService.class);
    private static final int DEFAULT_LEADERBOARD_LIMIT = 20;
    private static final int DEFAULT_HISTORY_LIMIT = 15;

    private final StatisticsDao statisticsDao;
    private final MatchDao matchDao;

    public LeaderboardService() {
        this(new StatisticsDaoImpl(), new MatchDaoImpl());
    }

    public LeaderboardService(StatisticsDao statisticsDao, MatchDao matchDao) {
        if (statisticsDao == null || matchDao == null) {
            throw new IllegalArgumentException("StatisticsDao dan MatchDao tidak boleh null.");
        }
        this.statisticsDao = statisticsDao;
        this.matchDao = matchDao;
    }

    public ArrayList<PlayerStatistics> getLeaderboard(int limit) {
        int safeLimit = limit <= 0 ? DEFAULT_LEADERBOARD_LIMIT : Math.min(limit, 100);
        try {
            return statisticsDao.getLeaderboard(safeLimit);
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Gagal memuat leaderboard: " + e.getMessage(), e);
            return null;
        }
    }

    public ArrayList<MatchHistoryEntry> getPlayerHistory(int accountId, int limit) {
        if (accountId <= 0) {
            return new ArrayList<>();
        }
        int safeLimit = limit <= 0 ? DEFAULT_HISTORY_LIMIT : Math.min(limit, 50);
        try {
            return matchDao.getDetailedHistory(accountId, safeLimit);
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Gagal memuat riwayat pertandingan akun " + accountId + ": " + e.getMessage(), e);
            return null;
        }
    }
}
