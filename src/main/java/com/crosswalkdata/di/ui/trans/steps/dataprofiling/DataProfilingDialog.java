package com.crosswalkdata.di.ui.trans.steps.dataprofiling;

import com.crosswalkdata.di.trans.steps.dataprofiling.DataProfilingMeta;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.events.ShellAdapter;
import org.eclipse.swt.events.ShellEvent;
import org.eclipse.swt.layout.FormAttachment;
import org.eclipse.swt.layout.FormData;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import org.pentaho.di.core.Const;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.i18n.BaseMessages;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.BaseStepMeta;
import org.pentaho.di.trans.step.StepDialogInterface;
import org.pentaho.di.ui.core.dialog.ErrorDialog;
import org.pentaho.di.ui.core.widget.ColumnInfo;
import org.pentaho.di.ui.core.widget.TableView;
import org.pentaho.di.ui.core.widget.TextVar;
import org.pentaho.di.ui.trans.step.BaseStepDialog;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Settings dialog of the "Data Profiling" step. */
public class DataProfilingDialog extends BaseStepDialog implements StepDialogInterface {

  private static final Class<?> PKG = DataProfilingMeta.class;

  private final DataProfilingMeta input;
  private TextVar wTopN;
  private TextVar wExactLimit;
  private Button wPatterns;
  private TableView wFields;
  private ColumnInfo fieldColumn;

  public DataProfilingDialog( Shell parent, Object in, TransMeta transMeta, String stepname ) {
    super( parent, (BaseStepMeta) in, transMeta, stepname );
    input = (DataProfilingMeta) in;
  }

  private static String msg( String key ) {
    return BaseMessages.getString( PKG, key );
  }

