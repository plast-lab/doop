package app;
import jakarta.websocket.Encoder;
public class MsgEncoder implements Encoder.Text<Reply> {
    public String encode(Reply r) { Sink.reply(r); return ""; }
}
