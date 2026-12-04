package com.crosswalkdata.di.trans.steps.dataprofiling;

import java.nio.charset.StandardCharsets;

/**
 * Distinct-count estimator (HyperLogLog, 2^14 registers, about 0.8% standard error) used once a field has more
 * distinct values than the exact limit. 16 KB per field, whatever the data size.
 */
final class HyperLogLog {
  private static final int P = 14;
  private static final int M = 1 << P;
  private static final double ALPHA = 0.7213 / ( 1 + 1.079 / M );

  private final byte[] registers = new byte[ M ];

  void add( String value ) {
    long hash = hash64( value );
    int index = (int) ( hash >>> ( 64 - P ) );
    long rest = hash << P;
    int rank = rest == 0 ? 64 - P + 1 : Long.numberOfLeadingZeros( rest ) + 1;
    if ( rank > registers[ index ] ) {
      registers[ index ] = (byte) rank;
    }
  }

  long estimate() {
    double sum = 0;
    int zeros = 0;
    for ( byte r : registers ) {
      sum += 1.0 / ( 1L << r );
      zeros += r == 0 ? 1 : 0;
    }
    double estimate = ALPHA * M * M / sum;
    if ( estimate <= 2.5 * M && zeros > 0 ) {
      estimate = M * Math.log( (double) M / zeros ); // linear counting for small cardinalities
    }
    return Math.round( estimate );
  }

  /** FNV-1a over UTF-8, finished with the SplitMix64 mixer for well-spread bits. */
  static long hash64( String value ) {
    long h = 0xcbf29ce484222325L;
    for ( byte b : value.getBytes( StandardCharsets.UTF_8 ) ) {
      h ^= b & 0xff;
      h *= 0x100000001b3L;
    }
    h ^= h >>> 30;
    h *= 0xbf58476d1ce4e5b9L;
    h ^= h >>> 27;
    h *= 0x94d049bb133111ebL;
    h ^= h >>> 31;
    return h;
  }
}
