package model.roles;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import model.enums.ActionType;
import model.enums.RoleType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RoleRegistryTest {

    @AfterEach
    void tearDown() {
        RoleRegistry.resetDefaults();
    }

    @Test
    void registryProvidesConsistentMetadataForAllRegisteredRoles() {
        assertEquals("Werewolf", RoleRegistry.getDisplayName("WEREWOLF"));
        assertEquals("Warga Desa", RoleRegistry.getDisplayName("VILLAGER"));
        assertEquals("Peran Tersembunyi", RoleRegistry.getDisplayName("UNKNOWN"));
        assertEquals(ActionType.PROTECT, RoleRegistry.getNightAction("GUARDIAN"));
        assertTrue(RoleRegistry.canTargetSelf("GUARDIAN"));
        assertFalse(RoleRegistry.canTargetSelf("WEREWOLF"));
        assertTrue(RoleRegistry.hasWerewolfChatAccess("WEREWOLF"));
        assertFalse(RoleRegistry.hasWerewolfChatAccess("SEER"));
    }

    @Test
    void buildRolePoolMatchesPlayerCountAndIncludesWerewolf() {
        ArrayList<Role> pool6 = RoleRegistry.buildRolePool(6);
        assertEquals(6, pool6.size());
        long wolves6 = pool6.stream().filter(r -> r.getRoleType() == RoleType.WEREWOLF).count();
        assertEquals(1, wolves6);

        ArrayList<Role> pool12 = RoleRegistry.buildRolePool(12);
        assertEquals(12, pool12.size());
        long wolves12 = pool12.stream().filter(r -> r.getRoleType() == RoleType.WEREWOLF).count();
        assertEquals(3, wolves12);
    }
}
