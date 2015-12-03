package ch.hsr.rocketcolibri.protocol;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import android.content.Context;
import android.util.Log;
import ch.hsr.rocketcolibri.RocketColibriService;
import ch.hsr.rocketcolibri.fsm.Action;
import ch.hsr.rocketcolibri.protocol.RocketColibriProtocolFsm.e;
import ch.hsr.rocketcolibri.protocol.SimpleConnectionFsm.s;
import ch.hsr.rocketcolibri.ui_data.input.UiInputSourceChannel;

public class HobbyKingWifiReceiverProtocol extends RCProtocol 
{
	static final String TAG = HobbyKingWifiReceiverProtocol.class.getName();
	public WifiConnection tWifi;
	private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
	private Future<?> executorFuture=null;
	Socket tClient;
	SimpleConnectionFsm tFsm;
	DataOutputStream tDataOut;
	
	Action<SimpleConnectionFsm> startSendingChannelData = new Action<SimpleConnectionFsm>() {
		public void apply(SimpleConnectionFsm fsm, Object event,
				Object nextState) 
		{
			InitSocket();
			Log.d(TAG, "execute action startSendChannelMessage");
			startSendingChannelData();
		}
	};
	
	Action<SimpleConnectionFsm> stopSendingChannelData = new Action<SimpleConnectionFsm>() {
		public void apply(SimpleConnectionFsm fsm, Object event,
				Object nextState) 
		{
			
			Log.d(TAG, "execute action startSendChannelMessage");
			cancelOldCommandJob();
			CloseSocket();
		}
	};
	Action<SimpleConnectionFsm> updateState = new Action<SimpleConnectionFsm>() {
		public void apply(SimpleConnectionFsm fsm, Object event,	Object nextState) 
		{
			Log.d(TAG, "execute action updateState" + nextState);
			SimpleConnectionFsm.s state = (SimpleConnectionFsm.s)nextState;
			switch (state)
			{
			default:
			case DISC:
				tProtcolInterface.tConnState.setState(RocketColibriProtocolFsm.s.DISC);
				break;
			case CONN_CONTROL:
				tProtcolInterface.tConnState.setState(RocketColibriProtocolFsm.s.CONN_CONTROL);
				break;
			case CONN_OBSERVE:
				tProtcolInterface.tConnState.setState(RocketColibriProtocolFsm.s.CONN_OBSERVE);
				break;
			}
		}
	};
//	
	public HobbyKingWifiReceiverProtocol( Context context, RCProtocolInterface protoIf) 
	{
		this.tWifi = new WifiConnection();
		this.tFsm = new SimpleConnectionFsm(s.DISC);
		this.tProtcolInterface = protoIf;
		this.tProtcolInterface.tProtcolConfig.setAuto(true);
		this.tProtcolInterface.tProtcolConfig.setIpAddress("10.10.100.254");
		tProtcolInterface.tConnState.setState(RocketColibriProtocolFsm.s.DISC);
		
		this.tFsm.getStateMachinePlan().entryAction(s.CONN_CONTROL, startSendingChannelData);
		this.tFsm.getStateMachinePlan().entryAction(s.DISC, stopSendingChannelData);
		this.tFsm.getStateMachinePlan().entryAction(s.CONN_OBSERVE, stopSendingChannelData);
		this.tFsm.getStateMachinePlan().leaveAction(s.DISC, updateState); 
		this.tFsm.getStateMachinePlan().leaveAction(s.CONN_OBSERVE, updateState); 
		this.tFsm.getStateMachinePlan().leaveAction(s.CONN_CONTROL,  updateState);

	}
	/**
	 * opens a UDP socket for the communication with the ServoController
	 * @throws IOException 
	 * @throws UnknownHostException 
	 *  
	 */
	private void InitSocket() 
	{
		try 
		{
		    tClient = new Socket("10.10.100.254", 8899);
		    tDataOut = new DataOutputStream(tClient.getOutputStream());
		    
		    Log.d("HobbyKingWifiProtocol: ", "open client");
		} catch (IOException e1) 
		{
			e1.printStackTrace();
	        Log.d( "HobbyKingWifiReceiverProtocol", "Failed to resolve ip address due to UnknownException: " + e1.getMessage() );       
		}
	}
	
