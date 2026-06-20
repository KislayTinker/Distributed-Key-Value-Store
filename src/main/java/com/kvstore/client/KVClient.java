package com.kvstore.client;

import java.io.*;
import java.net.Socket;
import java.util.Scanner;

public class KVClient {

    public static void main(String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6379;

        System.out.println("Connecting to " + host + ":" + port + "...");

        Socket socket = new Socket(host, port);
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(socket.getInputStream()));
        PrintWriter writer = new PrintWriter(socket.getOutputStream(), true);
        Scanner console = new Scanner(System.in);

        System.out.println("Connected! Type commands (SET/GET/DELETE/EXISTS), 'BENCHMARK <n>', or 'exit'.\n");

        while (true) {
            System.out.print("kvstore> ");
            String line = console.nextLine().trim();

            if (line.equalsIgnoreCase("exit")) {
                System.out.println("Bye!");
                break;
            }
            if (line.isBlank()) continue;

            // NEW: special client-side command, not sent to the server as-is
            if (line.toUpperCase().startsWith("BENCHMARK ")) {
                runBenchmark(line, writer, reader);
                continue;
            }

            writer.println(line);
            System.out.println(readResponse(reader));
        }

        socket.close();
    }

    private static String readResponse(BufferedReader reader) throws IOException {
        String line = reader.readLine();
        if (line == null) return "(disconnected)";

        if (line.startsWith("$")) {
            int len = Integer.parseInt(line.substring(1));
            if (len < 0) return "(nil)";
            String value = reader.readLine();
            return value;
        }

        return line;
    }

    // NEW: runs N sequential SET operations and reports throughput
    private static void runBenchmark(String line, PrintWriter writer,
                                     BufferedReader reader) throws IOException {
        String[] parts = line.split("\\s+");
        int n = Integer.parseInt(parts[1]);

        System.out.println("Running " + n + " SET operations...");

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < n; i++) {
            writer.println("SET bench_key_" + i + " bench_value_" + i);
            readResponse(reader);   // must read the reply before sending the next command
        }

        long endTime = System.currentTimeMillis();
        long elapsedMs = endTime - startTime;

        double opsPerSecond = n / (elapsedMs / 1000.0);

        System.out.printf("Completed %d ops in %d ms  →  %.0f ops/sec%n%n", n, elapsedMs, opsPerSecond);
    }
}