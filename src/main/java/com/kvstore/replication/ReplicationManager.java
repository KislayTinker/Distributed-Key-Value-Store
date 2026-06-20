package com.kvstore.replication;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

public class ReplicationManager {

    // Holds one open connection to a single replica
    private static class ReplicaConnection {
        Socket socket;
        PrintWriter writer;

        ReplicaConnection(Socket socket, PrintWriter writer) {
            this.socket = socket;
            this.writer = writer;
        }
    }

    // All replicas currently registered with this primary
    private final List<ReplicaConnection> replicas = new ArrayList<>();

    // Called when a replica registers itself (e.g., "REPLICATE localhost 6380")
    public synchronized void addReplica(String host, int port) {
        try {
            Socket socket = new Socket(host, port);
            PrintWriter writer = new PrintWriter(socket.getOutputStream(), true);
            replicas.add(new ReplicaConnection(socket, writer));
            System.out.println("Replica registered: " + host + ":" + port
                    + " (total replicas: " + replicas.size() + ")");
        } catch (IOException e) {
            System.out.println("Failed to connect to replica " + host + ":" + port
                    + " — " + e.getMessage());
        }
    }

    // Called after every successful write — sends the raw command to all replicas
    public synchronized void forward(String rawCommand) {
        for (ReplicaConnection rc : replicas) {
            rc.writer.println(rawCommand);
        }
    }

    public synchronized int replicaCount() {
        return replicas.size();
    }
}