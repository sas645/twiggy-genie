package com.twiggy.mcp;

import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** One row in tool_calls for every tool call, so we can see later what an assistant did and what we answered. */
@Component
class ToolLog {

    private static final Logger LOG = LoggerFactory.getLogger(ToolLog.class);

    /** Ids that could place an order or sign someone in. They are cut out wherever they stand. */
    private static final Pattern SECRET = Pattern.compile("\\b(cnf|rcf|tw)_[\\w-]+");
    private static final int LONGEST_ARGS = 1000;

    private final JdbcClient database;
    private final JsonMapper json;
    private final Clock clock;

    ToolLog(JdbcClient database, JsonMapper json, Clock clock) {
        this.database = database;
        this.json = json;
        this.clock = clock;
    }

    void write(Long userId, CallToolRequest request, String resultCode, Instant start) {
        try {
            String args = SECRET.matcher(json.writeValueAsString(request.arguments())).replaceAll("$1_...");
            long millis = Duration.between(start, clock.instant()).toMillis();
            database.sql("""
                    insert into tool_calls (user_id, source, tool, args, result_code, latency_ms, created_at)
                    values (?, 'mcp', ?, ?, ?, ?, ?)""")
                    .params(userId, request.name(), args.substring(0, Math.min(args.length(), LONGEST_ARGS)), resultCode,
                            millis, Timestamp.from(start))
                    .update();
        } catch (RuntimeException problem) {
            LOG.warn("Could not log a call of {}", request.name(), problem);    // the tool itself has already answered
        }
    }
}
