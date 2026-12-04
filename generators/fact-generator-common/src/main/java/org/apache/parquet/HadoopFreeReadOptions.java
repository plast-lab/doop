package org.apache.parquet;

import static org.apache.parquet.format.converter.ParquetMetadataConverter.NO_FILTER;

import java.util.HashMap;
import org.apache.parquet.bytes.HeapByteBufferAllocator;
import org.apache.parquet.compression.CompressionCodecFactory;
import org.apache.parquet.conf.PlainParquetConfiguration;
import org.apache.parquet.filter2.compat.FilterCompat;

/**
 * Read options for Doop's Parquet facts that never load Hadoop.
 *
 * <p>ParquetReadOptions.Builder always makes a Hadoop codec factory first
 * (HadoopCodecs.newFactory), which loads Hadoop classes even when a codec
 * factory is set afterwards. Doop does not ship Hadoop, so this class (in
 * Parquet's package, to reach the package-private constructor) builds the
 * options directly with the given codec factory and Parquet's default
 * settings. It is written against parquet-hadoop 1.18.2.
 */
public final class HadoopFreeReadOptions {

    private HadoopFreeReadOptions() {}

    public static ParquetReadOptions create(CompressionCodecFactory codecs) {
        return new ParquetReadOptions(
                false,                       // useSignedStringMinMax
                true,                        // useStatsFilter
                true,                        // useDictionaryFilter
                true,                        // useRecordFilter
                true,                        // useColumnIndexFilter
                false,                       // usePageChecksumVerification
                true,                        // useBloomFilter
                false,                       // useOffHeapDecryptBuffer
                false,                       // useHadoopVectoredIo
                FilterCompat.NOOP,
                NO_FILTER,
                codecs,
                new HeapByteBufferAllocator(),
                8388608,                     // maxAllocationSize
                new HashMap<>(),
                null,                        // fileDecryptionProperties
                null,                        // metricsCallback
                new PlainParquetConfiguration());
    }
}
