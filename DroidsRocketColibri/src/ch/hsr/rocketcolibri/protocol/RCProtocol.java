package ch.hsr.rocketcolibri.protocol;

import ch.hsr.rocketcolibri.RocketColibriService;
import ch.hsr.rocketcolibri.protocol.RocketColibriProtocolFsm.e;
import android.content.Context;


public class RCProtocol{
	public RCProtocolInterface tProtcolInterface;
	
	public RCProtocol() {
		this.tProtcolInterface = null;
	}

	public RCProtocol(RCProtocolInterface protoIf) {
		this.tProtcolInterface = protoIf;
	}
	
	public void addInterface(RCProtocolInterface protoIf) {
		this.tProtcolInterface = protoIf;
	}
	
	public void removeInterface() {
		this.tProtcolInterface = null;
	}
	
	public void Connect(RocketColibriService contex)
	{
		
	}
	public void Disconnect(RocketColibriService contex)
	{
		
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
	
	public boolean eventUserStopControl(){
		return true;
	}
	
	public boolean eventUserStartControl(){
		return true;
	}
	
	public String getNetworkId()
	{
		return "";
	}
}