  @Override
  public String open() {
    Shell parent = getParent();
    Display display = parent.getDisplay();
    shell = new Shell( parent, SWT.DIALOG_TRIM | SWT.RESIZE | SWT.MIN | SWT.MAX );
    props.setLook( shell );
    setShellImage( shell, input );
    ModifyListener lsMod = e -> input.setChanged();
    changed = input.hasChanged();
    FormLayout layout = new FormLayout();
    layout.marginWidth = Const.FORM_MARGIN;
    layout.marginHeight = Const.FORM_MARGIN;
    shell.setLayout( layout );
    shell.setText( msg( "DataProfilingDialog.Shell.Title" ) );
    int margin = Const.MARGIN;

    FormRows rows = new FormRows( shell, props, null );
    wStepname = rows.row( msg( "System.Label.StepName" ), new Text( shell, SWT.SINGLE | SWT.LEFT | SWT.BORDER ) );
    wStepname.setText( stepname );
    wStepname.addModifyListener( lsMod );
    wTopN = rows.row( msg( "DataProfilingDialog.TopN.Label" ),
      new TextVar( transMeta, shell, SWT.SINGLE | SWT.LEFT | SWT.BORDER ) );
    wExactLimit = rows.row( msg( "DataProfilingDialog.ExactLimit.Label" ),
      new TextVar( transMeta, shell, SWT.SINGLE | SWT.LEFT | SWT.BORDER ) );
    wExactLimit.setToolTipText( msg( "DataProfilingDialog.ExactLimit.Tooltip" ) );
    wPatterns = rows.check( msg( "DataProfilingDialog.Patterns.Label" ) );
    wTopN.addModifyListener( lsMod );
    wExactLimit.addModifyListener( lsMod );
    wPatterns.addListener( SWT.Selection, e -> input.setChanged() );

    wOK = new Button( shell, SWT.PUSH );
    wOK.setText( msg( "System.Button.OK" ) );
    wGet = new Button( shell, SWT.PUSH );
    wGet.setText( msg( "System.Button.GetFields" ) );
    wCancel = new Button( shell, SWT.PUSH );
    wCancel.setText( msg( "System.Button.Cancel" ) );
    setButtonPositions( new Button[] { wOK, wGet, wCancel }, margin, null );
    org.eclipse.swt.widgets.Control wLicense = com.crosswalkdata.di.trans.steps.dataprofiling.LicenseBanner.above( shell, wOK, margin );

    Label wlFields = new Label( shell, SWT.LEFT );
    wlFields.setText( msg( "DataProfilingDialog.Fields.Label" ) );
    props.setLook( wlFields );
    FormData fdl = new FormData();
    fdl.left = new FormAttachment( 0, 0 );
    fdl.top = new FormAttachment( rows.last(), margin * 2 );
    wlFields.setLayoutData( fdl );
    fieldColumn = new ColumnInfo( msg( "DataProfilingDialog.Fields.Name" ), ColumnInfo.COLUMN_TYPE_CCOMBO,
      new String[] { "" }, false );
    wFields = new TableView( transMeta, shell, SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI,
      new ColumnInfo[] { fieldColumn }, input.getFieldsToProfile().length, lsMod, props );
    FormData fd = new FormData();
    fd.left = new FormAttachment( 0, 0 );
    fd.top = new FormAttachment( wlFields, margin );
    fd.right = new FormAttachment( 100, 0 );
    fd.bottom = new FormAttachment( wLicense, -margin * 2 );
    wFields.setLayoutData( fd );

    try {
      RowMetaInterface previous = transMeta.getPrevStepFields( stepname );
      String[] names = previous == null ? new String[ 0 ] : previous.getFieldNames();
      Arrays.sort( names, String.CASE_INSENSITIVE_ORDER );
      fieldColumn.setComboValues( names );
    } catch ( KettleException e ) {
      logError( "Unable to read the incoming fields", e );
    }

    wOK.addListener( SWT.Selection, e -> ok() );
    wGet.addListener( SWT.Selection, e -> getFields() );
    wCancel.addListener( SWT.Selection, e -> cancel() );
    shell.addShellListener( new ShellAdapter() {
      @Override
      public void shellClosed( ShellEvent e ) {
        cancel();
      }
    } );

    wStepname.selectAll();
    wTopN.setText( Const.NVL( input.getTopN(), "" ) );
    wExactLimit.setText( Const.NVL( input.getExactDistinctLimit(), "" ) );
    wPatterns.setSelection( input.isProfilePatterns() );
    wFields.removeAll();
    for ( String f : input.getFieldsToProfile() ) {
      wFields.add( Const.NVL( f, "" ) );
    }
    wFields.removeEmptyRows();
    wFields.setRowNums();
    wFields.optWidth( true );

    setSize();
    input.setChanged( changed );
    shell.open();
    while ( !shell.isDisposed() ) {
      if ( !display.readAndDispatch() ) {
        display.sleep();
      }
    }
    return stepname;
  }

  private void getFields() {
    try {
      RowMetaInterface previous = transMeta.getPrevStepFields( stepname );
      if ( previous != null && !previous.isEmpty() ) {
        getFieldsFromPrevious( previous, wFields, 1, new int[] { 1 }, new int[] {}, -1, -1, null );
      }
    } catch ( KettleException e ) {
      new ErrorDialog( shell, msg( "DataProfilingDialog.Shell.Title" ), e.getMessage(), e );
    }
  }

  private void ok() {
    if ( Const.isEmpty( wStepname.getText() ) ) {
      return;
    }
    stepname = wStepname.getText();
    input.setTopN( wTopN.getText() );
    input.setExactDistinctLimit( wExactLimit.getText() );
    input.setProfilePatterns( wPatterns.getSelection() );
    List<String> fields = new ArrayList<>();
    for ( int i = 0; i < wFields.nrNonEmpty(); i++ ) {
      fields.add( wFields.getNonEmpty( i ).getText( 1 ) );
    }
    input.setFieldsToProfile( fields.toArray( new String[ 0 ] ) );
    input.setChanged();
    dispose();
  }

  private void cancel() {
    stepname = null;
    input.setChanged( changed );
    dispose();
  }
}
