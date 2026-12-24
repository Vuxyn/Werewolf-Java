package service;

import dao.contracts.MatchDao;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.DayVotingState;
import model.DeathEvent;
import model.GameState;
import model.MatchResult;
import model.NightAction;
import model.NightState;
import model.Player;
import model.Room;
import model.RoomSettings;
import model.VoteRecord;
import model.contracts.DeathTriggerable;
import model.contracts.Inspectable;
import model.contracts.NightActionable;
import model.enums.ActionType;
import model.enums.DeathCause;
import model.enums.Faction;
import model.enums.GamePhase;
import model.enums.MatchOutcome;
import model.enums.RoleType;
import model.roles.Role;
import model.roles.RoleRegistry;
import util.AppLogger;

public class GameEngine {
    private static final Logger LOGGER = AppLogger.getLogger(GameEngine.class);
    private static final long DEFAULT_EARLY_ADVANCE_DELAY_MS = 250L;

    private volatile GameState state;
    private PhaseTimer phaseTimer;
    private ChatService chatService;
    private MatchDao matchDao;
    private volatile GameEventListener eventListener;
    private Random random;
    private ArrayList<DeathEvent> eliminationQueue;
    private ArrayList<String> processedRequestIds;
    private int nightDurationSeconds;
    private int discussionDurationSeconds;
    private int votingDurationSeconds;
    private boolean earlyAdvanceEnabled;
    private long earlyAdvanceDelayMs;
    private int livingCountAtRoundStart;
    private int nextMatchId;
    private LocalDateTime matchStartedAt;

    public GameEngine() {
        this(null, null, null, 45, 60, 30);
    }

    public GameEngine(GameState state, ChatService chatService, MatchDao matchDao) {
        this(state, chatService, matchDao, 45, 60, 30);
    }

    public GameEngine(
            GameState state,
            ChatService chatService,
            MatchDao matchDao,
            int nightDurationSeconds,
            int discussionDurationSeconds,
            int votingDurationSeconds
    ) {
        this.state = state;
        this.phaseTimer = new PhaseTimer();
        this.chatService = chatService;
        this.matchDao = matchDao;
        this.eventListener = null;
        this.random = new Random();
        this.eliminationQueue = new ArrayList<>();
        this.processedRequestIds = new ArrayList<>();
        this.nightDurationSeconds = nightDurationSeconds;
        this.discussionDurationSeconds = discussionDurationSeconds;
        this.votingDurationSeconds = votingDurationSeconds;
        this.earlyAdvanceEnabled = RoomSettings.DEFAULT_EARLY_ADVANCE;
        this.earlyAdvanceDelayMs = DEFAULT_EARLY_ADVANCE_DELAY_MS;
        this.livingCountAtRoundStart = 0;
        this.nextMatchId = 0;
        this.matchStartedAt = null;
    }

    public synchronized void applySettings(RoomSettings settings) {
        if (settings == null) {
            return;
        }
        this.nightDurationSeconds = settings.getNightDurationSeconds();
        this.discussionDurationSeconds = settings.getDiscussionDurationSeconds();
        this.votingDurationSeconds = settings.getVotingDurationSeconds();
        this.earlyAdvanceEnabled = settings.isEarlyAdvanceEnabled();
    }

    public synchronized void setEarlyAdvanceEnabled(boolean enabled) {
        this.earlyAdvanceEnabled = enabled;
    }

    public synchronized boolean isEarlyAdvanceEnabled() {
        return earlyAdvanceEnabled;
    }

    public synchronized void setEarlyAdvanceDelayMs(long delayMs) {
        this.earlyAdvanceDelayMs = Math.max(0L, delayMs);
    }

    public synchronized void startMatch(Room room) {
        if (room == null || room.getPlayerCount() < Room.MIN_PLAYERS) {
            return;
        }
        if (state != null && !state.isFinished()) {
            return;
        }
        applySettings(room.getSettings());
        phaseTimer.stop();
        eliminationQueue.clear();
        processedRequestIds.clear();
        this.matchStartedAt = LocalDateTime.now();

        ArrayList<Player> roomPlayers = room.getPlayers();
        for (Player player : roomPlayers) {
            player.resetForNewMatch();
        }

        state = new GameState(++nextMatchId, GamePhase.LOBBY, 0, 0, MatchOutcome.ONGOING, roomPlayers);
        assignRandomRoles();
        notifyRolesAssigned();
        advancePhase();
    }

