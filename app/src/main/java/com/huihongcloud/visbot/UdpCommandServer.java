package com.huihongcloud.visbot;

import android.content.Context;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

public class UdpCommandServer {
    public static final int DEFAULT_PORT = 8888;
    private static final String TAG = "UdpCommandServer";

    private final Context context;
    private final int port;
    private volatile boolean running;
    private DatagramSocket socket;
    private Thread serverThread;

    public UdpCommandServer(Context context) {
        this(context, DEFAULT_PORT);
    }

    public UdpCommandServer(Context context, int port) {
        this.context = context.getApplicationContext();
        this.port = port;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        serverThread = new Thread(this::runServer, "udp-command-server");
        serverThread.start();
    }

    public synchronized void stop() {
        running = false;
        if (socket != null) {
            socket.close();
            socket = null;
        }
        serverThread = null;
    }

    private void runServer() {
        try (DatagramSocket datagramSocket = new DatagramSocket(port, InetAddress.getByName("0.0.0.0"))) {
            socket = datagramSocket;
            Log.i(TAG, "UDP server listening on port " + port);
            byte[] buffer = new byte[2048];
            while (running) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                datagramSocket.receive(packet);
                String request = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
                String response = handleCommand(request.trim());
                byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
                DatagramPacket responsePacket = new DatagramPacket(
                        responseBytes, responseBytes.length, packet.getAddress(), packet.getPort());
                datagramSocket.send(responsePacket);
            }
        } catch (IOException e) {
            if (running) {
                Log.e(TAG, "UDP server stopped unexpectedly", e);
            }
        } finally {
            socket = null;
            running = false;
        }
    }

    private String handleCommand(String request) {
        try {
            JSONObject command = new JSONObject(request);
            String type = command.optString("cmd", "");
            switch (type) {
                case "move":
                    NavigationUtil.sendMoveBroadcast(
                            context,
                            (float) command.getDouble("speed"),
                            (float) command.getDouble("distance"));
                    return success(type);
                case "rotate":
                    NavigationUtil.sendRotateBroadcast(
                            context, (float) command.getDouble("angle"));
                    return success(type);
                case "head":
                    NavigationUtil.sendHeadAngleBroadcast(
                            context, (float) command.getDouble("angle"));
                    return success(type);
                case "stop":
                    NavigationUtil.sendMoveBroadcast(context, 0.0f, 0.0f);
                    return success(type);
                default:
                    return error("unknown cmd: " + type);
            }
        } catch (JSONException e) {
            return error("invalid JSON or missing parameter");
        } catch (RuntimeException e) {
            Log.e(TAG, "Failed to handle UDP command: " + request, e);
            return error("command failed");
        }
    }

    private String success(String command) {
        return "{\"ok\":true,\"cmd\":\"" + command + "\"}";
    }

    private String error(String message) {
        return "{\"ok\":false,\"error\":\"" + message.replace("\"", "'") + "\"}";
    }
}
