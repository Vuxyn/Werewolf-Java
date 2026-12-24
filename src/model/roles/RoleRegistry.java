package model.roles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import model.enums.ActionType;
import model.enums.Faction;
import model.enums.RoleType;

/**
 * Registri terpusat untuk definisi role.
 * Catatan: daftar role permainan masih dapat berubah sesuai keputusan final tim;
 * seluruh penambahan, perubahan, atau penyesuaian metadata role cukup dilakukan di sini.
 */
public final class RoleRegistry {

    private static final Map<RoleType, RoleDefinition> REGISTRY = new LinkedHashMap<>();

    static {
        resetDefaults();
    }

    private RoleRegistry() {
    }

    public static synchronized void resetDefaults() {
        REGISTRY.clear();
        register(new RoleDefinition(
            RoleType.WEREWOLF,
            "Werewolf",
            Faction.VILLAIN,
            ActionType.KILL,
            false,
            true,
            false,
            false,
            true,
            0,
            "Pilih satu target untuk dieliminasi bersama rekan Serigala.",
            "Setiap malam, pilih satu warga untuk dieliminasi dan berdiskusilah bersama rekanmu di tab Serigala. Menang jika jumlah Serigala menyamai atau melebihi warga.",
            WerewolfRole::new
        ));
        register(new RoleDefinition(
            RoleType.SEER,
            "Seer",
            Faction.HERO,
            ActionType.INSPECT,
            false,
            true,
            true,
            false,
            false,
            10,
            "Pilih satu pemain hidup untuk diperiksa secara privat.",
            "Setiap malam, periksa satu pemain hidup untuk mengungkap rolenya. Hasil penglihatan akan dikirim secara privat hanya kepadamu.",
            SeerRole::new
        ));
        register(new RoleDefinition(
            RoleType.GUARDIAN,
            "Guardian",
            Faction.HERO,
            ActionType.PROTECT,
            true,
            false,
            true,
            true,
            false,
            20,
            "Pilih satu pemain untuk dilindungi (tidak bisa sama 2 malam beruntun).",
            "Setiap malam, lindungi satu pemain (termasuk dirimu sendiri) dari serangan Werewolf. Pilihan langsung terkunci dan tidak boleh sama dua malam berturut-turut.",
            GuardianRole::new
        ));
        register(new RoleDefinition(
            RoleType.HUNTER,
            "Hunter",
            Faction.HERO,
            ActionType.MARK,
            false,
            true,
            false,
            false,
            false,
            30,
            "Tandai satu pemain hidup yang akan ikut gugur jika kamu tereliminasi.",
            "Setiap malam, tandai satu pemain hidup sebagai incaranmu. Jika kamu tereliminasi pada ronde tersebut, pemain yang kamu tandai akan ikut gugur bersamamu.",
            HunterRole::new
        ));
        register(new RoleDefinition(
            RoleType.FRAMER,
            "Penyesat",
            Faction.VILLAIN,
            ActionType.FRAME,
            false,
            true,
            true,
            false,
            false,
            40,
            "Pilih satu pemain agar terdeteksi sebagai Werewolf oleh Seer malam ini.",
            "Setiap malam, pilih satu pemain hidup untuk difitnah. Jika Seer memeriksa pemain tersebut malam ini, dia akan terdeteksi sebagai Werewolf.",
            FramerRole::new
        ));
        register(new RoleDefinition(
            RoleType.VILLAGER,
            "Warga Desa",
            Faction.HERO,
            ActionType.NONE,
            false,
            true,
            false,
            false,
            false,
            100,
            "Tidak ada aksi malam. Tunggu fajar dan bantu temukan Werewolf saat siang.",
            "Kamu tidak memiliki kemampuan khusus di malam hari. Manfaatkan diskusi siang untuk mencari kejanggalan dan singkirkan Werewolf melalui voting.",
            VillagerRole::new
        ));
    }