    public synchronized void assignRandomRoles() {
        if (state == null) {
            return;
        }

        ArrayList<Player> players = state.getPlayers();
        int playerCount = players.size();
        if (playerCount == 0) {
            return;
        }

        ArrayList<Role> rolePool = RoleRegistry.buildRolePool(playerCount);

        for (int i = rolePool.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Role temp = rolePool.get(i);
            rolePool.set(i, rolePool.get(j));
            rolePool.set(j, temp);
        }

        for (int i = 0; i < playerCount; i++) {
            players.get(i).setRole(rolePool.get(i));
        }
    }

    public synchronized boolean submitNightAction(NightAction action) {
        if (state == null || action == null) {
            return false;
        }
        if (state.getGamePhase() != GamePhase.NIGHT) {
            return false;
        }
        if (!action.belongsToPhase(state.getPhaseId())) {
            return false;
        }
        if (action.getRoundNumber() != state.getRoundNumber()) {
            return false;
        }
        if (isDuplicateRequest(action.getActorId(), action.getRequestId())) {
            return false;
        }

        int actorId = action.getActorId();
        int targetId = action.getTargetId();
        ActionType actionType = action.getActionType();

        Player actor = state.findPlayerById(actorId);
        Player target = state.findPlayerById(targetId);
        if (actor == null || target == null || !actor.isAlive() || !target.isAlive()) {
            return false;
        }

        Role role = actor.getRole();
        if (role == null || role.getNightAction() != actionType || actionType == ActionType.NONE) {
            return false;
        }
        if (actorId == targetId && !role.canTargetSelf()) {
            return false;
        }

        if (!(role instanceof NightActionable)) {
            return false;
        }

        NightState night = state.getNightState();
        NightActionable nightRole = (NightActionable) role;
        if (!nightRole.executeNightAction(night, action, target)) {
            return false;
        }

        night.addAction(action);
        recordRequestId(actorId, action.getRequestId());

        if (earlyAdvanceEnabled && isNightReadyToAdvance()) {
            scheduleEarlyAdvance();
        }
        return true;
    }

    public synchronized boolean submitDayVote(VoteRecord vote) {
        if (state == null) {
            return false;
        }
        return submitDayVote(vote, state.getPhaseId(), 0);
    }

    public synchronized boolean submitDayVote(VoteRecord vote, int phaseId, int requestId) {
        if (state == null || vote == null) {
            return false;
        }
        if (state.getGamePhase() != GamePhase.DAY_VOTING) {
            return false;
        }
        if (phaseId != state.getPhaseId()) {
            return false;
        }
        if (isDuplicateRequest(vote.getVoterId(), requestId)) {
            return false;
        }
        if (vote.getVoterId() == vote.getTargetId()) {
            return false;
        }

        Player voter = state.findPlayerById(vote.getVoterId());
        Player target = state.findPlayerById(vote.getTargetId());
        if (voter == null || target == null || !voter.isAlive() || !target.isAlive()) {
            return false;
        }

        boolean accepted = state.getDayVotingState().castVote(vote.getVoterId(), vote.getTargetId());
        if (accepted) {
            recordRequestId(vote.getVoterId(), requestId);
            if (earlyAdvanceEnabled && isDayVotingReadyToAdvance()) {
                scheduleEarlyAdvance();
            }
        }
        return accepted;
    }

    public synchronized boolean isNightReadyToAdvance() {
        if (state == null || state.getGamePhase() != GamePhase.NIGHT) {
            return false;
        }
        NightState night = state.getNightState();
        Set<Integer> actedIds = new HashSet<>();
        for (NightAction action : night.getActions()) {
            actedIds.add(action.getActorId());
        }
        boolean hasActiveActor = false;
        for (Player player : state.getLivingPlayers()) {
            Role role = player.getRole();
            if (role == null || role.getNightAction() == ActionType.NONE) {
                continue;
            }
            hasActiveActor = true;
            if (!actedIds.contains(player.getId())) {
                return false;
            }
        }
        return hasActiveActor;
    }

    public synchronized boolean isDayVotingReadyToAdvance() {
        if (state == null || state.getGamePhase() != GamePhase.DAY_VOTING) {
            return false;
        }
        int livingCount = state.getLivingPlayers().size();
        return livingCount > 0 && state.getDayVotingState().getLockedCount() >= livingCount;
    }