	private void CloseSocket()
	{
		try {
			tClient.close();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
	}

	public void Connect(RocketColibriService context)
	{
		tWifi.connectRocketColibriSSID(context);
		Log.d("HobbyKingWifiProtocol: ", "Connect");
	}
	
	public void Disconnect(RocketColibriService contex)
	{
		cancelOldCommandJob();
		Log.d("HobbyKingWifiProtocol: ", "Disconnect");
	}
	


/**
 * physical connection interrupted
 */

	public void eventConnectionInterrupted() {
		cancelOldCommandJob();
		tFsm.queue(SimpleConnectionFsm.e.E2_DISC_LAYER1);
		tFsm.processOutstandingEvents();
		Log.d(TAG, "eventConnectionEstablished");
	}
	
	public void eventConnectionEstablished() {
		tFsm.queue(SimpleConnectionFsm.e.E1_CONN_LAYER1);
		tFsm.processOutstandingEvents();
		Log.d(TAG, "eventConnectionEstablished");
	}
	
	/**
	 * User input stop control
	 * @return true if the event is processed
	 */
	
	@Override
	public boolean eventUserInput(){
		tFsm.queue(SimpleConnectionFsm.e.E4_USR_CLICK);
		tFsm.processOutstandingEvents();
		Log.d(TAG, "eventUserInput");
		return true;
	}
	
	/**
	 * User input: start control
	 * @return true if the event is processed
	 */
	@Override
	public boolean eventUserInputDisconnectLayer1(Context context){
		tWifi.disconnectRocketColibriSSID(context);
		return true;
	}

	/**
	 * User input: start control
	 * @return true if the event is processed
	 */
	@Override
	public boolean eventUserInputConnectLayer1(Context context){
		tWifi.connectRocketColibriSSID((RocketColibriService)context);
		return true;
	}
	
	void startSendingChannelData() {
		cancelOldCommandJob();
		final Runnable every20ms = new Runnable() 
		{
			public void run() 
			{
				// Create an empty ByteBuffer with a 10 byte capacity
			    ByteBuffer bbuf = ByteBuffer.allocate(11);

			    // Use the absolute put().
			    // This method does not affect the position.
			    bbuf.put((byte)85); // position=0
			    bbuf.put((byte)00); // position=1
			    bbuf.put((byte)11); // position=2
			    bbuf.put((byte)00); // position=3
			    bbuf.put((byte)00); // position=4 ch1
			    bbuf.put((byte)00); // position=5 ch2
			    bbuf.put((byte)00); // position=6 ch3
			    bbuf.put((byte)00); // position=7 ch4

				for(UiInputSourceChannel c :tProtcolInterface.tChannelList) {
					if(c.getChannelAssignment() <= 4 && 
					   c.getChannelAssignment() > 0 && 
					   c.getChannelValue() >= 0 &&
					   c.getChannelValue() <= 1000) {
					    bbuf.position(4+c.getChannelAssignment()-1);
					    bbuf.put((byte)(Math.min(255,c.getChannelValue()/4)));
					    
						// channel 1 is at position 0
						// multiple widgets can be assigned to one channel (thats why there is a '+=' )
						String cmd = c.getChannelAssignment() + "=" + c.getChannelValue() + "|";
						Log.d("HobbyKingWifiProtocol","channel:" + cmd);
					}
					
				}
				bbuf.position(8);
				bbuf.put((byte)00); // position=8
				bbuf.put((byte)00); // position=9
				bbuf.rewind();
				byte sum=0;
				for(int i=0; i<10; i++)
				{
					byte b = bbuf.get();
					Log.d("HobbyKingWifiProtocol", i + " = " + b);
					sum += b; 
				}
				Log.d("HobbyKingWifiProtocol", "sum = " + sum);
				bbuf.put((byte)sum); // position=10
//				try {
//					tClient.write(bbuf);
//				} catch (IOException e) {
//					// TODO Auto-generated catch block
//					e.printStackTrace();
//				}
			}
		};
		if(null != this.executorFuture)
			this.executorFuture.cancel(true);
		this.executorFuture = scheduler.scheduleAtFixedRate(every20ms, 0, 100, TimeUnit.MILLISECONDS);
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
	public String getNetworkId()
	{
		return tWifi.networkSSID;
	}
}
