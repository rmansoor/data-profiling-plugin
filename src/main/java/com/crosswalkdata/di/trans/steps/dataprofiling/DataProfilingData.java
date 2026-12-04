package com.crosswalkdata.di.trans.steps.dataprofiling;

import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.trans.step.BaseStepData;
import org.pentaho.di.trans.step.StepDataInterface;

/** Run-time state of one copy of the Data Profiling step. */
public class DataProfilingData extends BaseStepData implements StepDataInterface {
  int topN;
  int exactLimit;
  int[] indexes;
  FieldProfile[] profiles;
  RowMetaInterface outputRowMeta;
}
