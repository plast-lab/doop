package app;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;
// The container decodes each text message with MsgDecoder and passes the Msg to onMessage;
// the Reply sent in onOpen goes through MsgEncoder.
@ServerEndpoint(value = "/chat", decoders = MsgDecoder.class, encoders = MsgEncoder.class)
public class ChatEndpoint {
    @OnOpen public void open(Session session) { session.getBasicRemote().sendObject(new Reply()); }
    @OnMessage public void onMessage(Msg m, Session session) { Sink.message(m); }
}
