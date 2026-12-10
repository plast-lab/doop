package app;
import jakarta.websocket.Decoder;
public class MsgDecoder implements Decoder.Text<Msg> {
    public Msg decode(String s) { return new Msg(); }
    public boolean willDecode(String s) { return true; }
}
