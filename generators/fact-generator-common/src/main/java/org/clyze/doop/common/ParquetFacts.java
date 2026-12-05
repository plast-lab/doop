package org.clyze.doop.common;

import io.airlift.compress.Compressor;
import io.airlift.compress.Decompressor;
import io.airlift.compress.snappy.SnappyCompressor;
import io.airlift.compress.snappy.SnappyDecompressor;
import io.airlift.compress.zstd.ZstdCompressor;
import io.airlift.compress.zstd.ZstdDecompressor;
import java.io.BufferedReader;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import org.apache.hadoop.conf.Configuration;
import org.apache.parquet.HadoopFreeReadOptions;
import org.apache.parquet.ParquetReadOptions;
import org.apache.parquet.bytes.BytesInput;
import org.apache.parquet.column.page.PageReadStore;
import org.apache.parquet.compression.CompressionCodecFactory;
import org.apache.parquet.conf.ParquetConfiguration;
import org.apache.parquet.conf.PlainParquetConfiguration;
import org.apache.parquet.example.data.Group;
import org.apache.parquet.example.data.simple.convert.GroupRecordConverter;
import org.apache.parquet.hadoop.ParquetFileReader;
import org.apache.parquet.hadoop.ParquetFileWriter;
import org.apache.parquet.hadoop.ParquetWriter;
import org.apache.parquet.hadoop.api.WriteSupport;
import org.apache.parquet.hadoop.metadata.CompressionCodecName;
import org.apache.parquet.io.ColumnIOFactory;
import org.apache.parquet.io.LocalInputFile;
import org.apache.parquet.io.LocalOutputFile;
import org.apache.parquet.io.MessageColumnIO;
import org.apache.parquet.io.RecordReader;
import org.apache.parquet.io.api.Binary;
import org.apache.parquet.io.api.RecordConsumer;
import org.apache.parquet.schema.LogicalTypeAnnotation;
import org.apache.parquet.schema.MessageType;
import org.apache.parquet.schema.PrimitiveType;
import org.apache.parquet.schema.PrimitiveType.PrimitiveTypeName;
import org.apache.parquet.schema.Type;
import org.apache.parquet.schema.Types;

/**
 * Facts as Apache Parquet files (--facts-format parquet), for Souffle's
 * IO=parquet: one file R.parquet per facts file R.facts, with the same rows.
 *
 * <p>Column types come from {@link #schema(String)}, the declarations of the
 * logic's input relations (facts-schema.tsv, made by bin/gen-facts-schema.py):
 * a 'number' column is written as INT32 (Souffle's 32-bit domain), an
 * 'unsigned' one as INT32 annotated UINT_32, a 'float' one as FLOAT and a
 * 'symbol' one as a UTF-8 string. Columns are named c0, c1, ...; the logic
 * reads them by position (check_names=false). A file the logic does not read
 * has all its columns written as strings.
 *
 * <p>Parquet files cannot be appended to, but Doop appends to some facts
 * files from several places (the front end, the facts written before and
 * after it). Those places keep writing R.facts; {@link #finishDir} then
 * appends every R.facts to R.parquet (or converts it) and deletes it.
 *
 * <p>Only Parquet's pure-Java core is used (parquet-hadoop without Hadoop):
 * files are written and read through LocalOutputFile/LocalInputFile, and the
 * page codecs (Snappy, Zstd) come from aircompressor, not from Hadoop.
 */
public final class ParquetFacts {

    public static final String FORMAT_CSV = "csv";
    public static final String FORMAT_PARQUET = "parquet";
    public static final String EXT = ".parquet";
    private static final String FACTS_EXT = ".facts";
    private static final String SCHEMA_RESOURCE = "facts-schema.tsv";

    /** Bytes per row group (Souffle reads one row group at a time). */
    private static final int ROW_GROUP_BYTES = 64 * 1024 * 1024;

    private static volatile Map<String, String> schemaTable;

    private ParquetFacts() {}

    /**
     * The column types of a facts file, one letter per column (s, i, u, f),
     * or null if no input relation of the logic reads it.
     *
     * @param name   the file name without extension, e.g. "ActualParam"
     */
    public static String schema(String name) {
        Map<String, String> t = schemaTable;
        if (t == null) {
            synchronized (ParquetFacts.class) {
                if (schemaTable == null)
                    schemaTable = loadSchema();
                t = schemaTable;
            }
        }
        return t.get(name);
    }

