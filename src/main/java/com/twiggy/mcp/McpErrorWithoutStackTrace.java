package com.twiggy.mcp;

import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.boot.jackson.JacksonMixin;

/**
 * When a client sends broken JSON, the MCP library answers with its whole Java exception, stack trace included. A mixin adds
 * JSON rules to a class that isn't ours. This one lets only the error itself out: {"error": {"code": ..., "message": ...}}.
 */
@JacksonMixin(McpError.class)
@JsonIncludeProperties("error")
interface McpErrorWithoutStackTrace {

    @JsonProperty("error")
    McpSchema.JSONRPCResponse.JSONRPCError getJsonRpcError();
}
