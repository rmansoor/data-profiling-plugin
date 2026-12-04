package com.crosswalkdata.di.trans.steps.dataprofiling;

import org.pentaho.di.core.CheckResult;
import org.pentaho.di.core.CheckResultInterface;
import org.pentaho.di.core.Const;
import org.pentaho.di.core.annotations.Step;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.exception.KettleXMLException;
import org.pentaho.di.core.injection.Injection;
import org.pentaho.di.core.injection.InjectionSupported;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.core.row.ValueMetaInterface;
import org.pentaho.di.core.row.value.ValueMetaBoolean;
import org.pentaho.di.core.row.value.ValueMetaInteger;
import org.pentaho.di.core.row.value.ValueMetaNumber;
import org.pentaho.di.core.row.value.ValueMetaString;
import org.pentaho.di.core.variables.VariableSpace;
import org.pentaho.di.core.xml.XMLHandler;
import org.pentaho.di.i18n.BaseMessages;
import org.pentaho.di.repository.ObjectId;
import org.pentaho.di.repository.Repository;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.BaseStepMeta;
import org.pentaho.di.trans.step.StepDataInterface;
import org.pentaho.di.trans.step.StepInterface;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.StepMetaInterface;
import org.pentaho.metastore.api.IMetaStore;
import org.w3c.dom.Node;

import java.util.List;

/** Settings of the "Data Profiling" step. */
@Step(
  id = "DataProfiling",
  name = "DataProfiling.Name",
  description = "DataProfiling.Description",
  image = "com/crosswalkdata/di/trans/steps/dataprofiling/data-profiling.svg",
  categoryDescription = "i18n:org.pentaho.di.trans.step:BaseStep.Category.DataQuality",
  i18nPackageName = "com.crosswalkdata.di.trans.steps.dataprofiling",
  documentationUrl = "DataProfiling.DocumentationURL" )
@InjectionSupported( localizationPrefix = "DataProfiling.Injection.", groups = { "FIELDS" } )
public class DataProfilingMeta extends BaseStepMeta implements StepMetaInterface {

  private static final Class<?> PKG = DataProfilingMeta.class;

  /** The profile row layout, in output order. */
  static final String[] OUTPUT = { "field_name", "field_type", "row_count", "null_count", "null_percent",
    "distinct_count", "distinct_is_estimate", "min_value", "max_value", "mean", "std_dev", "min_length",
    "max_length", "avg_length", "top_values", "top_patterns", "frequencies_approximate" };

  /** Fields to profile; empty profiles every incoming field. */
  @Injection( name = "FIELD_NAME", group = "FIELDS" )
  private String[] fields = new String[ 0 ];

  @Injection( name = "TOP_N" )
  private String topN = "5";

  @Injection( name = "EXACT_DISTINCT_LIMIT" )
  private String exactDistinctLimit = "100000";

  @Injection( name = "PROFILE_PATTERNS" )
  private boolean profilePatterns = true;

  @Override
  public void setDefault() {
    fields = new String[ 0 ];
    topN = "5";
    exactDistinctLimit = "100000";
    profilePatterns = true;
  }

  @Override
  public Object clone() {
    DataProfilingMeta copy = (DataProfilingMeta) super.clone();
    copy.fields = fields.clone();
    return copy;
  }

  @Override
  public void getFields( RowMetaInterface row, String origin, RowMetaInterface[] info, StepMeta nextStep,
                         VariableSpace space, Repository repository, IMetaStore metaStore ) {
    row.clear(); // one output row per profiled field replaces the input layout
    for ( String name : OUTPUT ) {
      ValueMetaInterface v;
      switch ( name ) {
        case "row_count":
        case "null_count":
        case "distinct_count":
        case "min_length":
        case "max_length":
          v = new ValueMetaInteger( name );
          break;
        case "null_percent":
        case "mean":
        case "std_dev":
        case "avg_length":
          v = new ValueMetaNumber( name );
          break;
        case "distinct_is_estimate":
        case "frequencies_approximate":
          v = new ValueMetaBoolean( name );
          break;
        default:
          v = new ValueMetaString( name );
      }
      v.setOrigin( origin );
      row.addValueMeta( v );
    }
  }

  @Override
  public String getXML() {
    StringBuilder xml = new StringBuilder( 256 );
    xml.append( "    " ).append( XMLHandler.addTagValue( "top_n", topN ) );
    xml.append( "    " ).append( XMLHandler.addTagValue( "exact_distinct_limit", exactDistinctLimit ) );
    xml.append( "    " ).append( XMLHandler.addTagValue( "profile_patterns", profilePatterns ) );
    xml.append( "    <fields>" ).append( Const.CR );
    for ( String field : fields ) {
      xml.append( "      " ).append( XMLHandler.addTagValue( "name", field ) );
    }
    xml.append( "    </fields>" ).append( Const.CR );
    return xml.toString();
  }

