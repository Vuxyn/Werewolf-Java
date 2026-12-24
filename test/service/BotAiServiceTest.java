package service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import model.ChatMessage;
import model.Player;
import model.Room;
import model.enums.GamePhase;
import org.junit.jupiter.api.Test;

class BotAiServiceTest {

    @Test
    void botsExecuteNightActionsDiscussionAndDayVotes() {
        Player host = new Player(1, null, "Host", true);
        Room room = new Room(1, "654321", host);
        for (int i = 2; i <= 6; i++) {
            room.addPlayer(new Player(i, null, BotAiService.nextBotName(i - 2), false, true));
        }

        ChatService chatService = new ChatService();
        GameEngine engine = new GameEngine(null, chatService, null, 30, 30, 30);
        engine.setEarlyAdvanceEnabled(false);
        BotAiService botAi = new BotAiService(true);

        try {
            engine.startMatch(room);
            assertEquals(GamePhase.NIGHT, engine.getState().getGamePhase());

            AtomicInteger chatCount = new AtomicInteger();
            AtomicInteger voteUpdates = new AtomicInteger();
            BotAiService.BotEventHook hook = new BotAiService.BotEventHook() {
                @Override
                public void onBotChat(ChatMessage message) {
                    chatCount.incrementAndGet();
                }

                @Override
                public void onBotVoteUpdated() {
                    voteUpdates.incrementAndGet();
                }
            };

            botAi.onPhaseStarted(engine, chatService, GamePhase.NIGHT, 1, engine.getState().getPhaseId(), hook);
            assertFalse(engine.getState().getNightState().getActions().isEmpty());

            engine.advancePhase();
            if (engine.getState().getGamePhase() == GamePhase.DAY_DISCUSSION) {
                botAi.onPhaseStarted(engine, chatService, GamePhase.DAY_DISCUSSION, 1, engine.getState().getPhaseId(), hook);
                assertTrue(chatCount.get() >= 1);

                engine.advancePhase();
                assertEquals(GamePhase.DAY_VOTING, engine.getState().getGamePhase());
                botAi.onPhaseStarted(engine, chatService, GamePhase.DAY_VOTING, 1, engine.getState().getPhaseId(), hook);
                assertTrue(voteUpdates.get() >= 1);
                assertTrue(engine.getState().getDayVotingState().getLockedCount() >= 1);
            }
        } finally {
            engine.getPhaseTimer().stop();
            botAi.shutdown();
        }
    }
}
