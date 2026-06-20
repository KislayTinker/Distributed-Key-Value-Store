package com.kvstore;

import com.kvstore.core.KVStore;
import com.kvstore.core.WALManager;
import com.kvstore.replication.Role;
import com.kvstore.server.KVServer;

import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        // Defaults
        int port = 6379;
        Role role = Role.PRIMARY;
        String walPath = "data/wal.log";

        // Very simple argument parsing: --port <n> --role <primary|replica> --wal <path>
        for (int i = 0; i < args.length - 1; i++) {
            switch (args[i]) {
                case "--port":
                    port = Integer.parseInt(args[i + 1]);
                    break;
                case "--role":
                    role = args[i + 1].equalsIgnoreCase("replica") ? Role.REPLICA : Role.PRIMARY;
                    break;
                case "--wal":
                    walPath = args[i + 1];
                    break;
            }
        }

        System.out.println("Starting as: " + role + " on port " + port + " (WAL: " + walPath + ")");

        WALManager wal = new WALManager(walPath);
        KVStore store = new KVStore(wal);
        store.replayWAL();

        KVServer server = new KVServer(port, role, store);
        server.start();
    }
}