    private void scheduleEarlyAdvance() {
        if (earlyAdvanceDelayMs == 0L) {
            advancePhase();
        } else {
            phaseTimer.triggerSoon(earlyAdvanceDelayMs, this::advancePhase);
        }
    }

    public synchronized void handlePlayerDisconnect(int playerId) {
        if (state == null || state.isFinished()) {
            return;
        }
        Player player = state.findPlayerById(playerId);
        if (player == null || !player.isAlive()) {
            return;
        }

        eliminationQueue.add(new DeathEvent(playerId, DeathCause.DISCONNECT));
        ArrayList<DeathEvent> resolvedEvents = processEliminations();
        state.getNightState().removeVotesFor(playerId);
        state.getDayVotingState().removeVotesFor(playerId);
        if (!resolvedEvents.isEmpty()) {
            notifyEliminationsResolved(state.getGamePhase(), resolvedEvents);
        }

        MatchOutcome outcome = checkWinCondition();
        if (outcome != MatchOutcome.ONGOING) {
            finishMatch(outcome);
            return;
        }

        if (earlyAdvanceEnabled && (isNightReadyToAdvance() || isDayVotingReadyToAdvance())) {
            scheduleEarlyAdvance();
        }
    }

    public synchronized void resolveNight() {
        if (state == null) {
            return;
        }

        phaseTimer.stop();
        NightState night = state.getNightState();
        if (night.getGuardianTargetId() != -1) {
            night.setProtectionActive(true);
        }

        for (NightAction action : night.getActions()) {
            if (action.getActionType() != ActionType.INSPECT) {
                continue;
            }
            RoleType detectedRole = resolveSeerInspectionRole(action.getActorId(), action.getTargetId());
            Player target = state.findPlayerById(action.getTargetId());
            String targetName = (target == null) ? ("Pemain #" + action.getTargetId()) : target.getDisplayName();
            notifySeerInspection(action.getActorId(), targetName, detectedRole);
        }

        ArrayList<DeathEvent> resolvedEvents = new ArrayList<>();
        int werewolfTargetId = night.resolveWerewolfTarget();
        if (werewolfTargetId != -1) {
            eliminationQueue.add(new DeathEvent(werewolfTargetId, DeathCause.WEREWOLF_ATTACK));
            resolvedEvents = processEliminations();
        }

        night.setProtectionActive(false);

        for (Player player : state.getPlayers()) {
            if (player.getRole() != null) {
                player.getRole().onNightEnd();
            }
        }

        notifyEliminationsResolved(GamePhase.DAWN, resolvedEvents);
    }

    public synchronized void resolveDayVoting() {
        if (state == null) {
            return;
        }

        phaseTimer.stop();
        DayVotingState dayVoting = state.getDayVotingState();
        int livingCount = state.getLivingPlayers().size();
        int validVotes = dayVoting.getValidVoteCount();
        int electedTargetId = dayVoting.resolveVote();

        ArrayList<DeathEvent> resolvedEvents = new ArrayList<>();
        if (electedTargetId != -1) {
            int topVotes = dayVoting.countVotesFor(electedTargetId);
            boolean quorumMet = (2 * validVotes >= livingCount);
            boolean concentrationMet = (2 * topVotes > validVotes);

            if (quorumMet && concentrationMet) {
                eliminationQueue.add(new DeathEvent(electedTargetId, DeathCause.DAY_EXECUTION));
                resolvedEvents = processEliminations();
            }
        }

        int livingCountAtRoundEnd = state.getLivingPlayers().size();
        if (livingCountAtRoundEnd == livingCountAtRoundStart) {
            state.setConsecutiveFullRoundsWithoutDeath(
                state.getConsecutiveFullRoundsWithoutDeath() + 1
            );
        } else {
            state.setConsecutiveFullRoundsWithoutDeath(0);
        }

        notifyEliminationsResolved(GamePhase.DAY_VOTING, resolvedEvents);
    }

