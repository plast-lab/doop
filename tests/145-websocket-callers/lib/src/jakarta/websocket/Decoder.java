package jakarta.websocket;
public interface Decoder {
    interface Text<T> extends Decoder { T decode(String s); boolean willDecode(String s); }
}
