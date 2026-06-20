package com.kvstore.core;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

public class WALManager {

    private final Path walPath;
    private BufferedWriter writer;

    public WALManager(String walFilePath) throws IOException {
        this.walPath = Paths.get(walFilePath);
        Files.createDirectories(walPath.getParent());
        this.writer = Files.newBufferedWriter(
                walPath,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }

    public void logSet(String key, String value) throws IOException {
        String entry = "SET|" + key + "|" + value;
        writer.write(entry);
        writer.newLine();
        writer.flush();
    }

    public void logDelete(String key) throws IOException {
        String entry = "DELETE|" + key;
        writer.write(entry);
        writer.newLine();
        writer.flush();
    }

    public List<String> readAll() throws IOException {
        List<String> entries = new ArrayList<>();

        if (!Files.exists(walPath)) {
            return entries;
        }

        try (BufferedReader reader = Files.newBufferedReader(walPath)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    entries.add(line);
                }
            }
        }
        return entries;
    }

    public void close() throws IOException {
        if (writer != null) {
            writer.close();
        }
    }
}