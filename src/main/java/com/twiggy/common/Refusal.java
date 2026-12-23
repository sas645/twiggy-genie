package com.twiggy.common;

import java.util.Map;

/** A rule said no. Services throw it; REST and MCP each turn it into their own kind of answer, with the same JSON. */
public class Refusal extends RuntimeException {

    private final RefusalCode code;
    private final Map<String, Object> details;

    public Refusal(RefusalCode code, String message) {
        this(code, message, Map.of());
    }

    public Refusal(RefusalCode code, String message, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.details = details;
    }

    public RefusalCode code() { return code; }

    public Map<String, Object> details() { return details; }
}
