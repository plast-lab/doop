package org.clyze.doop.common;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.parquet.hadoop.metadata.CompressionCodecName;

/**
 * Writes the facts of the front ends as Parquet files, one per predicate
 * file, off the threads that produce them.
 *
 * <p>Encoding a row as Parquet costs more than appending a line to a .facts
 * file. If producers encoded rows themselves, under the lock of the
 * predicate, threads would wait for each other on the busy predicates. So a
 * producer only appends the row to a batch of its predicate; a full batch is
 * queued and encoded by a pool of encoder threads, at most one at a time per
 * predicate (Parquet writers are not thread-safe). The number of queued
 * batches is bounded, so producers wait when encoding falls behind instead
 * of buffering all facts in memory. Row order within a file is the order in
 * which batches are encoded; Souffle relations are sets, so it does not
 * matter.
 */
final class ParquetFactSink {

    private static final int BATCH = 4096;

    private final File dir;
    private final CompressionCodecName codec;
    private final ExecutorService pool;
    private final Semaphore queued;
    private final int threads;
    private final Pred[] preds;
    private volatile Throwable error;

    private final class Pred {
        final PredicateFile file;
        final ConcurrentLinkedQueue<String[][]> queue = new ConcurrentLinkedQueue<>();
        final AtomicBoolean draining = new AtomicBoolean(false);
        String[][] batch = new String[BATCH][];   // guarded by 'this'
        int n = 0;                                 // guarded by 'this'
        ParquetFacts.Writer writer;                // used by one encoder at a time

        Pred(PredicateFile file) { this.file = file; }

        void add(String[] row) throws IOException {
            String[][] full = null;
            synchronized (this) {
                batch[n++] = row;
                if (n == BATCH) {
                    full = batch;
                    batch = new String[BATCH][];
                    n = 0;
                }
            }
            if (full != null)
                submit(full);
        }

        void submit(String[][] rows) throws IOException {
            try {
                queued.acquire();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while writing " + file, ex);
            }
            queue.add(rows);
            if (draining.compareAndSet(false, true))
                pool.execute(this::drain);
        }

        void drain() {
            do {
                String[][] rows;
                while ((rows = queue.poll()) != null) {
                    try {
                        if (error == null)
                            encode(rows);
                    } catch (Throwable t) {
                        if (error == null)
                            error = t;
                    } finally {
                        queued.release();
                    }
                }
                draining.set(false);
            } while (!queue.isEmpty() && draining.compareAndSet(false, true));
        }

        private void encode(String[][] rows) throws IOException {
            if (writer == null) {
                String types = ParquetFacts.schema(file.toString());
                if (types == null)
                    types = "s".repeat(rows[0].length);
                writer = new ParquetFacts.Writer(new File(dir, file + ParquetFacts.EXT), types, codec);
            }
            for (String[] row : rows) {
                if (row == null)
                    break;
                writer.write(row);
            }
        }

        /** Called once all batches are encoded: writes the file's last row group. */
        void close() throws IOException {
            if (writer == null) {
                // Every file the logic reads must exist, so predicates without
                // rows get an empty file (when the logic declares their columns).
                String types = ParquetFacts.schema(file.toString());
                if (types == null)
                    return;
                writer = new ParquetFacts.Writer(new File(dir, file + ParquetFacts.EXT), types, codec);
            }
            writer.close();
            writer = null;
        }
    }

    /**
     * @param dir      the facts directory
     * @param codec    the page compression
     * @param threads  the encoder threads
     */
    ParquetFactSink(File dir, CompressionCodecName codec, int threads) {
        this.dir = dir;
        this.codec = codec;
        this.threads = Math.max(1, threads);
        this.pool = Executors.newFixedThreadPool(this.threads, r -> {
            Thread t = new Thread(r, "parquet-facts");
            t.setDaemon(true);
            return t;
        });
        this.queued = new Semaphore(8 * this.threads);
        PredicateFile[] all = PredicateFile.values();
        this.preds = new Pred[all.length];
        for (PredicateFile p : all)
            preds[p.ordinal()] = new Pred(p);
    }

    void add(PredicateFile file, String[] row) throws IOException {
        if (error != null)
            throw new IOException("Parquet facts: " + error.getMessage(), error);
        preds[file.ordinal()].add(row);
    }

    /** Encodes the remaining rows and closes every file, in parallel. */
    void close() throws IOException {
        try {
            for (Pred p : preds) {
                String[][] rest;
                synchronized (p) {
                    rest = p.n > 0 ? p.batch : null;
                    p.batch = new String[BATCH][];
                    p.n = 0;
                }
                if (rest != null)
                    p.submit(rest);
            }
            // All batches are encoded once every permit is back.
            queued.acquire(8 * threads);
            queued.release(8 * threads);
            if (error != null)
                throw new IOException("Parquet facts: " + error.getMessage(), error);
            List<Callable<Void>> tasks = new ArrayList<>();
            for (Pred p : preds)
                tasks.add(() -> { p.close(); return null; });
            for (Future<Void> f : pool.invokeAll(tasks))
                f.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while closing Parquet facts", ex);
        } catch (ExecutionException ex) {
            Throwable c = ex.getCause();
            throw c instanceof IOException ? (IOException) c : new IOException(c);
        } finally {
            pool.shutdownNow();
            try {
                pool.awaitTermination(1, TimeUnit.MINUTES);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
