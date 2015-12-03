package ch.hsr.rocketcolibri.protocol;

import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import ch.hsr.rocketcolibri.RocketColibriService;
import ch.hsr.rocketcolibri.protocol.RocketColibriProtocolFsm.s;
import ch.hsr.rocketcolibri.protocol.bluetooth.BtSerial;
import ch.hsr.rocketcolibri.ui_data.input.UiInputSourceChannel;
import android.content.Context;
import android.util.Log;

public class RCProtocolBluetooth extends RCProtocol {
	private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
	private Future<?> executorFuture=null;

	BtSerial tBtSerial;
	public RCProtocolBluetooth( Context context, RCProtocolInterface protoIf) 
	{
		this.tProtcolInterface = protoIf;
		this.tProtcolInterface.tProtcolConfig.setAuto(false);
		tProtcolInterface.tConnState.setState(s.DISC);
		tBtSerial = new BtSerial(context);
	}
	
	public void Connect(RocketColibriService context)
	{
		
	}
	
	public void Disconnect(RocketColibriService contex)
	{
		cancelOldCommandJob();
		tBtSerial.disconnect();
		tProtcolInterface.tConnState.setState(s.DISC);
	}
	public void eventConnectionEstablished() {
		
	}
	
	/**
	 * physical connection interrupted
	 */
	
	public void eventConnectionInterrupted() {
	}
	
	
	/**
	 * User input stop control
	 * @return true if the event is processed
	 */
	@Override
	public boolean eventUserInput(){
		if (tBtSerial.isConnected())
		{
			tProtcolInterface.tConnState.setState(s.CONN_CONTROL);
			startSendingChannelData();
			return true;
		}
		else
			tProtcolInterface.tConnState.setState(s.DISC);
		return false;
	}
	
	@Override
	public boolean eventUserInputDisconnectLayer1(Context context){
		tBtSerial.disconnect();
		return tBtSerial.isConnected();
	}
	public boolean eventUserInputConnectLayer1(Context context){
		String[] btDevicesMac = tBtSerial.list(false);
		String[] btDevices = tBtSerial.list(true);
		for(int i=0; i<btDevices.length; i++)
		{
			if(btDevices[i].contains(this.tProtcolInterface.tProtcolConfig.getBluetoothDevice())){
				Log.d("PCProtocolBluetooth: ", "found device" + i + btDevices[i] );
				boolean retval = tBtSerial.connect(btDevicesMac[i]);
				if (!retval)
				{
					Log.d("PCProtocolBluetooth: ", "connection to" + btDevices[i] + " failed" );
				}
				return retval;		
			}
		}
		Log.d("PCProtocolBluetooth: ", "device not found!");
		return tBtSerial.isConnected();
	}

	
	void startSendingChannelData() {
		cancelOldCommandJob();
		final Runnable every20ms = new Runnable() 
		{
			public void run() 
			{
				if (tBtSerial.isConnected())
				{
					for(UiInputSourceChannel c :tProtcolInterface.tChannelList) {
						if(c.getChannelAssignment() <= 8 && 
						   c.getChannelAssignment() > 0 && 
						   c.getChannelValue() >= 0 &&
						   c.getChannelValue() <= 1000) {
							// channel 1 is at position 0
							// multiple widgets can be assigned to one channel (thats why there is a '+=' )
							String cmd = c.getChannelAssignment() + "=" + c.getChannelValue() + "|";
							Log.d("Bluetooth send:","channel:" + cmd);
							tBtSerial.write(cmd);
						}
					}
				}
			}
		};
		if(null != this.executorFuture)
			this.executorFuture.cancel(true);
		this.executorFuture = scheduler.scheduleAtFixedRate(every20ms, 0, 50, TimeUnit.MILLISECONDS);
	}
	
	/**
	*  cancel the running command Executor
	*/
	public void cancelOldCommandJob()
	{
		if(null != this.executorFuture)
		{
			this.executorFuture.cancel(true);
			this.executorFuture=null;
		}		
	}
}

