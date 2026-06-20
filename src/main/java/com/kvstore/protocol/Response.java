package com.kvstore.protocol;

public class Response {

    // Fixed, reusable responses
    public static final String OK    = "+OK\n";
    public static final String NIL   = "$-1\n";   // means "key not found / null"
    public static final String TRUE  = ":1\n";
    public static final String FALSE = ":0\n";

    // Wrap an actual string value (used for GET)
    public static String value(String val) {
        if (val == null) {
            return NIL;
        }
        return "$" + val.length() + "\n" + val + "\n";
    }

    // Wrap an error message
    public static String error(String message) {
        return "-ERR " + message + "\n";
    }
}