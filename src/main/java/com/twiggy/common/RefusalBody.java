package com.twiggy.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

/** The JSON of a refusal: {"error": {"code": ..., "message": ..., "hint": ..., "details": {...}}}. */
public record RefusalBody(Detail error) {

    public record Detail(RefusalCode code, String message, String hint,
                         @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, Object> details) {}

    public static RefusalBody of(Refusal refusal) {
        RefusalCode code = refusal.code();
        return new RefusalBody(new Detail(code, refusal.getMessage(), code.hint(), refusal.details()));
    }
}
