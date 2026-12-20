package com.lugark.sonos;

import android.content.Context;
import android.net.wifi.WifiManager;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class SsdpDiscovery {
    private static final String SSDP_ADDRESS = "239.255.255.250";
    private static final int SSDP_PORT = 1900;

    private final Context context;

    public SsdpDiscovery(Context context) {
        this.context = context.getApplicationContext();
    }

    public List<SonosDevice> discover() throws IOException {
        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        WifiManager.MulticastLock lock = null;
        if (wifiManager != null) {
            lock = wifiManager.createMulticastLock("sonos-discovery");
            lock.setReferenceCounted(false);
            lock.acquire();
        }
        MulticastSocket socket = new MulticastSocket();
        try {
            socket.setSoTimeout(500);
            socket.setTimeToLive(2);
            sendSearch(socket, "urn:schemas-upnp-org:device:ZonePlayer:1");
            sendSearch(socket, "urn:schemas-upnp-org:device:MediaRenderer:1");
            Set<String> locations = new LinkedHashSet<>();
            long deadline = System.currentTimeMillis() + 6000;
            byte[] buffer = new byte[8192];
            while (System.currentTimeMillis() < deadline) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                try {
                    socket.receive(packet);
                } catch (SocketTimeoutException e) {
                    continue;
                }
                String response = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
                String location = header(response, "LOCATION");
                if (location != null && !location.isEmpty()) {
                    locations.add(location);
                }
            }
            List<SonosDevice> devices = new ArrayList<>();
            for (String location : locations) {
                try {
                    SonosDevice device = SonosControl.loadDevice(location);
                    if (device != null) {
                        devices.add(device);
                    }
                } catch (Exception ignored) {
                }
            }
            return devices;
        } finally {
            socket.close();
            if (lock != null && lock.isHeld()) {
                lock.release();
            }
        }
    }

    private static void sendSearch(MulticastSocket socket, String searchTarget) throws IOException {
        String request = "M-SEARCH * HTTP/1.1\r\n"
                + "HOST: " + SSDP_ADDRESS + ":" + SSDP_PORT + "\r\n"
                + "MAN: \"ssdp:discover\"\r\n"
                + "MX: 1\r\n"
                + "ST: " + searchTarget + "\r\n\r\n";
        byte[] data = request.getBytes(StandardCharsets.UTF_8);
        InetAddress group = InetAddress.getByName(SSDP_ADDRESS);
        socket.send(new DatagramPacket(data, data.length, group, SSDP_PORT));
    }

    private static String header(String response, String name) {
        String[] lines = response.split("\\r?\\n");
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon > 0 && name.equalsIgnoreCase(line.substring(0, colon).trim())) {
                return line.substring(colon + 1).trim();
            }
        }
        return null;
    }
}
