package jakarta.websocket;
public interface MessageHandler {
    interface Whole<T> extends MessageHandler { void onMessage(T message); }
    interface Partial<T> extends MessageHandler { void onMessage(T partialMessage, boolean last); }
}
