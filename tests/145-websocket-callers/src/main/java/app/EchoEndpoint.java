package app;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;
// Registers an EchoHandler, which keeps this endpoint: the container calls the handler.
public class EchoEndpoint extends Endpoint {
    public void onOpen(Session session, EndpointConfig config) { session.addMessageHandler(new EchoHandler(this)); }
    void seen(String text) { Sink.text(text); }
}
