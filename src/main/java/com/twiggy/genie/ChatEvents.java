package com.twiggy.genie;

import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Sends what happens to the browser, one small JSON event at a time (SSE, "server-sent events": an answer that stays open
 * and keeps growing). When the browser has gone, the turn still finishes, so an order is never left half done.
 */
class ChatEvents {

    private final SseEmitter out;
    private boolean gone;

    ChatEvents(SseEmitter out) {
        this.out = out;
    }

    synchronized void send(String event, Object data) {
        if (gone) {
            return;
        }
        try {
            out.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException browserLeft) {
            gone = true;
        }
    }

    synchronized void end() {
        if (!gone) {
            out.complete();
        }
    }
}
