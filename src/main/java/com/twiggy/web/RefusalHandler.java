package com.twiggy.web;

import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalBody;
import com.twiggy.common.RefusalCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Every "no" of the REST API has the same JSON shape, also when the request itself is broken. */
@RestControllerAdvice
class RefusalHandler {

    @ExceptionHandler
    ResponseEntity<RefusalBody> refused(Refusal refusal) {
        return ResponseEntity.status(refusal.code().httpStatus()).body(RefusalBody.of(refusal));
    }

    @ExceptionHandler
    ResponseEntity<RefusalBody> brokenBody(HttpMessageNotReadableException problem) {
        return refused(new Refusal(RefusalCode.INVALID_REQUEST, "The body isn't the JSON that this address needs."));
    }

    @ExceptionHandler
    ResponseEntity<RefusalBody> wrongType(MethodArgumentTypeMismatchException problem) {
        return refused(new Refusal(RefusalCode.INVALID_REQUEST, problem.getName() + " can't have this value."));
    }
}
