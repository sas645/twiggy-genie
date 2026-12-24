package com.twiggy.mcp;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalBody;
import com.twiggy.common.RefusalCode;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Every tool runs through here: the user comes from the token, every failure is safe, and every call is logged. */
@Component
class ToolRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ToolRunner.class);

    private final ToolLog log;
    private final JsonMapper json;
    private final Clock clock;

    ToolRunner(ToolLog log, JsonMapper json, Clock clock) {
        this.log = log;
        this.json = json;
        this.clock = clock;
    }

    <T> T run(CallToolRequest request, Function<Long, T> work) {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Instant start = clock.instant();
        String result = "OK";
        try {
            return work.apply(userId);
        } catch (Refusal refusal) {
            result = refusal.code().name();
            throw refused(refusal);
        } catch (RuntimeException bug) {
            result = RefusalCode.INTERNAL_ERROR.name();
            LOG.error("Tool {} failed", request.name(), bug);   // only our log sees the cause: it could name a password
            throw refused(new Refusal(RefusalCode.INTERNAL_ERROR, "Something went wrong."));
        } finally {
            log.write(userId, request, result, start);
        }
    }

    private ToolRefusedException refused(Refusal refusal) {
        return new ToolRefusedException(json.writeValueAsString(RefusalBody.of(refusal)));
    }
}
