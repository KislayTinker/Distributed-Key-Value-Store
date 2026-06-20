package com.kvstore.server;

import com.kvstore.core.KVStore;
import com.kvstore.protocol.Command;
import com.kvstore.protocol.Response;
import com.kvstore.replication.ReplicationManager;
import com.kvstore.replication.Role;

import java.io.*;
import java.net.Socket;

public class ClientHandler implements Runnable {

    // Special prefix used internally when the PRIMARY forwards a write to a REPLICA.
    // This lets the replica tell apart "a regular client tried to write" (reject)
    // from "the primary forwarded this write to me" (allow).
    private static final String REPLICA_WRITE_PREFIX = "_REPL_";

    private final Socket clientSocket;
    private final KVStore store;
    private final ReplicationManager replicationManager;
    private final Role role;

    public ClientHandler(Socket clientSocket, KVStore store,
                         ReplicationManager replicationManager, Role role) {
        this.clientSocket = clientSocket;
        this.store = store;
        this.replicationManager = replicationManager;
        this.role = role;
    }

    @Override
    public void run() {
        try (
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(clientSocket.getInputStream()));
                PrintWriter writer = new PrintWriter(
                        clientSocket.getOutputStream(), true)
        ) {
            String line;
            while ((line = reader.readLine()) != null) {
                String response = handleLine(line);
                writer.print(response);
                writer.flush();
            }
        } catch (IOException e) {
            System.out.println("Client disconnected: " + e.getMessage());
        } finally {
            try {
                clientSocket.close();
            } catch (IOException ignored) {}
        }
    }

    private String handleLine(String line) {
        // Check if this line was forwarded by the primary (vs. typed by a real client)
        boolean isReplicatedWrite = line.startsWith(REPLICA_WRITE_PREFIX);
        String actualLine = isReplicatedWrite
                ? line.substring(REPLICA_WRITE_PREFIX.length())
                : line;

        // Handle replica registration handshake: "REPLICATE <host> <port>"
        if (actualLine.toUpperCase().startsWith("REPLICATE ")) {
            return handleReplicateHandshake(actualLine);
        }

        Command cmd = Command.parse(actualLine);
        boolean isWriteCommand = (cmd.getType() == Command.Type.SET
                || cmd.getType() == Command.Type.DELETE);

        // If I'm a REPLICA, and this is a write NOT forwarded by the primary, reject it
        if (role == Role.REPLICA && isWriteCommand && !isReplicatedWrite) {
            return Response.error("READONLY This is a replica. Send writes to the primary instead.");
        }

        String result = executeCommand(cmd);

        // If I'm the PRIMARY, and this was a write, forward it to all replicas
        if (role == Role.PRIMARY && isWriteCommand) {
            replicationManager.forward(REPLICA_WRITE_PREFIX + actualLine);
        }

        return result;
    }

    private String executeCommand(Command cmd) {
        try {
            switch (cmd.getType()) {
                case SET:
                    store.set(cmd.getKey(), cmd.getValue());
                    return Response.OK;

                case GET:
                    String value = store.get(cmd.getKey());
                    return Response.value(value);

                case DELETE:
                    boolean removed = store.delete(cmd.getKey());
                    return removed ? Response.OK : Response.NIL;

                case EXISTS:
                    return store.exists(cmd.getKey()) ? Response.TRUE : Response.FALSE;

                default:
                    return Response.error("Unknown command. Use SET/GET/DELETE/EXISTS.");
            }
        } catch (IOException e) {
            return Response.error("Storage error: " + e.getMessage());
        }
    }

    // Handles: "REPLICATE <host> <port>" — a replica announcing itself to the primary
    private String handleReplicateHandshake(String line) {
        if (role != Role.PRIMARY) {
            return Response.error("Only a PRIMARY accepts REPLICATE registrations.");
        }

        String[] parts = line.split("\\s+");
        if (parts.length < 3) {
            return Response.error("Usage: REPLICATE <host> <port>");
        }

        try {
            String host = parts[1];
            int port = Integer.parseInt(parts[2]);
            replicationManager.addReplica(host, port);
            return Response.OK;
        } catch (NumberFormatException e) {
            return Response.error("Invalid port number.");
        }
    }
}