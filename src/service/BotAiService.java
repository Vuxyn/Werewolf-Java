package service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import model.ChatMessage;
import model.GameState;
import model.NightAction;
import model.Player;
import model.VoteRecord;
import model.enums.ActionType;
import model.enums.ChatChannel;
import model.enums.Faction;
import model.enums.GamePhase;
import model.enums.RoleType;
import model.enums.VoteType;
import model.roles.Role;

public class BotAiService {

    private static final String[] BOT_NAMES = {
        "[Bot] Arka",
        "[Bot] Bima",
        "[Bot] Citra",
        "[Bot] Damar",
        "[Bot] Elang",
        "[Bot] Fajar",
        "[Bot] Gema",
        "[Bot] Hira",
        "[Bot] Intan",
        "[Bot] Jaka",
        "[Bot] Kirana",
        "[Bot] Lintang"
    };

    private static final String[] DISCUSSION_LINES = {
        "Aku masih mengamati gerak-gerik semua warga.",
        "Jangan terburu-buru, mari kita lihat pola suara kemarin.",
        "Ada yang terlalu diam sejak fajar tadi.",
        "Menurutku kita harus fokus mencari jejak Serigala.",
        "Siapa yang paling mencurigakan menurut kalian?"
    };

    private final ScheduledExecutorService scheduler;
    private final Random random = new Random();
    private final AtomicInteger botRequestSequence = new AtomicInteger(100_000);
    private final Map<Integer, Integer> lastGuardianTargetByBot = new ConcurrentHashMap<>();
    private final boolean synchronousMode;

    public interface BotEventHook {
        void onBotChat(ChatMessage message);
        void onBotVoteUpdated();
    }

    public BotAiService() {
        this(false);
    }

