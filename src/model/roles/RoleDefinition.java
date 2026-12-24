package model.roles;

import java.util.function.Supplier;
import model.enums.ActionType;
import model.enums.Faction;
import model.enums.RoleType;

public final class RoleDefinition {

    private final RoleType roleType;
    private final String displayName;
    private final Faction faction;
    private final ActionType nightAction;
    private final boolean canTargetSelf;
    private final boolean canRepeatConsecutiveTarget;
    private final boolean locksAfterFirstNightAction;
    private final boolean needsNightConfirmation;
    private final boolean werewolfChatAccess;
    private final int poolPriority;
    private final String instruction;
    private final String description;
    private final Supplier<Role> factory;

    public RoleDefinition(
            RoleType roleType,
            String displayName,
            Faction faction,
            ActionType nightAction,
            boolean canTargetSelf,
            boolean canRepeatConsecutiveTarget,
            boolean locksAfterFirstNightAction,
            boolean needsNightConfirmation,
            boolean werewolfChatAccess,
            int poolPriority,
            String instruction,
            String description,
            Supplier<Role> factory
    ) {
        if (roleType == null || factory == null) {
            throw new IllegalArgumentException("RoleType dan factory tidak boleh null.");
        }
        this.roleType = roleType;
        this.displayName = displayName == null ? roleType.name() : displayName;
        this.faction = faction;
        this.nightAction = nightAction == null ? ActionType.NONE : nightAction;
        this.canTargetSelf = canTargetSelf;
        this.canRepeatConsecutiveTarget = canRepeatConsecutiveTarget;
        this.locksAfterFirstNightAction = locksAfterFirstNightAction;
        this.needsNightConfirmation = needsNightConfirmation;
        this.werewolfChatAccess = werewolfChatAccess;
        this.poolPriority = poolPriority;
        this.instruction = instruction == null ? "" : instruction;
        this.description = description == null ? "" : description;
        this.factory = factory;
    }

    public Role createRole() {
        return factory.get();
    }

    public RoleType getRoleType() {
        return roleType;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Faction getFaction() {
        return faction;
    }

    public ActionType getNightAction() {
        return nightAction;
    }

    public boolean canTargetSelf() {
        return canTargetSelf;
    }

    public boolean canRepeatConsecutiveTarget() {
        return canRepeatConsecutiveTarget;
    }

    public boolean locksAfterFirstNightAction() {
        return locksAfterFirstNightAction;
    }

    public boolean needsNightConfirmation() {
        return needsNightConfirmation;
    }

    public boolean hasWerewolfChatAccess() {
        return werewolfChatAccess;
    }

    public int getPoolPriority() {
        return poolPriority;
    }

    public String getInstruction() {
        return instruction;
    }

    public String getDescription() {
        return description;
    }
}
