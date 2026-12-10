package jakarta.websocket;
public interface Session {
    void addMessageHandler(MessageHandler handler);
    <T> void addMessageHandler(Class<T> type, MessageHandler.Whole<T> handler);
    RemoteEndpoint.Basic getBasicRemote();
}
