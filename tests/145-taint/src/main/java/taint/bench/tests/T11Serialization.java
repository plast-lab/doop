package taint.bench.tests;

import taint.bench.*;
import java.io.*;

/** The dedicated serialization rules in rules.dl. */
public class T11Serialization {

    /** Writing an object with a tainted non-transient field taints the stream variable. */
    public static void serialize_stream_leak() throws Exception {
        Box b = new Box();
        b.v = Src.str();
        ObjectOutputStream oos = new ObjectOutputStream(new ByteArrayOutputStream());
        oos.writeObject(b);
        Sink.sinkObj(oos);
    }

    public static void serialize_transient_safe() throws Exception {
        Box b = new Box();
        b.t = Src.str();
        ObjectOutputStream oos = new ObjectOutputStream(new ByteArrayOutputStream());
        oos.writeObject(b);
        Sink.sinkObj(oos);
    }

    /** readObject() on a tainted stream taints the result; its non-transient fields are tainted too. */
    public static void deserialize_field_leak() throws Exception {
        ObjectInputStream ois = Src.ois();
        Box b = (Box) ois.readObject();
        Sink.sink(b.v);
    }

    /** The serialization rule skips transient fields, but the generic deep-taint rule taints every field loaded off the tainted Box. */
    public static void deserialize_transient_fp() throws Exception {
        ObjectInputStream ois = Src.ois();
        Box b = (Box) ois.readObject();
        Sink.sink(b.t);
    }

    public static void deserialize_object_leak() throws Exception {
        ObjectInputStream ois = Src.ois();
        Sink.sinkObj(ois.readObject());
    }

    public static void run() throws Exception {
        serialize_stream_leak(); serialize_transient_safe(); deserialize_field_leak();
        deserialize_transient_fp(); deserialize_object_leak();
    }
}