    public synchronized ArrayList<DeathEvent> processEliminations() {
        ArrayList<DeathEvent> resolvedEvents = new ArrayList<>();
        if (state == null) {
            return resolvedEvents;
        }

        NightState night = state.getNightState();

        while (!eliminationQueue.isEmpty()) {
            DeathEvent event = eliminationQueue.remove(0);
            Player target = state.findPlayerById(event.getTargetId());

            if (target == null || !target.isAlive()) {
                continue;
            }

            if (event.isBlockable() && night.isProtectionActive() && night.getGuardianTargetId() == event.getTargetId()) {
                event.setBlocked(true);
                resolvedEvents.add(event);
                continue;
            }

            target.eliminate();
            resolvedEvents.add(event);

            if (event.getCause() != DeathCause.DISCONNECT && target.getRole() instanceof DeathTriggerable) {
                DeathTriggerable triggerRole = (DeathTriggerable) target.getRole();
                int triggeredTargetId = triggerRole.onEliminated();
                if (triggeredTargetId != -1) {
                    eliminationQueue.add(new DeathEvent(triggeredTargetId, DeathCause.HUNTER_TRIGGER));
                }
            }
        }

        return resolvedEvents;
    }

    public synchronized MatchOutcome checkWinCondition() {
        if (state == null) {
            return MatchOutcome.ONGOING;
        }

        int livingWerewolves = 0;
        int livingVillains = 0;
        int livingHeroes = 0;

        for (Player player : state.getLivingPlayers()) {
            Role role = player.getRole();
            if (role == null) {
                continue;
            }
            if (role.getRoleType() == RoleType.WEREWOLF) {
                livingWerewolves++;
            }
            if (role.getFaction() == Faction.VILLAIN) {
                livingVillains++;
            } else if (role.getFaction() == Faction.HERO) {
                livingHeroes++;
            }
        }

        if (livingWerewolves == 0) {
            return MatchOutcome.HERO_WIN;
        }
        if (livingVillains >= livingHeroes) {
            return MatchOutcome.VILLAIN_WIN;
        }
        if (state.getConsecutiveFullRoundsWithoutDeath() >= 3) {
            return MatchOutcome.DRAW;
        }
        return MatchOutcome.ONGOING;
    }

    public synchronized void advancePhase() {
        if (state == null || state.isFinished()) {
            return;
        }

        GamePhase current = state.getGamePhase();

        if (current == GamePhase.LOBBY) {
            startNextNight();
        } else if (current == GamePhase.NIGHT) {
            state.changePhase(GamePhase.DAWN);
            notifyPhaseChanged(GamePhase.DAWN, state.getRoundNumber(), state.getPhaseId(), 0);
            resolveNight();

            MatchOutcome outcome = checkWinCondition();
            if (outcome != MatchOutcome.ONGOING) {
                finishMatch(outcome);
                return;
            }

            state.changePhase(GamePhase.DAY_DISCUSSION);
            notifyPhaseChanged(GamePhase.DAY_DISCUSSION, state.getRoundNumber(), state.getPhaseId(), discussionDurationSeconds);
            phaseTimer.start(discussionDurationSeconds, () -> advancePhase());
        } else if (current == GamePhase.DAY_DISCUSSION) {
            state.getDayVotingState().reset();
            processedRequestIds.clear();
            state.changePhase(GamePhase.DAY_VOTING);
            notifyPhaseChanged(GamePhase.DAY_VOTING, state.getRoundNumber(), state.getPhaseId(), votingDurationSeconds);
            phaseTimer.start(votingDurationSeconds, () -> advancePhase());
        } else if (current == GamePhase.DAY_VOTING) {
            resolveDayVoting();

            MatchOutcome outcome = checkWinCondition();
            if (outcome != MatchOutcome.ONGOING) {
                finishMatch(outcome);
                return;
            }

            startNextNight();
        }
    }

    public synchronized boolean resolveSeerInspection(int seerId, int targetId) {
        return resolveSeerInspectionRole(seerId, targetId) == RoleType.WEREWOLF;
    }

    public synchronized RoleType resolveSeerInspectionRole(int seerId, int targetId) {
        if (state == null) {
            return null;
        }

        Player seer = state.findPlayerById(seerId);
        Player target = state.findPlayerById(targetId);
        if (seer == null || !(seer.getRole() instanceof Inspectable)) {
            return null;
        }

        Inspectable inspector = (Inspectable) seer.getRole();
        return inspector.inspectRole(target, state.getNightState().getFramerTargetId());
    }

