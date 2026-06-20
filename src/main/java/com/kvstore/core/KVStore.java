package com.kvstore.core;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class KVStore {

    private final Map<String, String> store = new HashMap<>();

    private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock();
    private final ReentrantReadWriteLock.ReadLock  readLock  = rwLock.readLock();
    private final ReentrantReadWriteLock.WriteLock writeLock = rwLock.writeLock();

    private final WALManager wal;

    public KVStore(WALManager wal) {
        this.wal = wal;
    }

    public void replayWAL() throws IOException {
        List<String> entries = wal.readAll();

        for (String entry : entries) {
            String[] parts = entry.split("\\|");
            String operation = parts[0];

            if (operation.equals("SET")) {
                String key = parts[1];
                String value = parts[2];
                store.put(key, value);
            } else if (operation.equals("DELETE")) {
                String key = parts[1];
                store.remove(key);
            }
        }

        System.out.println("WAL replay complete. Restored " + store.size() + " keys.");
    }

    public void set(String key, String value) throws IOException {
        writeLock.lock();
        try {
            wal.logSet(key, value);
            store.put(key, value);
        } finally {
            writeLock.unlock();
        }
    }

    public String get(String key) {
        readLock.lock();
        try {
            return store.get(key);
        } finally {
            readLock.unlock();
        }
    }

    public boolean delete(String key) throws IOException {
        writeLock.lock();
        try {
            if (!store.containsKey(key)) return false;
            wal.logDelete(key);
            store.remove(key);
            return true;
        } finally {
            writeLock.unlock();
        }
    }

    public boolean exists(String key) {
        readLock.lock();
        try {
            return store.containsKey(key);
        } finally {
            readLock.unlock();
        }
    }

    public int size() {
        readLock.lock();
        try {
            return store.size();
        } finally {
            readLock.unlock();
        }
    }
}