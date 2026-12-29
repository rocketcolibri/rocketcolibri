package ch.hsr.rocketcolibri.protocol;

import java.lang.reflect.Field;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ScheduledExecutorService;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import ch.hsr.rocketcolibri.ui_data.input.UiInputSourceChannel;

import static org.junit.Assert.*;

public class RCProtocolUdpTest {
    private RCProtocolInterface protocolInterface;
    private RCProtocolUdp protocol;
    private DatagramSocket receiver;

    @Before
    public void setUp() throws Exception {
        protocolInterface = new RCProtocolInterface();
        protocol = new RCProtocolUdp(null, protocolInterface);
        receiver = new DatagramSocket(0, InetAddress.getLoopbackAddress());
        receiver.setSoTimeout(2000);
        protocol.address = InetAddress.getLoopbackAddress();
        protocol.port = receiver.getLocalPort();
        protocol.channelDataSocket = new DatagramSocket();
        Field username = RCProtocolUdp.class.getDeclaredField("tUsername");
        username.setAccessible(true);
        username.set(protocol, "user\u00e9");
    }

    @After
    public void tearDown() throws Exception {
        protocol.cancelOldCommandJob();
        Field scheduler = RCProtocolUdp.class.getDeclaredField("scheduler");
        scheduler.setAccessible(true);
        ((ScheduledExecutorService) scheduler.get(protocol)).shutdownNow();
        Field telemetry = RCProtocolUdp.class.getDeclaredField("tTelemetryReceiver");
        telemetry.setAccessible(true);
        ((RocketColibriProtocolTelemetryReceiver) telemetry.get(protocol)).stopReceiveTelemetry();
        if (protocol.channelDataSocket != null)
            protocol.channelDataSocket.close();
        receiver.close();
    }

    private JSONObject receive() throws Exception {
        DatagramPacket packet = new DatagramPacket(new byte[1500], 1500);
        receiver.receive(packet);
        return new JSONObject(new String(packet.getData(), packet.getOffset(),
                packet.getLength(), StandardCharsets.UTF_8));
    }

    @Test
    public void helloAndControlPreserveUtf8AndChannelAssignments() throws Exception {
        protocol.sendHelloCommand();
        JSONObject message = receive();
        assertEquals(1, message.getInt("v"));
        assertEquals("hello", message.getString("cmd"));
        assertEquals("user\u00e9", message.getString("user"));
        assertTrue(message.getInt("sequence") >= 0);
        int helloSequence = message.getInt("sequence");
        protocol.cancelOldCommandJob();
        UiInputSourceChannel channel = new UiInputSourceChannel();
        channel.setChannelAssignment(2);
        channel.setWidgetPosition(500);
        channel.setChannelFailsafePosition(400);
        protocolInterface.tChannelList.add(channel);
        protocol.sendChannelDataCommand();
        do {
            message = receive();
        } while (message.getString("cmd").equals("hello"));
        assertEquals("cdc", message.getString("cmd"));
        assertTrue(message.getInt("sequence") > helloSequence);
        assertEquals("user\u00e9", message.getString("user"));
        assertEquals(8, message.getJSONArray("channels").length());
        assertEquals(8, message.getJSONArray("failsafe").length());
        assertEquals(channel.getChannelValue(), message.getJSONArray("channels").getInt(1));
        assertEquals(400, message.getJSONArray("failsafe").getInt(1));
        assertEquals(0, message.getJSONArray("channels").getInt(0));
    }

    @Test
    public void summedWidgetsStayWithinReceiverChannelRange() throws Exception {
        for (int i = 0; i < 2; i++) {
            UiInputSourceChannel channel = new UiInputSourceChannel();
            channel.setChannelAssignment(1);
            channel.setWidgetPosition(999);
            protocolInterface.tChannelList.add(channel);
        }
        protocol.sendChannelDataCommand();
        assertEquals(1000, receive().getJSONArray("channels").getInt(0));
    }

    @Test
    public void manualConnectionStartsAndStopsUdpWithoutWifiManagement() throws Exception {
        protocol.channelDataSocket.close();
        int port = receiver.getLocalPort();
        receiver.close();
        protocolInterface.tProtcolConfig.setAuto(false);
        protocolInterface.tProtcolConfig.setIpAddress("127.0.0.1");
        protocolInterface.tProtcolConfig.setPort(port);
        assertTrue(protocol.eventUserInputConnectLayer1(null));
        assertEquals(RocketColibriProtocolFsm.s.TRY_CONN, protocolInterface.tConnState.getState());
        Field telemetry = RCProtocolUdp.class.getDeclaredField("tTelemetryReceiver");
        telemetry.setAccessible(true);
        RocketColibriProtocolTelemetryReceiver listener =
                (RocketColibriProtocolTelemetryReceiver) telemetry.get(protocol);
        DatagramSocket socket = listener.tServerSocket;
        assertNotNull(socket);
        assertEquals(port, socket.getLocalPort());
        assertTrue(protocol.eventUserInputDisconnectLayer1(null));
        assertEquals(RocketColibriProtocolFsm.s.DISC, protocolInterface.tConnState.getState());
        assertTrue(socket.isClosed());
        assertNull(protocol.channelDataSocket);
    }
}
