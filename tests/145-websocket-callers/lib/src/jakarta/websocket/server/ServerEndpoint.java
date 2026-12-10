package jakarta.websocket.server;
import java.lang.annotation.*;
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME)
public @interface ServerEndpoint {
    String value();
    Class<? extends jakarta.websocket.Decoder>[] decoders() default {};
    Class<? extends jakarta.websocket.Encoder>[] encoders() default {};
}
