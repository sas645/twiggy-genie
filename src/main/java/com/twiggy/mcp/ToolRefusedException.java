package com.twiggy.mcp;

/**
 * Spring AI turns this into a tool answer with isError = true and our JSON as its text. It also adds the text of the
 * innermost cause, so the cause is an empty one: otherwise the JSON would arrive twice.
 */
class ToolRefusedException extends RuntimeException {

    ToolRefusedException(String json) {
        super(json, new Exception(""));
    }
}
