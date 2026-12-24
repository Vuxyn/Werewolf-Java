package service;

import dao.PlayerProfileDaoImpl;
import dao.contracts.PlayerProfileDao;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.PlayerProfile;
import util.AppLogger;

public class PlayerProfileService {

    private static final Logger LOGGER = AppLogger.getLogger(PlayerProfileService.class);

    private final PlayerProfileDao profileDao;

    public PlayerProfileService() {
        this(new PlayerProfileDaoImpl());
    }

    public PlayerProfileService(PlayerProfileDao profileDao) {
        if (profileDao == null) {
            throw new IllegalArgumentException("PlayerProfileDao tidak boleh null.");
        }
        this.profileDao = profileDao;
    }

    public PlayerProfile getProfile(int accountId) {
        if (accountId <= 0) {
            return null;
        }
        try {
            return profileDao.findByAccountId(accountId);
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Gagal mengambil profil pemain: " + e.getMessage(), e);
            return null;
        }
    }

    public boolean changeAvatar(int accountId, int avatarIndex) {
        if (accountId <= 0 || avatarIndex < 1 || avatarIndex > 12) {
            return false;
        }
        try {
            return profileDao.updateAvatarIndex(accountId, avatarIndex);
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Gagal memperbarui avatar pemain: " + e.getMessage(), e);
            return false;
        }
    }
}
