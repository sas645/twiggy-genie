package com.twiggy.mcp;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalBody;
import com.twiggy.common.RefusalCode;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Every tool runs through here, so every tool gets its user from the token and fails in the same safe way. */
@Component
class ToolRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ToolRunner.class);

    private final JsonMapper json;

    ToolRunner(JsonMapper json) {
        this.json = json;
    }

    <T> T run(String tool, Function<Long, T> work) {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        try {
            return work.apply(userId);
        } catch (Refusal refusal) {
            throw refused(refusal);
        } catch (RuntimeException bug) {
            LOG.error("Tool {} failed", tool, bug);     // only our log sees the cause: it could name a password or SQL
            throw refused(new Refusal(RefusalCode.INTERNAL_ERROR, "Something went wrong."));
        }
    }

    private ToolRefusedException refused(Refusal refusal) {
        return new ToolRefusedException(json.writeValueAsString(RefusalBody.of(refusal)));
    }
}
