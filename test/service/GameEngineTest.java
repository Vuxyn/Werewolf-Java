package service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import model.GameState;
import model.NightAction;
import model.Player;
import model.Room;
import model.RoomSettings;
import model.VoteRecord;
import model.enums.ActionType;
import model.enums.GamePhase;
import model.enums.MatchOutcome;
import model.enums.RoleType;
import model.enums.VoteType;
import model.roles.FramerRole;
import model.roles.GuardianRole;
import model.roles.HunterRole;
import model.roles.SeerRole;
import model.roles.VillagerRole;
import model.roles.WerewolfRole;
import org.junit.jupiter.api.Test;

class GameEngineTest {

    private static Room createRoomWithPlayers(int count) {
        Player host = new Player(1, null, "Host", true);
        Room room = new Room(1, "123456", host);
        for (int i = 2; i <= count; i++) {
            room.addPlayer(new Player(i, null, "Player" + i, false));
        }
        return room;
    }

    private static GameEngine createFixedRoleEngine(ArrayList<Player> players) {
        GameState state = new GameState(1, GamePhase.NIGHT, 1, 1, MatchOutcome.ONGOING, players);
        GameEngine engine = new GameEngine(state, new ChatService(), null, 30, 30, 30);
        engine.setEarlyAdvanceEnabled(false);
        return engine;
    }

    @Test
    void startMatchAssignsRolesAndEntersNight() {
        Room room = createRoomWithPlayers(6);
        GameEngine engine = new GameEngine(null, new ChatService(), null, 30, 30, 30);
        engine.startMatch(room);
        try {
            assertNotNull(engine.getState());
            assertEquals(GamePhase.NIGHT, engine.getState().getGamePhase());
            assertEquals(1, engine.getState().getRoundNumber());
            for (Player player : engine.getState().getPlayers()) {
                assertNotNull(player.getRole());
            }
        } finally {
            engine.getPhaseTimer().stop();
        }
    }

    @Test
    void guardianProtectsTargetAndCannotRepeatConsecutiveNight() {
        ArrayList<Player> players = new ArrayList<>();
        Player wolf = new Player(1, null, "Wolf", true);
        wolf.setRole(new WerewolfRole());
        Player guardian = new Player(2, null, "Guard", false);
        guardian.setRole(new GuardianRole());
        Player villager = new Player(3, null, "Villager", false);
        villager.setRole(new VillagerRole());
        players.add(wolf);
        players.add(guardian);
        players.add(villager);

        GameEngine engine = createFixedRoleEngine(players);

        assertTrue(engine.submitNightAction(new NightAction(1, 1, 3, ActionType.KILL, 1, 1)));
        assertTrue(engine.submitNightAction(new NightAction(2, 2, 3, ActionType.PROTECT, 1, 1)));
        engine.resolveNight();

        assertTrue(villager.isAlive(), "Villager harus selamat karena dilindungi Guardian.");

        // Malam berikutnya Guardian tidak boleh melindungi target yang sama (id 3).
        engine.getState().setRoundNumber(2);
        engine.getState().getNightState().resetForNextNight();
        engine.getState().changePhase(GamePhase.NIGHT);
        int phaseId = engine.getState().getPhaseId();

        assertFalse(engine.submitNightAction(new NightAction(3, 2, 3, ActionType.PROTECT, 2, phaseId)));
        assertTrue(engine.submitNightAction(new NightAction(4, 2, 2, ActionType.PROTECT, 2, phaseId)));
    }

    @Test
    void framerDeceivesSeerInspection() {
        ArrayList<Player> players = new ArrayList<>();
        Player seer = new Player(1, null, "Seer", true);
        seer.setRole(new SeerRole());
        Player framer = new Player(2, null, "Framer", false);
        framer.setRole(new FramerRole());
        Player villager = new Player(3, null, "Villager", false);
        villager.setRole(new VillagerRole());
        players.add(seer);
        players.add(framer);
        players.add(villager);

        GameEngine engine = createFixedRoleEngine(players);
        assertTrue(engine.submitNightAction(new NightAction(1, 2, 3, ActionType.FRAME, 1, 1)));
        assertEquals(RoleType.WEREWOLF, engine.resolveSeerInspectionRole(1, 3));
        assertTrue(engine.resolveSeerInspection(1, 3));
    }

