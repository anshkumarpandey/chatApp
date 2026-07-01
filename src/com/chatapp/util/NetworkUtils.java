package com.chatapp.util;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/**
 * Helpers for discovering addresses clients can use to reach this machine over the network.
 */
public final class NetworkUtils {

    private static final int PUBLIC_IP_TIMEOUT_MS = 4000;

    private NetworkUtils() {
    }

    public static List<String> getLocalIpv4Addresses() {
        List<String> addresses = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        addresses.add(addr.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            // fall through
        }
        if (addresses.isEmpty()) {
            try {
                addresses.add(InetAddress.getLocalHost().getHostAddress());
            } catch (Exception ignored) {
            }
        }
        return addresses;
    }

    /**
     * Best-effort public IP lookup for sharing with users on other networks.
     */
    public static String getPublicIp() {
        String[] endpoints = {
                "https://api.ipify.org",
                "https://checkip.amazonaws.com"
        };
        for (String endpoint : endpoints) {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
                conn.setConnectTimeout(PUBLIC_IP_TIMEOUT_MS);
                conn.setReadTimeout(PUBLIC_IP_TIMEOUT_MS);
                conn.setRequestMethod("GET");
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream()))) {
                    String ip = reader.readLine();
                    if (ip != null && !ip.isBlank()) {
                        return ip.trim();
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    public static String formatClientAddress(String host, int port) {
        return host + ":" + port;
    }

    public static String getPrimaryLocalIp() {
        List<String> ips = getLocalIpv4Addresses();
        return ips.isEmpty() ? "YOUR_PC_LOCAL_IP" : ips.get(0);
    }

    public static String buildSetupGuide(int port) {
        String localIp = getPrimaryLocalIp();
        String os = System.getProperty("os.name", "").toLowerCase();
        StringBuilder sb = new StringBuilder();

        sb.append("SETUP FOR REMOTE USERS (other networks / mobile data)\n");
        sb.append("---------------------------------------------------\n\n");

        sb.append("STEP 1 - Firewall on THIS PC\n");
        if (os.contains("win")) {
            sb.append("  Windows: Windows Security -> Firewall -> Advanced\n");
            sb.append("  -> Inbound Rules -> New Rule -> Port -> TCP ").append(port).append("\n");
            sb.append("  OR run in Admin PowerShell:\n");
            sb.append("  netsh advfirewall firewall add rule name=\"ChatApp\" dir=in action=allow protocol=TCP localport=").append(port).append("\n");
        } else {
            sb.append("  Linux: ./chat.sh does this automatically (sudo ufw allow ").append(port).append("/tcp)\n");
            sb.append("  Manual: sudo ufw allow ").append(port).append("/tcp\n");
        }
        sb.append("\n");

        sb.append("STEP 2 - Router port forward\n");
        sb.append("  Log in to your router (often http://192.168.1.1 or http://192.168.0.1)\n");
        sb.append("  Find: Port Forwarding / Virtual Server / NAT\n");
        sb.append("  Add rule:\n");
        sb.append("    External port : ").append(port).append("\n");
        sb.append("    Internal IP   : ").append(localIp).append("  (this PC)\n");
        sb.append("    Internal port : ").append(port).append("\n");
        sb.append("    Protocol      : TCP\n");
        sb.append("  Auto option: sudo apt install miniupnpc  then ./chat.sh tries UPnP\n");
        sb.append("\n");

        sb.append("STEP 3 - Share address with friends\n");
        sb.append("  Give them: PUBLIC_IP:").append(port).append(" (shown above)\n");
        sb.append("  They run: ./chat.sh client PUBLIC_IP ").append(port).append("\n");
        sb.append("  Or enter IP + port ").append(port).append(" in the client connection screen.\n");
        sb.append("\n");

        sb.append("SAME Wi-Fi only? Use a LAN address above — no router setup needed.\n");
        return sb.toString();
    }

    public static void printServerNetworkInfo(int port) {
        System.out.println();
        System.out.println("=== Chat Server - Network Access ===");
        System.out.println("Listening on ALL interfaces (0.0.0.0:" + port + ")");
        System.out.println();
        System.out.println("Same Wi-Fi / LAN - share one of these with clients:");
        for (String ip : getLocalIpv4Addresses()) {
            System.out.println("  -> " + formatClientAddress(ip, port));
        }
        System.out.println();
        System.out.println("Other networks (internet) - clients use YOUR public IP:");
        String publicIp = getPublicIp();
        if (publicIp != null) {
            System.out.println("  -> " + formatClientAddress(publicIp, port));
        } else {
            System.out.println("  (Visit https://whatismyip.com and add port " + port + ")");
        }
        System.out.println();
        System.out.println(buildSetupGuide(port));
        System.out.println("====================================");
        System.out.println();
    }
}
