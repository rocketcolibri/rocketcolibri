/**
 * Rocket Colibri © 2014
 */
package ch.hsr.rocketcolibri.protocol;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketTimeoutException;
import java.net.SocketException;

import ch.hsr.rocketcolibri.protocol.RocketColibriProtocolFsm.e;
import android.util.Log;

/**
 * Message receiver
 *
 */
public class RocketColibriProtocolTelemetryReceiver 
{	
	final String TAG = this.getClass().getName();
	final static int telemetryTimeout = 3000; // 3s
	DatagramSocket tServerSocket;
	private int tPort;
	private RocketColibriProtocolFsm tFsm;
	private RCProtocolInterface tProtocolInterface;
	public RocketColibriProtocolTelemetryReceiver(int port, RocketColibriProtocolFsm fsm, RCProtocolInterface rcProtocolUdp)
	{	
		tPort = port;
		tProtocolInterface = rcProtocolUdp;
		tFsm = fsm;
	}
				

	public synchronized void setPort(int port)
	{
		tPort = port;
	}

	public synchronized void startReceiveTelemetry()
	{
		if (tServerSocket != null && !tServerSocket.isClosed())
			return;
		final DatagramSocket socket;
		try
		{
			socket = new DatagramSocket(tPort);
		}
		catch (SocketException e)
		{
			Log.e(TAG, "Failed to open telemetry socket on port " + tPort, e);
			setTelemetryOffline();
			return;
		}
		tServerSocket = socket;
		// AsyncTask
		new Thread(new Runnable()
		{
			final String TAG =  RocketColibriProtocolTelemetryReceiver.this.TAG;
			RocketColibriMessageFactory msgFactory = new RocketColibriMessageFactory();
			
			@Override
			public void run() 
			{    
				try 
				{	
					socket.setSoTimeout(telemetryTimeout);
					byte[] receiveData = new byte[1500];
			        Log.d(TAG, "Listening on udp " + socket.getLocalAddress().getHostAddress() + ":" + socket.getLocalPort());
			        DatagramPacket receivePacket = new DatagramPacket(receiveData, receiveData.length);

			        while(true)
			        {
			        	try 
			        	{
							receivePacket.setLength(receiveData.length);
							socket.receive(receivePacket);
				        	RocketColibriMessage msg = msgFactory.Create(receivePacket);
				        	if(null != msg)
				        	{
				        		msg.sendUpdateUiSinkAndSendEvents(tFsm, tProtocolInterface);
				        	}
				        	else
				        	{
				        		Log.d(TAG, "invalid message received");
				        	}
			        	}
			        	catch (SocketTimeoutException te) 
			        	{
			        		handleTimeout();
			            }
			        }
				}
				catch (IOException e)
				{
					if (!socket.isClosed())
						Log.e(TAG, "Telemetry receive failed", e);
				}
				finally
				{
					socket.close();
					synchronized (RocketColibriProtocolTelemetryReceiver.this)
					{
						if (tServerSocket == socket)
						{
							tServerSocket = null;
							setTelemetryOffline();
						}
					}
				}
			}
		}).start();
	}
		
	public synchronized void stopReceiveTelemetry()
	{
		if (tServerSocket != null)
		{
			tServerSocket.close();
			tServerSocket = null;
		}
		setTelemetryOffline();
	}

	public void setTelemetryOffline() {
		tProtocolInterface.tUsers.removeAllUsers();
		tProtocolInterface.tVdeoUrl.setVideoUrl("");
	}
	
	
	/**
	 * this actions must be performed if a Telemetry Receive Timeout occurs
	 */
	private void handleTimeout() 
	{
		setTelemetryOffline();
		tFsm.queue(e.E8_TIMEOUT);
		tFsm.processNextEvent();
	}
}
