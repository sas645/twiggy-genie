package com.twiggy.web;

import static org.springframework.web.servlet.function.RequestPredicates.path;
import static org.springframework.web.servlet.function.RequestPredicates.pathExtension;
import static org.springframework.web.servlet.function.RouterFunctions.route;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.servlet.function.RequestPredicate;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Sends the React page for addresses like /login. React draws those itself, so no file with that name exists,
 * and without this class a reload would answer "404 not found".
 */
@Configuration
class ReactPages {

    @Bean
    RouterFunction<ServerResponse> reactPage() {
        ClassPathResource page = new ClassPathResource("static/index.html");

        RequestPredicate notAPage = path("/api/**")       // the shop engine
                .or(path("/mcp/**"))                      // the AI door
                .or(path("/.well-known/**"))              // AI apps look for login details here and need a real 404
                .or(path("/error"))                       // Spring's own error answers
                .or(pathExtension(ending -> true))        // real files, such as /assets/index.js
                .or(request -> !page.exists());           // a local run without a React build

        return route()
                .resource(notAPage.negate(), page)
                .build();
    }
}
