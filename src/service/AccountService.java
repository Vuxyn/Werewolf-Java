package service;

import dao.PlayerDaoImpl;
import dao.contracts.PlayerDao;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.PlayerAccount;
import model.enums.AccountStatus;
import util.AppLogger;
import util.PasswordUtil;

public class AccountService {
    private static final Logger LOGGER = AppLogger.getLogger(AccountService.class);
    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final int MAX_USERNAME_LENGTH = 50;
    private static final int MAX_DISPLAY_NAME_LENGTH = 80;

    private final PlayerDao playerDao;

    public AccountService() {
        this(new PlayerDaoImpl());
    }

    public AccountService(PlayerDao playerDao) {
        if (playerDao == null) {
            throw new IllegalArgumentException("PlayerDao tidak boleh null.");
        }
        this.playerDao = playerDao;
    }

    public PlayerAccount authenticate(String username, String password) {
        if (username == null || username.trim().isEmpty() || password == null || password.isEmpty()) {
            return null;
        }

        char[] passwordChars = password.toCharArray();
        try {
            PlayerAccount account = playerDao.findByUsername(username.trim());
            if (account == null || !account.isActive()) {
                return null;
            }

            byte[] storedHash = account.getPasswordHash();
            byte[] storedSalt = account.getPasswordSalt();
            try {
                if (!PasswordUtil.verifyPassword(passwordChars, storedHash, storedSalt)) {
                    return null;
                }
            } finally {
                clearBytes(storedHash);
                clearBytes(storedSalt);
                account.clearCredentials();
            }

            return account;
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Gagal autentikasi akun: " + e.getMessage(), e);
            return null;
        } finally {
            Arrays.fill(passwordChars, '\0');
        }
    }

    public PlayerAccount register(String username, String password, String displayName) {
        if (username == null || displayName == null || password == null) {
            return null;
        }

        String cleanUsername = username.trim();
        String cleanDisplayName = displayName.trim();
        if (cleanUsername.isEmpty() || cleanUsername.length() > MAX_USERNAME_LENGTH) {
            return null;
        }
        if (cleanDisplayName.isEmpty() || cleanDisplayName.length() > MAX_DISPLAY_NAME_LENGTH) {
            return null;
        }
        if (password.trim().length() < MIN_PASSWORD_LENGTH) {
            return null;
        }
        if (hasProtocolChar(cleanUsername) || hasProtocolChar(cleanDisplayName)) {
            return null;
        }

        char[] passwordChars = password.toCharArray();
        byte[] salt = PasswordUtil.generateSalt();
        byte[] hash = null;

        try {
            hash = PasswordUtil.hashPassword(passwordChars, salt);
            PlayerAccount candidate = new PlayerAccount(
                0,
                cleanUsername,
                cleanDisplayName,
                hash,
                salt,
                AccountStatus.ACTIVE,
                null
            );

            boolean saved = playerDao.insert(candidate);
            candidate.clearCredentials();
            if (!saved) {
                return null;
            }

            PlayerAccount created = playerDao.findByUsername(cleanUsername);
            if (created != null) {
                created.clearCredentials();
            }
            return created;
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Gagal mendaftarkan akun: " + e.getMessage(), e);
            return null;
        } finally {
            Arrays.fill(passwordChars, '\0');
            clearBytes(salt);
            clearBytes(hash);
        }
    }

    private static boolean hasProtocolChar(String text) {
        return text.indexOf('|') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0;
    }

    private static void clearBytes(byte[] bytes) {
        if (bytes != null) {
            Arrays.fill(bytes, (byte) 0);
        }
    }
}