    public synchronized void finishMatch(MatchOutcome outcome) {
        phaseTimer.stop();
        if (state == null || state.isFinished()) {
            return;
        }
        state.setOutcome(outcome);
        state.changePhase(GamePhase.FINISHED);
        Faction winner = (outcome == MatchOutcome.HERO_WIN)
            ? Faction.HERO
            : (outcome == MatchOutcome.VILLAIN_WIN ? Faction.VILLAIN : null);
        LocalDateTime startedAt = (matchStartedAt != null) ? matchStartedAt : LocalDateTime.now();
        MatchResult result = new MatchResult(
            state.getMatchId(),
            winner,
            outcome,
            startedAt,
            LocalDateTime.now(),
            state.getRoundNumber()
        );
        persistMatchResult(result);
        notifyMatchFinished(result);
    }

    private void persistMatchResult(MatchResult result) {
        if (matchDao == null || state == null) {
            return;
        }
        ArrayList<Integer> accountIds = new ArrayList<>();
        ArrayList<Faction> factions = new ArrayList<>();
        ArrayList<RoleType> roleTypes = new ArrayList<>();

        for (Player player : state.getPlayers()) {
            if (!player.isBot()
                    && player.getAccount() != null
                    && player.getAccount().getId() > 0
                    && player.getRole() != null) {
                accountIds.add(player.getAccount().getId());
                factions.add(player.getRole().getFaction());
                roleTypes.add(player.getRole().getRoleType());
            }
        }

        try {
            if (!accountIds.isEmpty()) {
                matchDao.saveResult(result, accountIds, factions, roleTypes);
            } else {
                matchDao.insert(result);
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Gagal menyimpan hasil pertandingan ke database: " + e.getMessage(), e);
        }
    }

    private void startNextNight() {
        state.setRoundNumber(state.getRoundNumber() + 1);
        state.getNightState().resetForNextNight();
        processedRequestIds.clear();
        for (Player player : state.getPlayers()) {
            if (player.getRole() != null) {
                player.getRole().onNightStart();
            }
        }
        livingCountAtRoundStart = state.getLivingPlayers().size();
        state.changePhase(GamePhase.NIGHT);
        notifyPhaseChanged(GamePhase.NIGHT, state.getRoundNumber(), state.getPhaseId(), nightDurationSeconds);
        phaseTimer.start(nightDurationSeconds, () -> advancePhase());
    }

    private boolean isDuplicateRequest(int playerId, int requestId) {
        if (requestId <= 0) {
            return false;
        }
        return processedRequestIds.contains(playerId + ":" + requestId);
    }

    private void recordRequestId(int playerId, int requestId) {
        if (requestId > 0) {
            processedRequestIds.add(playerId + ":" + requestId);
        }
    }

    private void notifyRolesAssigned() {
        if (eventListener != null && state != null) {
            eventListener.onRolesAssigned(state);
        }
    }

    private void notifyPhaseChanged(GamePhase phase, int roundNumber, int phaseId, int durationSeconds) {
        if (eventListener != null) {
            eventListener.onPhaseChanged(phase, roundNumber, phaseId, durationSeconds);
        }
    }

    private void notifyEliminationsResolved(GamePhase phase, ArrayList<DeathEvent> events) {
        if (eventListener != null) {
            eventListener.onEliminationsResolved(phase, events);
        }
    }

    private void notifySeerInspection(int seerId, String targetName, RoleType detectedRole) {
        if (eventListener != null) {
            eventListener.onSeerInspection(seerId, targetName, detectedRole);
        }
    }

    private void notifyPrivateNotice(int playerId, String message) {
        if (eventListener != null) {
            eventListener.onPrivateNotice(playerId, message);
        }
    }

    private void notifyMatchFinished(MatchResult result) {
        if (eventListener != null) {
            eventListener.onMatchFinished(result);
        }
    }

    public synchronized void setEventListener(GameEventListener eventListener) {
        this.eventListener = eventListener;
    }

    public GameEventListener getEventListener() { return eventListener; }

    public GameState getState() { return state; }

    public PhaseTimer getPhaseTimer() { return phaseTimer; }

    public int getRemainingPhaseSeconds() { return phaseTimer.getRemainingSeconds(); }

    public ChatService getChatService() { return chatService; }

    public MatchDao getMatchDao() { return matchDao; }
}
