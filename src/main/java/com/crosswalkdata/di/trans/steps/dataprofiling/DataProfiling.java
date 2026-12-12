package com.crosswalkdata.di.trans.steps.dataprofiling;

import org.pentaho.di.core.Const;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.row.RowDataUtil;
import org.pentaho.di.core.row.RowMeta;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.i18n.BaseMessages;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.BaseStep;
import org.pentaho.di.trans.step.StepDataInterface;
import org.pentaho.di.trans.step.StepInterface;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.StepMetaInterface;

import java.util.ArrayList;
import java.util.List;

/** Profiles the incoming rows in one pass and emits one profile row per field when the input ends. */
public class DataProfiling extends BaseStep implements StepInterface {

  /** The license allowance for this execution (CWDI-162). */
  private PreviewCap previewCap = PreviewCap.NONE;

  private static final Class<?> PKG = DataProfilingMeta.class;
  /** Distinct values / patterns tracked exactly per field before frequencies become approximate. */
  static final int TRACK_LIMIT = 10_000;

  private DataProfilingMeta meta;
  private DataProfilingData data;

  public DataProfiling( StepMeta stepMeta, StepDataInterface stepDataInterface, int copyNr, TransMeta transMeta,
                        Trans trans ) {
    super( stepMeta, stepDataInterface, copyNr, transMeta, trans );
  }

  @Override
  public boolean init( StepMetaInterface smi, StepDataInterface sdi ) {
    meta = (DataProfilingMeta) smi;
    data = (DataProfilingData) sdi;
    // License gate first: no connection, request or other side effect happens before it allows the run.
    try {
      previewCap = PreviewCap.start( this );
    } catch ( org.pentaho.di.core.exception.KettleException denied ) {
      logError( denied.getMessage() );
      setErrors( 1 );
      return false;
    }
    if ( !super.init( smi, sdi ) ) {
      return false;
    }
    data.topN = Const.toInt( environmentSubstitute( meta.getTopN() ), 5 );
    data.exactLimit = Const.toInt( environmentSubstitute( meta.getExactDistinctLimit() ), 100_000 );
    return true;
  }

  @Override
  public boolean processRow( StepMetaInterface smi, StepDataInterface sdi ) throws KettleException {
    Object[] row = getRow();
    if ( first ) {
      first = false;
      RowMetaInterface layout = row != null ? getInputRowMeta() : getTransMeta().getPrevStepFields( getStepMeta() );
      prepare( layout == null ? new RowMeta() : layout );
    }
    if ( row == null ) {
      emit();
      setOutputDone();
      return false;
    }
    for ( int i = 0; i < data.profiles.length; i++ ) {
      data.profiles[ i ].add( row[ data.indexes[ i ] ] );
    }
    if ( checkFeedback( getLinesRead() ) && log.isBasic() ) {
      logBasic( "Profiled " + getLinesRead() + " rows" );
    }
    return true;
  }

  private void prepare( RowMetaInterface layout ) throws KettleException {
    List<Integer> indexes = new ArrayList<>();
    String[] wanted = meta.getFieldsToProfile();
    if ( wanted.length == 0 ) {
      for ( int i = 0; i < layout.size(); i++ ) {
        indexes.add( i );
      }
    } else {
      for ( String field : wanted ) {
        String name = environmentSubstitute( field );
        int index = layout.indexOfValue( name );
        if ( index < 0 ) {
          throw new KettleException( BaseMessages.getString( PKG, "DataProfiling.Error.FieldNotFound", name ) );
        }
        indexes.add( index );
      }
    }
    data.indexes = indexes.stream().mapToInt( Integer::intValue ).toArray();
    data.profiles = new FieldProfile[ data.indexes.length ];
    for ( int i = 0; i < data.indexes.length; i++ ) {
      data.profiles[ i ] = new FieldProfile( layout.getValueMeta( data.indexes[ i ] ), data.exactLimit, TRACK_LIMIT,
        meta.isProfilePatterns() );
    }
    data.outputRowMeta = new RowMeta();
    meta.getFields( data.outputRowMeta, getStepname(), null, null, this, repository, metaStore );
  }

  private void emit() throws KettleException {
    for ( FieldProfile p : data.profiles ) {
      Object[] out = RowDataUtil.allocateRowData( data.outputRowMeta.size() );
      int i = 0;
      out[ i++ ] = p.getFieldName();
      out[ i++ ] = p.getTypeDesc();
      out[ i++ ] = p.getRows();
      out[ i++ ] = p.getNulls();
      out[ i++ ] = p.getNullPercent();
      out[ i++ ] = p.getDistinct();
      out[ i++ ] = p.isDistinctEstimated();
      out[ i++ ] = p.getMin();
      out[ i++ ] = p.getMax();
      out[ i++ ] = p.getMean();
      out[ i++ ] = p.getStdDev();
      out[ i++ ] = p.getMinLength();
      out[ i++ ] = p.getMaxLength();
      out[ i++ ] = p.getAvgLength();
      out[ i++ ] = p.getTopValues( data.topN );
      out[ i++ ] = p.getTopPatterns( data.topN );
      out[ i ] = p.isFrequenciesApproximate();
      putRow( data.outputRowMeta, out );
    }
  }

  /**
   * Not-licensed preview (CWDI-162): only the first PluginLicense.PREVIEW_ROWS incoming rows are profiled; the rest
   * are read and dropped so the steps before this one can finish.
   */
  @Override
  public Object[] getRow() throws org.pentaho.di.core.exception.KettleException {
    Object[] row = super.getRow();
    while ( row != null && !previewCap.admit() ) {
      row = super.getRow();
    }
    return row;
  }
}
