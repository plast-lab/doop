package jakarta.websocket;
public interface Encoder {
    interface Text<T> extends Encoder { String encode(T object); }
}
