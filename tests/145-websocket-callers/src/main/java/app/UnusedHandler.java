package app;
import jakarta.websocket.MessageHandler;
// Never registered: the container never calls it.
public class UnusedHandler implements MessageHandler.Whole<String> {
    public void onMessage(String text) { Sink.text(text); }
}