  @Override
  public void loadXML( Node stepnode, List<DatabaseMeta> databases, IMetaStore metaStore )
    throws KettleXMLException {
    try {
      topN = XMLHandler.getTagValue( stepnode, "top_n" );
      exactDistinctLimit = XMLHandler.getTagValue( stepnode, "exact_distinct_limit" );
      profilePatterns = !"N".equalsIgnoreCase( XMLHandler.getTagValue( stepnode, "profile_patterns" ) );
      Node fieldsNode = XMLHandler.getSubNode( stepnode, "fields" );
      int count = XMLHandler.countNodes( fieldsNode, "name" );
      fields = new String[ count ];
      for ( int i = 0; i < count; i++ ) {
        fields[ i ] = XMLHandler.getNodeValue( XMLHandler.getSubNodeByNr( fieldsNode, "name", i ) );
      }
    } catch ( Exception e ) {
      throw new KettleXMLException( "Unable to load the Data Profiling step from XML", e );
    }
  }

  @Override
  public void saveRep( Repository rep, IMetaStore metaStore, ObjectId transformationId, ObjectId stepId )
    throws KettleException {
    rep.saveStepAttribute( transformationId, stepId, "top_n", topN );
    rep.saveStepAttribute( transformationId, stepId, "exact_distinct_limit", exactDistinctLimit );
    rep.saveStepAttribute( transformationId, stepId, "profile_patterns", profilePatterns );
    for ( int i = 0; i < fields.length; i++ ) {
      rep.saveStepAttribute( transformationId, stepId, i, "field_name", fields[ i ] );
    }
  }

  @Override
  public void readRep( Repository rep, IMetaStore metaStore, ObjectId stepId, List<DatabaseMeta> databases )
    throws KettleException {
    topN = rep.getStepAttributeString( stepId, "top_n" );
    exactDistinctLimit = rep.getStepAttributeString( stepId, "exact_distinct_limit" );
    profilePatterns = rep.getStepAttributeBoolean( stepId, 0, "profile_patterns", true );
    int count = rep.countNrStepAttributes( stepId, "field_name" );
    fields = new String[ count ];
    for ( int i = 0; i < count; i++ ) {
      fields[ i ] = rep.getStepAttributeString( stepId, i, "field_name" );
    }
  }

  @Override
  public void check( List<CheckResultInterface> remarks, TransMeta transMeta, StepMeta stepMeta,
                     RowMetaInterface prev, String[] input, String[] output, RowMetaInterface info,
                     VariableSpace space, Repository repository, IMetaStore metaStore ) {
    if ( input.length == 0 ) {
      remarks.add( new CheckResult( CheckResultInterface.TYPE_RESULT_ERROR,
        BaseMessages.getString( PKG, "DataProfiling.Check.NoInput" ), stepMeta ) );
    }
    if ( prev != null ) {
      for ( String field : fields ) {
        if ( prev.indexOfValue( space.environmentSubstitute( field ) ) < 0 ) {
          remarks.add( new CheckResult( CheckResultInterface.TYPE_RESULT_ERROR,
            BaseMessages.getString( PKG, "DataProfiling.Error.FieldNotFound", field ), stepMeta ) );
        }
      }
    }
  }

  @Override
  public StepInterface getStep( StepMeta stepMeta, StepDataInterface stepDataInterface, int copyNr,
                                TransMeta transMeta, Trans trans ) {
    return new DataProfiling( stepMeta, stepDataInterface, copyNr, transMeta, trans );
  }

  @Override
  public StepDataInterface getStepData() {
    return new DataProfilingData();
  }

  @Override
  public String getDialogClassName() {
    return "com.crosswalkdata.di.ui.trans.steps.dataprofiling.DataProfilingDialog";
  }

  public String[] getFieldsToProfile() {
    return fields;
  }

  public void setFieldsToProfile( String[] fields ) {
    this.fields = fields == null ? new String[ 0 ] : fields;
  }

  public String getTopN() {
    return topN;
  }

  public void setTopN( String topN ) {
    this.topN = topN;
  }

  public String getExactDistinctLimit() {
    return exactDistinctLimit;
  }

  public void setExactDistinctLimit( String exactDistinctLimit ) {
    this.exactDistinctLimit = exactDistinctLimit;
  }

  public boolean isProfilePatterns() {
    return profilePatterns;
  }

  public void setProfilePatterns( boolean profilePatterns ) {
    this.profilePatterns = profilePatterns;
  }
}
