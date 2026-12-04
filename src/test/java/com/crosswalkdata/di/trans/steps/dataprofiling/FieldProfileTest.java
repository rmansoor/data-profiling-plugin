package com.crosswalkdata.di.trans.steps.dataprofiling;

import org.junit.BeforeClass;
import org.junit.Test;
import org.pentaho.di.core.KettleClientEnvironment;
import org.pentaho.di.core.row.value.ValueMetaInteger;
import org.pentaho.di.core.row.value.ValueMetaString;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FieldProfileTest {

  @BeforeClass
  public static void initKettle() throws Exception {
    KettleClientEnvironment.init();
  }

  @Test
  public void numericStatisticsAreExact() throws Exception {
    FieldProfile p = new FieldProfile( new ValueMetaInteger( "age" ), 1000, 1000, true );
    for ( Long v : new Long[] { 30L, 40L, null, 50L, 40L } ) {
      p.add( v );
    }
    assertEquals( 5, p.getRows() );
    assertEquals( 1, p.getNulls() );
    assertEquals( 20.0, p.getNullPercent(), 1e-9 );
    assertEquals( 3, p.getDistinct() );
    assertFalse( p.isDistinctEstimated() );
    assertEquals( "30", p.getMin() );
    assertEquals( "50", p.getMax() );
    assertEquals( 40.0, p.getMean(), 1e-9 );
    assertEquals( Math.sqrt( 200.0 / 3 ), p.getStdDev(), 1e-9 ); // sample std dev of 30,40,50,40
    assertEquals( "40 (2); 30 (1); 50 (1)", p.getTopValues( 5 ) );
    assertNull( "patterns are for text fields", p.getTopPatterns( 5 ) );
  }

  @Test
  public void textLengthsAndPatterns() throws Exception {
    FieldProfile p = new FieldProfile( new ValueMetaString( "postcode" ), 1000, 1000, true );
    for ( String v : new String[] { "SW1A 1AA", "EC1A 1BB", "10115", "", "Zoë" } ) {
      p.add( v );
    }
    assertEquals( "an empty string counts as null in PDI", 1, p.getNulls() );
    assertEquals( Long.valueOf( 3 ), p.getMinLength() );
    assertEquals( Long.valueOf( 8 ), p.getMaxLength() );
    assertEquals( "AA9A 9AA (2); 99999 (1); Aaa (1)", p.getTopPatterns( 5 ) );
    assertNull( p.getMean() );
  }

  @Test
  public void distinctCountSwitchesToAnAccurateEstimate() throws Exception {
    FieldProfile p = new FieldProfile( new ValueMetaInteger( "id" ), 1000, 100, false );
    int n = 200_000;
    for ( long i = 0; i < n; i++ ) {
      p.add( i );
    }
    assertTrue( p.isDistinctEstimated() );
    double error = Math.abs( p.getDistinct() - n ) / (double) n;
    assertTrue( "HyperLogLog error " + error, error < 0.03 );
    assertTrue( "frequencies beyond the tracking limit are flagged", p.isFrequenciesApproximate() );
  }

  @Test
  public void smallCardinalitiesAreExactEvenFromTheEstimator() {
    HyperLogLog hll = new HyperLogLog();
    for ( int i = 0; i < 1000; i++ ) {
      hll.add( "v" + ( i % 37 ) );
    }
    assertEquals( 37, hll.estimate() );
  }
}