    public BotAiService(boolean synchronousMode) {
        this.synchronousMode = synchronousMode;
        this.scheduler = synchronousMode
            ? null
            : Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "werewolf-bot-ai");
                t.setDaemon(true);
                return t;
            });
    }

    public static String nextBotName(int botIndex) {
        int safe = Math.max(0, botIndex);
        if (safe < BOT_NAMES.length) {
            return BOT_NAMES[safe];
        }
        return "[Bot] Warga-" + (safe + 1);
    }

    public void onPhaseStarted(
            GameEngine engine,
            ChatService chatService,
            GamePhase phase,
            int roundNumber,
            int phaseId,
            BotEventHook hook
    ) {
        if (engine == null || phase == null) {
            return;
        }
        GameState state = engine.getState();
        if (state == null || state.isFinished()) {
            return;
        }

        if (phase == GamePhase.NIGHT) {
            scheduleNightActions(engine, roundNumber, phaseId);
        } else if (phase == GamePhase.DAY_DISCUSSION && chatService != null) {
            scheduleDiscussionChat(engine, chatService, phaseId, hook);
        } else if (phase == GamePhase.DAY_VOTING) {
            scheduleDayVotes(engine, phaseId, hook);
        }
    }

    private void scheduleNightActions(GameEngine engine, int roundNumber, int phaseId) {
        GameState state = engine.getState();
        if (state == null) {
            return;
        }
        List<Player> living = state.getLivingPlayers();
        int delayStep = 0;
        for (Player bot : living) {
            if (!bot.isBot() || bot.getRole() == null) {
                continue;
            }
            Role role = bot.getRole();
            ActionType actionType = role.getNightAction();
            if (actionType == null || actionType == ActionType.NONE) {
                continue;
            }
            long delayMs = 900L + (delayStep++ * 350L);
            Runnable task = () -> executeBotNightAction(engine, bot, actionType, roundNumber, phaseId);
            dispatch(task, delayMs);
        }
    }

    private void executeBotNightAction(
            GameEngine engine,
            Player bot,
            ActionType actionType,
            int roundNumber,
            int phaseId
    ) {
        GameState state = engine.getState();
        if (state == null || state.getGamePhase() != GamePhase.NIGHT || state.getPhaseId() != phaseId || !bot.isAlive()) {
            return;
        }
        Player target = chooseNightTarget(state, bot, actionType);
        if (target == null) {
            return;
        }
        NightAction action = new NightAction(
            botRequestSequence.incrementAndGet(),
            bot.getId(),
            target.getId(),
            actionType,
            roundNumber,
            phaseId
        );
        if (engine.submitNightAction(action) && actionType == ActionType.PROTECT) {
            lastGuardianTargetByBot.put(bot.getId(), target.getId());
        }
    }

    private Player chooseNightTarget(GameState state, Player bot, ActionType actionType) {
        List<Player> candidates = new ArrayList<>();
        int lastProtected = lastGuardianTargetByBot.getOrDefault(bot.getId(), -1);
        for (Player candidate : state.getLivingPlayers()) {
            if (candidate.getId() == bot.getId() && !bot.getRole().canTargetSelf()) {
                continue;
            }
            if (actionType == ActionType.KILL
                    && candidate.getRole() != null
                    && candidate.getRole().getRoleType() == RoleType.WEREWOLF) {
                continue;
            }
            if (actionType == ActionType.FRAME
                    && candidate.getRole() != null
                    && candidate.getRole().getFaction() == Faction.VILLAIN) {
                continue;
            }
            if (actionType == ActionType.PROTECT && candidate.getId() == lastProtected) {
                continue;
            }
            candidates.add(candidate);
        }
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    private void scheduleDiscussionChat(
            GameEngine engine,
            ChatService chatService,
            int phaseId,
            BotEventHook hook
    ) {
        GameState state = engine.getState();
        if (state == null) {
            return;
        }
        List<Player> livingBots = new ArrayList<>();
        for (Player player : state.getLivingPlayers()) {
            if (player.isBot()) {
                livingBots.add(player);
            }
        }
        if (livingBots.isEmpty()) {
            return;
        }
        Player speaker = livingBots.get(random.nextInt(livingBots.size()));
        String line = DISCUSSION_LINES[random.nextInt(DISCUSSION_LINES.length)];
        dispatch(() -> {
            GameState latest = engine.getState();
            if (latest == null || latest.getGamePhase() != GamePhase.DAY_DISCUSSION || latest.getPhaseId() != phaseId) {
                return;
            }
            ChatMessage sent = chatService.sendMessage(speaker, ChatChannel.PUBLIC, line, GamePhase.DAY_DISCUSSION);
            if (sent != null && hook != null) {
                hook.onBotChat(sent);
            }
        }, 1800L);
    }

    private void scheduleDayVotes(GameEngine engine, int phaseId, BotEventHook hook) {
        GameState state = engine.getState();
        if (state == null) {
            return;
        }
        int delayStep = 0;
        for (Player bot : state.getLivingPlayers()) {
            if (!bot.isBot()) {
                continue;
            }
            long delayMs = 1000L + (delayStep++ * 400L);
            dispatch(() -> executeBotDayVote(engine, bot, phaseId, hook), delayMs);
        }
    }

    private void executeBotDayVote(GameEngine engine, Player bot, int phaseId, BotEventHook hook) {
        GameState state = engine.getState();
        if (state == null || state.getGamePhase() != GamePhase.DAY_VOTING || state.getPhaseId() != phaseId || !bot.isAlive()) {
            return;
        }
        Player target = chooseDayVoteTarget(state, bot);
        if (target == null) {
            return;
        }
        VoteRecord first = new VoteRecord(bot.getId(), target.getId(), VoteType.DAY_LYNCH);
        boolean ok1 = engine.submitDayVote(first, phaseId, botRequestSequence.incrementAndGet());
        boolean ok2 = engine.submitDayVote(first, phaseId, botRequestSequence.incrementAndGet());
        if ((ok1 || ok2) && hook != null) {
            hook.onBotVoteUpdated();
        }
    }

    private Player chooseDayVoteTarget(GameState state, Player bot) {
        List<Player> preferred = new ArrayList<>();
        List<Player> fallback = new ArrayList<>();
        boolean botIsVillain = bot.getRole() != null && bot.getRole().getFaction() == Faction.VILLAIN;
        for (Player candidate : state.getLivingPlayers()) {
            if (candidate.getId() == bot.getId()) {
                continue;
            }
            fallback.add(candidate);
            boolean candidateIsVillain = candidate.getRole() != null && candidate.getRole().getFaction() == Faction.VILLAIN;
            if (!botIsVillain || !candidateIsVillain) {
                preferred.add(candidate);
            }
        }
        List<Player> pool = preferred.isEmpty() ? fallback : preferred;
        if (pool.isEmpty()) {
            return null;
        }
        return pool.get(random.nextInt(pool.size()));
    }

    private void dispatch(Runnable task, long delayMs) {
        if (synchronousMode || scheduler == null) {
            task.run();
            return;
        }
        if (!scheduler.isShutdown()) {
            scheduler.schedule(task, delayMs, TimeUnit.MILLISECONDS);
        }
    }

    public void shutdown() {
        lastGuardianTargetByBot.clear();
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }
}