    @Test
    void hunterEliminationTriggersMarkedTarget() {
        ArrayList<Player> players = new ArrayList<>();
        Player wolf = new Player(1, null, "Wolf", true);
        wolf.setRole(new WerewolfRole());
        Player hunter = new Player(2, null, "Hunter", false);
        hunter.setRole(new HunterRole());
        Player villager1 = new Player(3, null, "V1", false);
        villager1.setRole(new VillagerRole());
        Player villager2 = new Player(4, null, "V2", false);
        villager2.setRole(new VillagerRole());
        players.add(wolf);
        players.add(hunter);
        players.add(villager1);
        players.add(villager2);

        GameEngine engine = createFixedRoleEngine(players);
        assertTrue(engine.submitNightAction(new NightAction(1, 2, 1, ActionType.MARK, 1, 1)));
        assertTrue(engine.submitNightAction(new NightAction(2, 1, 2, ActionType.KILL, 1, 1)));
        engine.resolveNight();

        assertFalse(hunter.isAlive());
        assertFalse(wolf.isAlive(), "Target yang ditandai Hunter harus ikut gugur.");
        assertEquals(MatchOutcome.HERO_WIN, engine.checkWinCondition());
    }

    @Test
    void earlyPhaseAdvanceMovesToDayDiscussionWhenAllNightActorsSubmit() {
        ArrayList<Player> players = new ArrayList<>();
        Player wolf = new Player(1, null, "Wolf", true);
        wolf.setRole(new WerewolfRole());
        Player seer = new Player(2, null, "Seer", false);
        seer.setRole(new SeerRole());
        Player v1 = new Player(3, null, "V1", false);
        v1.setRole(new VillagerRole());
        Player v2 = new Player(4, null, "V2", false);
        v2.setRole(new VillagerRole());
        players.add(wolf);
        players.add(seer);
        players.add(v1);
        players.add(v2);

        GameState state = new GameState(1, GamePhase.NIGHT, 1, 1, MatchOutcome.ONGOING, players);
        GameEngine engine = new GameEngine(state, new ChatService(), null, 45, 60, 30);
        engine.setEarlyAdvanceEnabled(true);
        engine.setEarlyAdvanceDelayMs(0L);

        try {
            assertTrue(engine.submitNightAction(new NightAction(1, 1, 3, ActionType.KILL, 1, 1)));
            assertEquals(GamePhase.NIGHT, engine.getState().getGamePhase());

            assertTrue(engine.submitNightAction(new NightAction(2, 2, 1, ActionType.INSPECT, 1, 1)));
            assertEquals(GamePhase.DAY_DISCUSSION, engine.getState().getGamePhase());
            assertFalse(v1.isAlive());
        } finally {
            engine.getPhaseTimer().stop();
        }
    }

    @Test
    void dayVotingRequiresMajorityAndEarlyAdvancesWhenAllLocked() {
        ArrayList<Player> players = new ArrayList<>();
        Player wolf = new Player(1, null, "Wolf", true);
        wolf.setRole(new WerewolfRole());
        Player v1 = new Player(2, null, "V1", false);
        v1.setRole(new VillagerRole());
        Player v2 = new Player(3, null, "V2", false);
        v2.setRole(new VillagerRole());
        players.add(wolf);
        players.add(v1);
        players.add(v2);

        GameState state = new GameState(1, GamePhase.DAY_VOTING, 3, 1, MatchOutcome.ONGOING, players);
        GameEngine engine = new GameEngine(state, new ChatService(), null, 30, 30, 30);
        engine.setEarlyAdvanceEnabled(true);
        engine.setEarlyAdvanceDelayMs(0L);

        try {
            assertTrue(engine.submitDayVote(new VoteRecord(2, 1, VoteType.DAY_LYNCH), 3, 1));
            assertTrue(engine.submitDayVote(new VoteRecord(2, 1, VoteType.DAY_LYNCH), 3, 2));
            assertTrue(engine.submitDayVote(new VoteRecord(3, 1, VoteType.DAY_LYNCH), 3, 3));
            assertTrue(engine.submitDayVote(new VoteRecord(3, 1, VoteType.DAY_LYNCH), 3, 4));
            assertTrue(engine.submitDayVote(new VoteRecord(1, 2, VoteType.DAY_LYNCH), 3, 5));
            assertTrue(engine.submitDayVote(new VoteRecord(1, 2, VoteType.DAY_LYNCH), 3, 6));

            assertFalse(wolf.isAlive());
            assertEquals(MatchOutcome.HERO_WIN, engine.getState().getOutcome());
            assertEquals(GamePhase.FINISHED, engine.getState().getGamePhase());
        } finally {
            engine.getPhaseTimer().stop();
        }
    }

    @Test
    void roomSettingsClampAndApplyProperly() {
        RoomSettings settings = new RoomSettings(5, 500, 10, 20, false);
        assertEquals(RoomSettings.MIN_PHASE_SECONDS, settings.getNightDurationSeconds());
        assertEquals(RoomSettings.MAX_DISCUSSION_SECONDS, settings.getDiscussionDurationSeconds());
        assertEquals(RoomSettings.MIN_PHASE_SECONDS, settings.getVotingDurationSeconds());
        assertEquals(Room.MAX_PLAYERS, settings.getMaxPlayers());
        assertFalse(settings.isEarlyAdvanceEnabled());
    }
}
