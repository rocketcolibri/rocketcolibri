/**
 * Rocket Colibri © 2014
 */
package ch.hsr.rocketcolibri.activity;

import java.util.ArrayList;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Bundle;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import ch.hsr.rocketcolibri.R;
import ch.hsr.rocketcolibri.RCConstants;
import ch.hsr.rocketcolibri.db.RocketColibriDB;
import ch.hsr.rocketcolibri.db.model.Defaults;
import ch.hsr.rocketcolibri.db.model.RCModel;
import ch.hsr.rocketcolibri.manager.DVMViewListener;
import ch.hsr.rocketcolibri.manager.DesktopViewManager;
import ch.hsr.rocketcolibri.manager.IDesktopViewManager;
import ch.hsr.rocketcolibri.manager.listener.ViewChangedListener;
import ch.hsr.rocketcolibri.menu.desktop.DesktopMenu;
import ch.hsr.rocketcolibri.protocol.RocketColibriProtocolFsm.s;
import ch.hsr.rocketcolibri.ui_data.input.IUiInputSource;
import ch.hsr.rocketcolibri.ui_data.output.ConnectionState;
import ch.hsr.rocketcolibri.ui_data.output.IUiOutputSinkChangeObserver;
import ch.hsr.rocketcolibri.ui_data.output.UiOutputDataType;
import ch.hsr.rocketcolibri.view.AbsoluteLayout;
import ch.hsr.rocketcolibri.view.widget.RCWidgetConfig;

/**
 * @author Artan Veliju
 */
public class DesktopActivity extends RCActivity implements IUiOutputSinkChangeObserver{
	private RCModel tModel;
	private SurfaceView surface_view;
	private RocketColibriDB tDB;
	// private Camera mCamera;
	SurfaceHolder.Callback sh_ob = null;
	SurfaceHolder surface_holder = null;
	SurfaceHolder.Callback sh_callback = null;
	private DesktopViewManager tDesktopViewManager;
	
	public static final boolean Debugging = false;
	private boolean tIsControlling = false;
	private DesktopMenu tDesktopMenu;
	
