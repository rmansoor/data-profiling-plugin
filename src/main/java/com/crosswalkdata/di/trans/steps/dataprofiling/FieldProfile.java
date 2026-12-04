package com.crosswalkdata.di.trans.steps.dataprofiling;

import org.pentaho.di.core.exception.KettleValueException;
import org.pentaho.di.core.row.ValueMetaInterface;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Streaming profile of one field. Memory is bounded: exact distinct values up to a limit (then a HyperLogLog
 * estimate), and value/pattern frequency maps up to a tracking limit (then approximate).
 */
public final class FieldProfile {

  private final ValueMetaInterface meta;
  private final int exactDistinctLimit;
  private final int trackLimit;
  private final boolean patterns;

  private long rows;
  private long nulls;
  private Object min;
  private Object max;
  // Welford's online mean/variance, numeric fields only
  private long numericCount;
  private double mean;
  private double m2;
  // String lengths
  private long lengthCount;
  private long lengthTotal;
  private long minLength = Long.MAX_VALUE;
  private long maxLength = Long.MIN_VALUE;

  private Set<String> exact = new HashSet<>();
  private final HyperLogLog estimator = new HyperLogLog();
  private final Map<String, Long> values = new HashMap<>();
  private final Map<String, Long> patternCounts = new HashMap<>();
  private boolean valuesApproximate;

  public FieldProfile( ValueMetaInterface meta, int exactDistinctLimit, int trackLimit, boolean patterns ) {
    this.meta = meta;
    this.exactDistinctLimit = exactDistinctLimit;
    this.trackLimit = trackLimit;
    this.patterns = patterns;
  }

  public void add( Object value ) throws KettleValueException {
    rows++;
    if ( value == null || meta.isNull( value ) ) {
      nulls++;
      return;
    }
    if ( min == null || meta.compare( value, min ) < 0 ) {
      min = value;
    }
    if ( max == null || meta.compare( value, max ) > 0 ) {
      max = value;
    }
    if ( meta.isNumeric() ) {
      double x = meta.getNumber( value );
      numericCount++;
      double delta = x - mean;
      mean += delta / numericCount;
      m2 += delta * ( x - mean );
    }
    String text = meta.getString( value );
    if ( meta.isString() ) {
      long length = text.codePointCount( 0, text.length() );
      lengthCount++;
      lengthTotal += length;
      minLength = Math.min( minLength, length );
      maxLength = Math.max( maxLength, length );
      if ( patterns ) {
        count( patternCounts, pattern( text ) );
      }
    }
    estimator.add( text );
    if ( exact != null ) {
      exact.add( text );
      if ( exact.size() > exactDistinctLimit ) {
        exact = null; // switch to the estimate
      }
    }
    count( values, text );
  }

  private void count( Map<String, Long> map, String key ) {
    Long current = map.get( key );
    if ( current != null ) {
      map.put( key, current + 1 );
    } else if ( map.size() < trackLimit ) {
      map.put( key, 1L );
    } else {
      valuesApproximate = true;
    }
  }

  /** A=upper-case letter, a=lower-case letter, 9=digit; other characters kept; long values cut at 40. */
  static String pattern( String text ) {
    StringBuilder out = new StringBuilder( Math.min( text.length(), 41 ) );
    for ( int i = 0; i < text.length() && out.length() < 40; i++ ) {
      char c = text.charAt( i );
      out.append( Character.isUpperCase( c ) ? 'A' : Character.isLowerCase( c ) ? 'a'
        : Character.isDigit( c ) ? '9' : c );
    }
    if ( text.length() > 40 ) {
      out.append( '…' );
    }
    return out.toString();
  }

  public String getFieldName() {
    return meta.getName();
  }

  public String getTypeDesc() {
    return meta.getTypeDesc();
  }

  public long getRows() {
    return rows;
  }

  public long getNulls() {
    return nulls;
  }

  public Double getNullPercent() {
    return rows == 0 ? null : 100.0 * nulls / rows;
  }

  public long getDistinct() {
    return exact != null ? exact.size() : estimator.estimate();
  }

  public boolean isDistinctEstimated() {
    return exact == null;
  }

  public String getMin() throws KettleValueException {
    return min == null ? null : meta.getString( min );
  }

  public String getMax() throws KettleValueException {
    return max == null ? null : meta.getString( max );
  }

  public Double getMean() {
    return numericCount == 0 ? null : mean;
  }

  /** Sample standard deviation. */
  public Double getStdDev() {
    return numericCount < 2 ? null : Math.sqrt( m2 / ( numericCount - 1 ) );
  }

  public Long getMinLength() {
    return lengthCount == 0 ? null : minLength;
  }

  public Long getMaxLength() {
    return lengthCount == 0 ? null : maxLength;
  }

  public Double getAvgLength() {
    return lengthCount == 0 ? null : (double) lengthTotal / lengthCount;
  }

  public String getTopValues( int n ) {
    return top( values, n );
  }

  public String getTopPatterns( int n ) {
    return patterns && meta.isString() ? top( patternCounts, n ) : null;
  }

  public boolean isFrequenciesApproximate() {
    return valuesApproximate;
  }

  /** "value (count); value (count)" by descending count, ties by value. */
  private static String top( Map<String, Long> map, int n ) {
    if ( map.isEmpty() || n <= 0 ) {
      return null;
    }
    List<Map.Entry<String, Long>> entries = new ArrayList<>( map.entrySet() );
    entries.sort( ( a, b ) -> {
      int byCount = Long.compare( b.getValue(), a.getValue() );
      return byCount != 0 ? byCount : a.getKey().compareTo( b.getKey() );
    } );
    StringBuilder out = new StringBuilder();
    for ( int i = 0; i < Math.min( n, entries.size() ); i++ ) {
      if ( i > 0 ) {
        out.append( "; " );
      }
      out.append( entries.get( i ).getKey() ).append( " (" ).append( entries.get( i ).getValue() ).append( ')' );
    }
    return out.toString();
  }
}
