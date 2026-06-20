package com.kvstore.server;

import com.kvstore.core.KVStore;
import com.kvstore.replication.ReplicationManager;
import com.kvstore.replication.Role;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class KVServer {

    private final int port;
    private final Role role;
    private final KVStore store;
    private final ReplicationManager replicationManager;
    private final ExecutorService threadPool;

    public KVServer(int port, Role role, KVStore store) {
        this.port = port;
        this.role = role;
        this.store = store;
        this.replicationManager = new ReplicationManager();
        this.threadPool = Executors.newFixedThreadPool(50);
    }

    public void start() throws IOException {
        ServerSocket serverSocket = new ServerSocket(port);
        System.out.println("KVServer [" + role + "] listening on port " + port + "...");

        while (true) {
            Socket clientSocket = serverSocket.accept();
            System.out.println("Client connected: " + clientSocket.getRemoteSocketAddress());

            threadPool.submit(new ClientHandler(clientSocket, store, replicationManager, role));
        }
    }
}