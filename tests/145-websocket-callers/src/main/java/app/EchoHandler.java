package app;
import jakarta.websocket.MessageHandler;
public class EchoHandler implements MessageHandler.Whole<String> {
    private final EchoEndpoint owner;
    EchoHandler(EchoEndpoint owner) { this.owner = owner; }
    public void onMessage(String text) { owner.seen(text); }
}
