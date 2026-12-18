package ch.hsr.rocketcolibri.protocol;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import ch.hsr.rocketcolibri.ui_data.output.UserData;

import static org.junit.Assert.*;

public class RocketColibriProtocolTelemetryReceiverTest {
    @Test
    public void receivesGrowingTelemetryWithoutDuplicateListenerAndCanRestart() throws Exception {
        RCProtocolInterface protocol = new RCProtocolInterface();
        BlockingQueue<String> users = new LinkedBlockingQueue<>();
        protocol.tUsers = new UserData() {
            @Override
            public synchronized boolean setConnectedUsers(RcOperator active, List<RcOperator> passive) {
                boolean changed = super.setConnectedUsers(active, passive);
                users.add((active == null ? "none" : active.getName()) + ":" + passive.size());
                return changed;
            }
        };
        RocketColibriProtocolTelemetryReceiver receiver = new RocketColibriProtocolTelemetryReceiver(
                0, new RocketColibriProtocolFsm(RocketColibriProtocolFsm.s.TRY_CONN), protocol);
        try (DatagramSocket sender = new DatagramSocket()) {
            receiver.startReceiveTelemetry();
            DatagramSocket socket = receiver.tServerSocket;
            assertNotNull(socket);
            receiver.startReceiveTelemetry();
            assertSame(socket, receiver.tServerSocket);
            send(sender, socket.getLocalPort(),
                    "{\"v\":1,\"cmd\":\"tdc\",\"sequence\":0,\"passiveip\":[],\"telemetry\":[]}");
            assertEquals("none:0", users.poll(2, TimeUnit.SECONDS));
            send(sender, socket.getLocalPort(),
                    "{\"v\":1,\"cmd\":\"tdc\",\"sequence\":1,"
                    + "\"activeip\":{\"user\":\"user\u00e9\",\"ip\":\"127.0.0.1\"},"
                    + "\"passiveip\":[{\"user\":\"observer\",\"ip\":\"127.0.0.2\"}],\"telemetry\":[]}");
            assertEquals("user\u00e9:1", users.poll(2, TimeUnit.SECONDS));
            receiver.stopReceiveTelemetry();
            assertTrue(socket.isClosed());
            receiver.startReceiveTelemetry();
            assertNotSame(socket, receiver.tServerSocket);
            send(sender, receiver.tServerSocket.getLocalPort(),
                    "{\"v\":1,\"cmd\":\"tdc\",\"sequence\":2,\"passiveip\":[],\"telemetry\":[]}");
            assertEquals("none:0", users.poll(2, TimeUnit.SECONDS));
        } finally {
            receiver.stopReceiveTelemetry();
        }
    }

    private void send(DatagramSocket socket, int port, String json) throws Exception {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        socket.send(new DatagramPacket(bytes, bytes.length, InetAddress.getLoopbackAddress(), port));
    }
}