	@Override
	public void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.main);
		
		AbsoluteLayout rootLayer = (AbsoluteLayout) findViewById(R.id.root_layer);
		AbsoluteLayout absolutLayout = (AbsoluteLayout) findViewById(R.id.drag_layer);
		tDesktopViewManager = new DesktopViewManager(this, rootLayer, absolutLayout, new ViewChangedListener() {
			@Override
			public void onViewChange(RCWidgetConfig widgetConfig) {
				rcService.getRocketColibriDB().store(widgetConfig);
			}

			@Override
			public void onViewAdd(RCWidgetConfig widgetConfig) {
				if(tModel.getWidgetConfigs()==null)
					tModel.setWidgetConfigs(new ArrayList<RCWidgetConfig>(1));
				tModel.getWidgetConfigs().add(widgetConfig);
				rcService.getRocketColibriDB().store(tModel);
			}

			@Override
			public void onViewDelete(RCWidgetConfig widgetConfig) {
				tModel.getWidgetConfigs().remove(widgetConfig);
				rcService.getRocketColibriDB().store(tModel);
			}
		});
		tDesktopMenu = tDesktopViewManager.getDesktopMenu();
		
		getWindow().setFormat(PixelFormat.TRANSLUCENT);
		surface_view = (SurfaceView) findViewById(R.id.camView);
		if (surface_holder == null) {
			surface_holder = surface_view.getHolder();
		}
		
		//this line is needed because of the SwipeInMenu,
		//there is a bug if no color is set on the surface view
		surface_view.setBackgroundColor(Color.TRANSPARENT);
		
		tDesktopViewManager.setDVMViewListener(new DVMViewListener() {
			public void onDelete(View view) {
				try{
					if (view instanceof IUiOutputSinkChangeObserver)
						rcService.tProtocolInterface.unregisterUiOutputSinkChangeObserver((IUiOutputSinkChangeObserver)view);
					if (view instanceof IUiInputSource)
						rcService.tProtocolInterface.unregisterUiInputSource((IUiInputSource)view);
				} catch (Exception e) {e.printStackTrace();}
			}
			public void onAdd(View view) {
				try{
					
					if (view instanceof IUiInputSource)
						rcService.tProtocolInterface.registerUiInputSource((IUiInputSource)view);
					if (view instanceof IUiInputSourceProtocolSelector)
						rcService.protocolFactory((IUiInputSourceProtocolSelector)view);
					if (view instanceof IUiOutputSinkChangeObserver)
						rcService.tProtocolInterface.registerUiOutputSinkChangeObserver((IUiOutputSinkChangeObserver)view);
					

				} catch (Exception e) {e.printStackTrace();}
			}
		});
	}
	
	@Override
	protected void onDestroy() {
		super.onDestroy();
		if(rcService!=null){
			rcService.tProtocolInterface.cancelOldCommandJob();
		}
		tDesktopViewManager.release();
		tDesktopViewManager = null;
	    System.gc();
	}
	
	boolean setupViewsOnce=true;
	/**
	 * Finds all the views we need and configure them to send click events to the activity.
	 */
	private void setupDesktop() {
		if (setupViewsOnce) {
			if(tModel==null){
				String defaultModelName = getDefaultModelName();
				if(defaultModelName!=null){
					tModel = tDB.fetchRCModelByName(defaultModelName);
					displayModelNameOnDesktopMenu(defaultModelName);
				}else{
					openModelListActivity();
					return;
				}
			}
			if (tModel != null && tModel.getWidgetConfigs()!=null){
				displayModelNameOnDesktopMenu(tModel.getName());
				for (RCWidgetConfig vec : tModel.getWidgetConfigs()) {
					try {
						tDesktopViewManager.initCreateAndAddView(vec);
					} catch (Exception e) {
						e.printStackTrace();
					}
				}
			}
			setupViewsOnce = false;
		}
	}
	
	public IDesktopViewManager getDesktopViewManager(){
		return tDesktopViewManager;
	}
	
	public void openModelListActivity(){
		tDesktopMenu.onModelListOpen();
		Intent i = new Intent(this, ModelListActivity.class);
		i.putExtra(RCConstants.FLAG_ACTIVITY_RC_MODEL, getDefaultModelName());
		startActivityForResult(i, RCConstants.RC_MODEL_RESULT_CODE);
	}
	
	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent editChannelIntent) {
		if (requestCode == RCConstants.RC_MODEL_RESULT_CODE && editChannelIntent!=null) {
			String modelName = editChannelIntent.getStringExtra(RCConstants.FLAG_ACTIVITY_RC_MODEL);
			if(modelName!=null){
				onModelSelected(modelName);
				System.gc();
			}
		}else{
			Log.d("", "viewIndex:"+requestCode+" resultCode: "+resultCode);
	        if (resultCode == RESULT_OK) {
	            tDesktopViewManager.editActivityResult(requestCode, editChannelIntent);
	        }
		}
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
		if (requestCode == RCConstants.LOCAL_NETWORK_PERMISSION_REQUEST_CODE) {
			boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
			if (granted) {
				if (rcService != null) {
					rcService.eventUserConnectLayer1();
				}
			} else {
				if (tDesktopMenu != null) {
					tDesktopMenu.setWifiCheckedSilently(false);
				}
				uitoast("Local network permission is required to connect to the receiver");
			}
		}
	}
	
	private void onModelSelected(String modelName){
		setDefaultModelName(modelName);
		releaseDesktop();
		tDesktopViewManager.getControlElementParentView().removeAllViews();
		tModel = tDB.fetchRCModelByName(modelName);
		setupViewsOnce = true;
		setupDesktop();
		tDesktopMenu.animateClose();
	}

	@Override
	protected void onServiceReady() {
    	rcService.tProtocolInterface.registerUiOutputSinkChangeObserver(this);
		tDB = rcService.getRocketColibriDB();
		displayModelNameOnDesktopMenu(getDefaultModelName());
		tDesktopMenu.onResume(rcService);
		setupDesktop();
	}
	
	@Override
	protected void onPause(){
		if (rcService != null && rcService.tProtocolInterface != null)
			rcService.tProtocolInterface.unregisterUiOutputSinkChangeObserver(this);
    	super.onPause();
	}
	
	private void releaseDesktop(){
    	try{
    		rcService.tProtocolInterface.release();
    	}catch(Exception e){}
	}

	@Override
	protected String getClassName() {
		return DesktopActivity.class.getSimpleName();
	}
	
	@Override
	public void onBackPressed() {
		if(!tIsControlling)
			super.onBackPressed();
	}

	@Override
	public void onNotifyUiOutputSink(Object p) {
		ConnectionState data = (ConnectionState)p;
		tIsControlling = ((s.TRY_CONN == data.getState()) || (s.CONN_CONTROL == data.getState()));
	}

	@Override
	public UiOutputDataType getType(){
		return UiOutputDataType.ConnectionState;
	}
	
	public void setDefaultModelName(String name){
		Defaults def = null;
		try{def = (Defaults) tDB.fetch(Defaults.class).getFirst();}catch(Exception e){}
		if(def==null)def = new Defaults();
		def.modelName = name;
		tDB.store(def);
		uitoast(name);
	}
	
	public String getDefaultModelName(){
		Defaults def = null;
		try{def = (Defaults) tDB.fetch(Defaults.class).getFirst();}catch(Exception e){}
		if(def!=null)return def.modelName;
		return null;
	}
	
	private void displayModelNameOnDesktopMenu(final String text){
		runOnUiThread(new Runnable() {public void run() {
			tDesktopMenu.setTextOnBottom(text);	
		}});
	}
}