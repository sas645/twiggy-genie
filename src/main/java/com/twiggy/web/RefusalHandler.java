package com.twiggy.web;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalBody;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns a refusal from any REST controller into its HTTP answer. */
@RestControllerAdvice
class RefusalHandler {

    @ExceptionHandler
    ResponseEntity<RefusalBody> refused(Refusal refusal) {
        return ResponseEntity.status(refusal.code().httpStatus()).body(RefusalBody.of(refusal));
    }
}
