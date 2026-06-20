package com.kvstore.protocol;

public class Command {

    // All the operations our store supports
    public enum Type {
        SET, GET, DELETE, EXISTS, UNKNOWN
    }

    private final Type type;
    private final String key;
    private final String value;

    private Command(Type type, String key, String value) {
        this.type = type;
        this.key = key;
        this.value = value;
    }

    // Parse a raw line of text into a Command object
    public static Command parse(String line) {
        if (line == null || line.isBlank()) {
            return new Command(Type.UNKNOWN, null, null);
        }

        // Split into max 3 parts: COMMAND, KEY, VALUE
        // (limit 3 so a value like "Kislay Tinker" with a space doesn't get cut)
        String[] parts = line.trim().split("\\s+", 3);
        String cmd = parts[0].toUpperCase();

        if (cmd.equals("SET") && parts.length == 3) {
            return new Command(Type.SET, parts[1], parts[2]);
        }
        if (cmd.equals("GET") && parts.length == 2) {
            return new Command(Type.GET, parts[1], null);
        }
        if (cmd.equals("DELETE") && parts.length == 2) {
            return new Command(Type.DELETE, parts[1], null);
        }
        if (cmd.equals("EXISTS") && parts.length == 2) {
            return new Command(Type.EXISTS, parts[1], null);
        }

        return new Command(Type.UNKNOWN, null, null);
    }

    public Type getType() { return type; }
    public String getKey() { return key; }
    public String getValue() { return value; }
}