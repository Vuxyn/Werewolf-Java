package network;

import model.Room;
import service.BotAiService;
import service.ChatService;
import service.GameEngine;

final class RoomRuntime {

    private final Room room;
    private final GameEngine gameEngine;
    private final ChatService chatService;
    private final ServerGameBroadcaster broadcaster;
    private final BotAiService botAiService;

    RoomRuntime(
            Room room,
            GameEngine gameEngine,
            ChatService chatService,
            ServerGameBroadcaster broadcaster,
            BotAiService botAiService
    ) {
        this.room = room;
        this.gameEngine = gameEngine;
        this.chatService = chatService;
        this.broadcaster = broadcaster;
        this.botAiService = botAiService;
        this.gameEngine.setEventListener(broadcaster);
    }

    Room getRoom() {
        return room;
    }

    GameEngine getGameEngine() {
        return gameEngine;
    }

    ChatService getChatService() {
        return chatService;
    }

    ServerGameBroadcaster getBroadcaster() {
        return broadcaster;
    }

    BotAiService getBotAiService() {
        return botAiService;
    }

    void stop() {
        gameEngine.getPhaseTimer().stop();
        botAiService.shutdown();
    }
}
