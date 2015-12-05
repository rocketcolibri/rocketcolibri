package ch.hsr.rocketcolibri.protocol;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import android.content.Context;
import android.util.Log;
import ch.hsr.rocketcolibri.RocketColibriService;
import ch.hsr.rocketcolibri.fsm.Action;
import ch.hsr.rocketcolibri.protocol.SimpleConnectionFsm.s;
import ch.hsr.rocketcolibri.ui_data.input.UiInputSourceChannel;

/**
 * This is the implementation of the HobbyKing Wifi Receiver protocol.
 *  
 * @author lorenz
 *
 */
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
			// create socket in its own thread (not main thread)
			new Thread(new Runnable(){
				public void run()
				{
					InitSocket();
					startSendingChannelData();
				}
			}).start(); 
			Log.d(TAG, "execute action startSendChannelMessage");
			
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

	public HobbyKingWifiReceiverProtocol( Context context, RCProtocolInterface protoIf) 
	{
		this.tWifi = new WifiConnection();
		this.tFsm = new SimpleConnectionFsm(s.DISC);
		this.tProtcolInterface = protoIf;
		this.tProtcolInterface.tProtcolConfig.setAuto(true);
		tProtcolInterface.tConnState.setState(RocketColibriProtocolFsm.s.DISC);
		// initialize the actions of the state machine
		this.tFsm.getStateMachinePlan().entryAction(s.CONN_CONTROL, startSendingChannelData);
		this.tFsm.getStateMachinePlan().entryAction(s.DISC, stopSendingChannelData);
		this.tFsm.getStateMachinePlan().entryAction(s.CONN_OBSERVE, stopSendingChannelData);
		this.tFsm.getStateMachinePlan().leaveAction(s.DISC, updateState); 
		this.tFsm.getStateMachinePlan().leaveAction(s.CONN_OBSERVE, updateState); 
		this.tFsm.getStateMachinePlan().leaveAction(s.CONN_CONTROL,  updateState);
	}
	
	/**
	 * opens a TCP socket for the communication with the HobbyKing receiver
	 */
	private void InitSocket() 
	{
		try 
		{
		    tClient = new Socket("10.10.100.254", 8899);
		    tClient.setSoTimeout(1000);
		    tDataOut = new DataOutputStream(tClient.getOutputStream());
		    Log.d(TAG, "open client");
		} catch (IOException e1) 
		{
			e1.printStackTrace();
	        Log.d(TAG, "Failed to resolve ip address due to UnknownException: " + e1.getMessage() );       
		}
	}
	
	private void CloseSocket()
	{
		try {
			if(null != tClient)
				tClient.close();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
	/**
	 * physical connection interrupted
	 */
	@Override
	public void eventConnectionInterrupted() {
		cancelOldCommandJob();
		tFsm.queue(SimpleConnectionFsm.e.E2_DISC_LAYER1);
		tFsm.processOutstandingEvents();
		Log.d(TAG, "eventConnectionEstablished");
	}
	@Override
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
			    byte[] bbuf = new byte[11];
			    bbuf[0]=85; // position=0
			    bbuf[1]=0; // position=1
			    bbuf[2]=11; // position=2
			    bbuf[3]=0; // position=3
			    bbuf[4]=0; // position=4 ch1
			    bbuf[5]=0; // position=5 ch2
			    bbuf[6]=0; // position=6 ch3
			    bbuf[6]=0; // position=7 ch4

				for(UiInputSourceChannel c :tProtcolInterface.tChannelList) {
					if(c.getChannelAssignment() <= 4 && 
					   c.getChannelAssignment() > 0 && 
					   c.getChannelValue() >= 0 &&
					   c.getChannelValue() <= 1000) {
					    bbuf[4+c.getChannelAssignment()-1] =((byte)(Math.min(255,c.getChannelValue()/10)));
					}
				}
				bbuf[8]=0; // position=8
				bbuf[9]=0; // position=9
				int sum=0;
				for(int i=0; i<10; i++)
					sum += bbuf[i]; 
				bbuf[10]=(byte)sum; // position=10
				try {
					tDataOut.write(bbuf, 0, 11);
//					Log.d(TAG, "write msg:"+(int)(bbuf[0]&0xFF)+":"+(int)(bbuf[1]&0xFF)+":"+(int)(bbuf[2]&0xFF)+
//							            ":"+(int)(bbuf[3]&0xFF)+":"+(int)(bbuf[4]&0xFF)+":"+(int)(bbuf[5]&0xFF)+
//							            ":"+(int)(bbuf[6]&0xFF)+":"+(int)(bbuf[7]&0xFF)+":"+(int)(bbuf[8]&0xFF)+
//							            ":"+(int)(bbuf[9]&0xFF)+":"+(int)(bbuf[10]&0xFF));
				} catch (IOException e) {
					Log.d(TAG, "error wirting to socket");
					e.printStackTrace();
				}
			}
		};
		if(null != this.executorFuture)
			this.executorFuture.cancel(true);
		this.executorFuture = scheduler.scheduleAtFixedRate(every20ms, 0, 20, TimeUnit.MILLISECONDS);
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