    public static synchronized void register(RoleDefinition definition) {
        if (definition == null) {
            throw new IllegalArgumentException("RoleDefinition tidak boleh null.");
        }
        REGISTRY.put(definition.getRoleType(), definition);
    }

    public static synchronized RoleDefinition find(RoleType type) {
        return type == null ? null : REGISTRY.get(type);
    }

    public static synchronized RoleDefinition findByCode(String roleCode) {
        if (roleCode == null || roleCode.trim().isEmpty()) {
            return null;
        }
        try {
            RoleType type = RoleType.valueOf(roleCode.trim().toUpperCase(Locale.ROOT));
            return REGISTRY.get(type);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static synchronized List<RoleDefinition> getAllDefinitions() {
        return Collections.unmodifiableList(new ArrayList<>(REGISTRY.values()));
    }

    public static synchronized Role createRole(RoleType type) {
        RoleDefinition def = find(type);
        if (def == null) {
            throw new IllegalArgumentException("Role tidak terdaftar: " + type);
        }
        return def.createRole();
    }

    public static synchronized ArrayList<Role> buildRolePool(int playerCount) {
        ArrayList<Role> pool = new ArrayList<>();
        if (playerCount <= 0) {
            return pool;
        }

        RoleDefinition werewolfDef = find(RoleType.WEREWOLF);
        int werewolfCount = Math.max(1, playerCount / 4);
        if (werewolfDef != null) {
            for (int i = 0; i < werewolfCount && pool.size() < playerCount; i++) {
                pool.add(werewolfDef.createRole());
            }
        }

        List<RoleDefinition> specials = new ArrayList<>();
        for (RoleDefinition def : REGISTRY.values()) {
            if (def.getRoleType() != RoleType.WEREWOLF && def.getRoleType() != RoleType.VILLAGER) {
                specials.add(def);
            }
        }
        specials.sort(Comparator.comparingInt(RoleDefinition::getPoolPriority));

        for (RoleDefinition special : specials) {
            if (pool.size() >= playerCount) {
                break;
            }
            pool.add(special.createRole());
        }

        RoleDefinition villagerDef = find(RoleType.VILLAGER);
        while (pool.size() < playerCount && villagerDef != null) {
            pool.add(villagerDef.createRole());
        }
        return pool;
    }

    public static String getDisplayName(String roleCode) {
        if (roleCode == null || roleCode.isEmpty() || "UNKNOWN".equals(roleCode) || "UNASSIGNED".equals(roleCode)) {
            return "Peran Tersembunyi";
        }
        RoleDefinition def = findByCode(roleCode);
        return def == null ? roleCode : def.getDisplayName();
    }

    public static ActionType getNightAction(String roleCode) {
        RoleDefinition def = findByCode(roleCode);
        return def == null ? ActionType.NONE : def.getNightAction();
    }

    public static boolean canTargetSelf(String roleCode) {
        RoleDefinition def = findByCode(roleCode);
        return def != null && def.canTargetSelf();
    }

    public static boolean locksAfterFirstNightAction(String roleCode) {
        RoleDefinition def = findByCode(roleCode);
        return def != null && def.locksAfterFirstNightAction();
    }

    public static boolean needsNightConfirmation(String roleCode) {
        RoleDefinition def = findByCode(roleCode);
        return def != null && def.needsNightConfirmation();
    }

    public static boolean hasWerewolfChatAccess(String roleCode) {
        RoleDefinition def = findByCode(roleCode);
        return def != null && def.hasWerewolfChatAccess();
    }

    public static String getInstruction(String roleCode) {
        RoleDefinition def = findByCode(roleCode);
        return def == null ? "Kamu tidak memiliki aksi malam." : def.getInstruction();
    }

    public static String getDescription(String roleCode) {
        RoleDefinition def = findByCode(roleCode);
        return def == null
            ? "Ikuti arahan setiap fase permainan dan bantu faksimu meraih kemenangan."
            : def.getDescription();
    }
}
