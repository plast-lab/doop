package jakarta.websocket;
public interface RemoteEndpoint {
    interface Basic extends RemoteEndpoint { void sendObject(Object data); }
    interface Async extends RemoteEndpoint { void sendObject(Object data); }
}