    private static Map<String, String> loadSchema() {
        Map<String, String> m = new HashMap<>();
        try (InputStream in = ParquetFacts.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (in == null)
                throw new IllegalStateException("missing resource " + SCHEMA_RESOURCE);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#"))
                    continue;
                int tab = line.indexOf('\t');
                m.put(line.substring(0, tab), line.substring(tab + 1).trim());
            }
        } catch (IOException ex) {
            throw new IllegalStateException("cannot read " + SCHEMA_RESOURCE, ex);
        }
        return Collections.unmodifiableMap(m);
    }

    /**
     * The Parquet codec for a --facts-compression value.
     *
     * @param name  none, snappy or zstd
     */
    public static CompressionCodecName codec(String name) {
        switch (name == null ? "snappy" : name.toLowerCase(Locale.ROOT)) {
            case "none":
            case "uncompressed":
                return CompressionCodecName.UNCOMPRESSED;
            case "snappy":
                return CompressionCodecName.SNAPPY;
            case "zstd":
                return CompressionCodecName.ZSTD;
            default:
                throw new IllegalArgumentException("Unsupported facts compression: " + name + " (none, snappy, zstd)");
        }
    }

    /**
     * Writes rows of one facts file. Values are the strings Doop would write
     * to the .facts file (after the same escaping); number columns are parsed
     * as integers. Not thread-safe.
     */
    public static final class Writer implements Closeable {
        private final File file;
        private final String types;
        private final ParquetWriter<String[]> writer;
        private long rows = 0;

        /**
         * @param file   the .parquet file (overwritten)
         * @param types  the column types (see {@link ParquetFacts#schema})
         * @param codec  the page compression
         */
        public Writer(File file, String types, CompressionCodecName codec) throws IOException {
            this.file = file;
            this.types = types;
            RowWriteSupport ws = new RowWriteSupport(file.getName(), types);
            this.writer = new RowWriterBuilder(new LocalOutputFile(file.toPath()), ws)
                    .withConf(new PlainParquetConfiguration())
                    .withCodecFactory(new AirliftCodecs())
                    .withCompressionCodec(codec)
                    .withWriteMode(ParquetFileWriter.Mode.OVERWRITE)
                    .withRowGroupSize(ROW_GROUP_BYTES)
                    .withDictionaryEncoding(true)
                    .withStatisticsEnabled(false)       // Souffle reads every row
                    .withSizeStatisticsEnabled(false)
                    .withValidation(false)
                    .build();
        }

        public int arity() { return types.length(); }

        /**
         * Writes one row. A row with more columns than the file keeps only the
         * first ones (as Souffle does when it reads such a CSV line); a row
         * with fewer is an error.
         */
        public void write(String[] row) throws IOException {
            if (row.length < types.length())
                throw new IOException(file + ": row " + (rows + 1) + " has " + row.length + " columns, expected " + types.length());
            writer.write(row);
            rows++;
        }

        @Override
        public void close() throws IOException {
            writer.close();
        }
    }

    private static MessageType messageType(String types) {
        Types.MessageTypeBuilder b = Types.buildMessage();
        for (int i = 0; i < types.length(); i++) {
            String col = "c" + i;
            switch (types.charAt(i)) {
                case 's':
                    b.required(PrimitiveTypeName.BINARY).as(LogicalTypeAnnotation.stringType()).named(col);
                    break;
                case 'i':
                    b.required(PrimitiveTypeName.INT32).named(col);
                    break;
                case 'u':
                    b.required(PrimitiveTypeName.INT32).as(LogicalTypeAnnotation.intType(32, false)).named(col);
                    break;
                case 'f':
                    b.required(PrimitiveTypeName.FLOAT).named(col);
                    break;
                default:
                    throw new IllegalArgumentException("bad column type '" + types.charAt(i) + "' in " + types);
            }
        }
        return b.named("facts");
    }

    private static final class RowWriteSupport extends WriteSupport<String[]> {
        private final String fileName;
        private final String types;
        private final MessageType schema;
        private RecordConsumer out;

        RowWriteSupport(String fileName, String types) {
            this.fileName = fileName;
            this.types = types;
            this.schema = messageType(types);
        }

        @Override
        public WriteContext init(Configuration configuration) {
            return new WriteContext(schema, new HashMap<>());
        }

        @Override
        public WriteContext init(ParquetConfiguration configuration) {
            return new WriteContext(schema, new HashMap<>());
        }

        @Override
        public void prepareForWrite(RecordConsumer recordConsumer) {
            this.out = recordConsumer;
        }

        @Override
        public void write(String[] row) {
            out.startMessage();
            for (int i = 0; i < types.length(); i++) {
                String col = "c" + i;
                String v = row[i];
                out.startField(col, i);
                try {
                    switch (types.charAt(i)) {
                        case 's':
                            out.addBinary(Binary.fromString(v));
                            break;
                        case 'i':
                            out.addInteger(Integer.parseInt(v));
                            break;
                        case 'u':
                            out.addInteger(Integer.parseUnsignedInt(v));
                            break;
                        case 'f':
                            out.addFloat(Float.parseFloat(v));
                            break;
                        default:
                            throw new IllegalStateException();
                    }
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException(fileName + ": column " + i + " is a number column but holds '" + v + "'", ex);
                }
                out.endField(col, i);
            }
            out.endMessage();
        }
    }

    private static final class RowWriterBuilder extends ParquetWriter.Builder<String[], RowWriterBuilder> {
        private final RowWriteSupport ws;

        RowWriterBuilder(LocalOutputFile file, RowWriteSupport ws) {
            super(file);
            this.ws = ws;
        }

        @Override
        protected RowWriterBuilder self() { return this; }

        @Override
        protected WriteSupport<String[]> getWriteSupport(Configuration conf) { return ws; }

        @Override
        protected WriteSupport<String[]> getWriteSupport(ParquetConfiguration conf) { return ws; }
    }

    /**
     * Reads every row of a Parquet facts file as strings (numbers in decimal).
     *
     * @param file      the .parquet file
     * @param consumer  called once per row
     */
    public static void forEachRow(File file, Consumer<String[]> consumer) throws IOException {
        forEachRow(file, Integer.MAX_VALUE, consumer);
    }

    /**
     * Reads the first columns of every row of a Parquet facts file; only
     * those columns are read from the file.
     *
     * @param file      the .parquet file
     * @param columns   how many leading columns to read
     * @param consumer  called once per row
     */
    public static void forEachRow(File file, int columns, Consumer<String[]> consumer) throws IOException {
        ParquetReadOptions opts = HadoopFreeReadOptions.create(new AirliftCodecs());
        try (ParquetFileReader reader = ParquetFileReader.open(new LocalInputFile(file.toPath()), opts)) {
            MessageType fileSchema = reader.getFooter().getFileMetaData().getSchema();
            MessageType schema = fileSchema;
            if (columns < fileSchema.getFieldCount()) {
                schema = new MessageType(fileSchema.getName(), fileSchema.getFields().subList(0, columns));
                reader.setRequestedSchema(schema);
            }
            int n = schema.getFieldCount();
            char[] kinds = new char[n];
            for (int i = 0; i < n; i++)
                kinds[i] = kind(schema.getType(i), file);
            MessageColumnIO io = new ColumnIOFactory().getColumnIO(schema, fileSchema, true);
            PageReadStore pages;
            while ((pages = reader.readNextRowGroup()) != null) {
                RecordReader<Group> rr = io.getRecordReader(pages, new GroupRecordConverter(schema));
                for (long r = 0, count = pages.getRowCount(); r < count; r++) {
                    Group g = rr.read();
                    String[] row = new String[n];
                    for (int i = 0; i < n; i++) {
                        switch (kinds[i]) {
                            case 's': row[i] = g.getString(i, 0); break;
                            case 'i': row[i] = Integer.toString(g.getInteger(i, 0)); break;
                            case 'u': row[i] = Integer.toUnsignedString(g.getInteger(i, 0)); break;
                            case 'l': row[i] = Long.toString(g.getLong(i, 0)); break;
                            case 'f': row[i] = Float.toString(g.getFloat(i, 0)); break;
                            case 'd': row[i] = Double.toString(g.getDouble(i, 0)); break;
                            default: throw new IllegalStateException();
                        }
                    }
                    consumer.accept(row);
                }
            }
        }
    }

    private static char kind(Type t, File file) throws IOException {
        if (!t.isPrimitive())
            throw new IOException(file + ": nested column " + t.getName());
        PrimitiveType p = t.asPrimitiveType();
        switch (p.getPrimitiveTypeName()) {
            case BINARY: return 's';
            case INT32:
                LogicalTypeAnnotation a = p.getLogicalTypeAnnotation();
                return (a instanceof LogicalTypeAnnotation.IntLogicalTypeAnnotation
                        && !((LogicalTypeAnnotation.IntLogicalTypeAnnotation) a).isSigned()) ? 'u' : 'i';
            case INT64: return 'l';
            case FLOAT: return 'f';
            case DOUBLE: return 'd';
            default: throw new IOException(file + ": unsupported column type " + p);
        }
    }

    /** The column types of an existing Parquet facts file. */
    private static String fileTypes(File file) throws IOException {
        ParquetReadOptions opts = HadoopFreeReadOptions.create(new AirliftCodecs());
        try (ParquetFileReader reader = ParquetFileReader.open(new LocalInputFile(file.toPath()), opts)) {
            MessageType schema = reader.getFooter().getFileMetaData().getSchema();
            StringBuilder sb = new StringBuilder();
            for (Type t : schema.getFields()) {
                char k = kind(t, file);
                sb.append(k == 'l' ? 'i' : k == 'd' ? 'f' : k);
            }
            return sb.toString();
        }
    }

    /**
     * Reads the rows of facts file NAME of a facts directory: the rows of
     * NAME.parquet, then those of NAME.facts (each file if it exists).
     */
    public static void forEachFact(File dir, String name, Consumer<String[]> consumer) throws IOException {
        forEachFact(dir, name, Integer.MAX_VALUE, consumer);
    }

    /**
     * Like {@link #forEachFact(File, String, Consumer)}, reading only the
     * first columns of the Parquet file (rows from a .facts file are whole).
     */
    public static void forEachFact(File dir, String name, int columns, Consumer<String[]> consumer) throws IOException {
        File pq = new File(dir, name + EXT);
        if (pq.exists())
            forEachRow(pq, columns, consumer);
        File csv = new File(dir, name + FACTS_EXT);
        if (csv.exists())
            forEachCsvRow(csv, consumer);
    }

    /**
     * Reads a tab-separated facts file the way Souffle reads it: one row per
     * line, a trailing carriage return dropped, no unescaping.
     */
    private static void forEachCsvRow(File file, Consumer<String[]> consumer) throws IOException {
        try (BufferedReader r = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null)
                consumer.accept(line.split("\t", -1));
        }
    }

    /**
     * Writes a name rank file (e.g. TypeRank.parquet): every distinct first
     * column of the source facts files, numbered from 0 in string order,
     * as (name, rank) rows. Sources may be .parquet or .facts files.
     *
     * @param dir      the facts directory
     * @param rank     the rank file name, without extension
     * @param sources  the source facts file names, without extension
     * @param codec    the page compression
     */
    public static void writeRank(File dir, String rank, List<String> sources, CompressionCodecName codec) throws IOException {
        writeRank(dir, java.util.Collections.singletonList(dir), rank, sources, codec);
    }

    /**
     * Like {@link #writeRank(File, String, List, CompressionCodecName)}, with
     * the source facts read from several directories (the facts directory and
     * the facts cache entries it uses, see Doop's --facts-cache).
     */
    public static void writeRank(File dir, List<File> sourceDirs, String rank, List<String> sources, CompressionCodecName codec) throws IOException {
        java.util.TreeSet<String> names = new java.util.TreeSet<>();
        for (File sourceDir : sourceDirs)
            for (String src : sources)
                forEachFact(sourceDir, src, 1, row -> names.add(row[0]));
        Files.deleteIfExists(new File(dir, rank + FACTS_EXT).toPath());
        deleteParquet(dir, rank);   // may be a link into the facts cache: never write through it
        String types = schema(rank);
        try (Writer w = new Writer(new File(dir, rank + EXT), types == null ? "si" : types, codec)) {
            int i = 0;
            for (String n : names)
                w.write(new String[] { n, Integer.toString(i++) });
        }
    }

    /** Deletes NAME.parquet of a facts directory, if it exists. */
    public static void deleteParquet(File dir, String name) throws IOException {
        Files.deleteIfExists(new File(dir, name + EXT).toPath());
    }

    /**
     * Completes a Parquet facts directory: every NAME.facts is appended to
     * NAME.parquet (or converted, if there is none) and then deleted. An
     * existing NAME.parquet is replaced by a new file, never written through,
     * since it may be a link into the facts cache.
     *
     * @param dir    the facts directory
     * @param codec  the page compression of the files written
     * @return       the number of facts files converted or appended
     */
    public static int finishDir(File dir, CompressionCodecName codec) throws IOException {
        File[] csvs = dir.listFiles((d, n) -> n.endsWith(FACTS_EXT));
        if (csvs == null)
            throw new IOException("cannot list " + dir);
        int n = 0;
        for (File csv : csvs) {
            String name = csv.getName().substring(0, csv.getName().length() - FACTS_EXT.length());
            File pq = new File(dir, name + EXT);
            if (csv.length() == 0 && pq.exists()) {
                Files.delete(csv.toPath());
                continue;
            }
            String types = schema(name);
            if (types == null && pq.exists())
                types = fileTypes(pq);
            if (types == null)
                types = firstLineTypes(csv);
            if (types == null) {
                // An empty file the logic does not read: no column count to write.
                Files.delete(csv.toPath());
                continue;
            }
            Path tmp = new File(dir, name + EXT + ".tmp").toPath();
            try (Writer w = new Writer(tmp.toFile(), types, codec)) {
                IOException[] err = new IOException[1];
                Consumer<String[]> sink = row -> {
                    if (err[0] != null)
                        return;
                    try {
                        w.write(row);
                    } catch (IOException ex) {
                        err[0] = ex;
                    }
                };
                if (pq.exists())
                    forEachRow(pq, sink);
                forEachCsvRow(csv, sink);
                if (err[0] != null)
                    throw new IOException(csv + ": " + err[0].getMessage(), err[0]);
            } catch (IOException | RuntimeException ex) {
                Files.deleteIfExists(tmp);
                throw ex;
            }
            Files.move(tmp, pq.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            Files.delete(csv.toPath());
            n++;
        }
        return n;
    }

    /** All-symbol column types for the first line of a facts file, null if it is empty. */
    private static String firstLineTypes(File csv) throws IOException {
        try (BufferedReader r = Files.newBufferedReader(csv.toPath(), StandardCharsets.UTF_8)) {
            String line = r.readLine();
            if (line == null)
                return null;
            int cols = line.split("\t", -1).length;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < cols; i++)
                sb.append('s');
            return sb.toString();
        }
    }

    /**
     * Snappy and Zstd page codecs from aircompressor (pure Java), so that
     * Parquet does not load Hadoop's codec classes. A new compressor or
     * decompressor is made per request, so instances are never shared
     * between threads.
     */
    static final class AirliftCodecs implements CompressionCodecFactory {

        @Override
        public BytesInputCompressor getCompressor(CompressionCodecName codecName) {
            switch (codecName) {
                case UNCOMPRESSED: return new Comp(null, codecName);
                case SNAPPY: return new Comp(new SnappyCompressor(), codecName);
                case ZSTD: return new Comp(new ZstdCompressor(), codecName);
                default: throw new UnsupportedOperationException("codec " + codecName);
            }
        }

        @Override
        public BytesInputDecompressor getDecompressor(CompressionCodecName codecName) {
            switch (codecName) {
                case UNCOMPRESSED: return new Decomp(null);
                case SNAPPY: return new Decomp(new SnappyDecompressor());
                case ZSTD: return new Decomp(new ZstdDecompressor());
                default: throw new UnsupportedOperationException("codec " + codecName);
            }
        }

        @Override
        public void release() { }
    }

    private static final class Comp implements CompressionCodecFactory.BytesInputCompressor {
        private final Compressor c;
        private final CompressionCodecName name;

        Comp(Compressor c, CompressionCodecName name) {
            this.c = c;
            this.name = name;
        }

        @Override
        public BytesInput compress(BytesInput bytes) throws IOException {
            if (c == null)
                return bytes;
            byte[] in = bytes.toByteArray();
            byte[] out = new byte[c.maxCompressedLength(in.length)];
            int len = c.compress(in, 0, in.length, out, 0, out.length);
            return BytesInput.from(out, 0, len);
        }

        @Override
        public CompressionCodecName getCodecName() { return name; }

        @Override
        public void release() { }
    }

    private static final class Decomp implements CompressionCodecFactory.BytesInputDecompressor {
        private final Decompressor d;

        Decomp(Decompressor d) { this.d = d; }

        @Override
        public BytesInput decompress(BytesInput bytes, int decompressedSize) throws IOException {
            if (d == null)
                return bytes;
            byte[] in = bytes.toByteArray();
            byte[] out = new byte[decompressedSize];
            int len = d.decompress(in, 0, in.length, out, 0, decompressedSize);
            if (len != decompressedSize)
                throw new IOException("decompressed " + len + " bytes, expected " + decompressedSize);
            return BytesInput.from(out);
        }

        @Override
        public void decompress(ByteBuffer input, int compressedSize, ByteBuffer output, int decompressedSize) throws IOException {
            byte[] in = new byte[compressedSize];
            input.get(in);
            if (d == null) {
                output.put(in);
                return;
            }
            byte[] out = new byte[decompressedSize];
            int len = d.decompress(in, 0, compressedSize, out, 0, decompressedSize);
            if (len != decompressedSize)
                throw new IOException("decompressed " + len + " bytes, expected " + decompressedSize);
            output.put(out);
        }

        @Override
        public void release() { }
    }
}
