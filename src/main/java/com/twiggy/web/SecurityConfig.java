package com.twiggy.web;

import com.twiggy.account.TokenService;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalBody;
import com.twiggy.common.RefusalCode;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

/** Who may call what. Everything under /api and /mcp needs a token, except the few addresses that hand one out. */
@Configuration
class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http, TokenService tokens, JsonMapper json) throws Exception {
        return http
                // Safe to switch off: other websites can't use our login cookie, because it is SameSite=Strict
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new TokenFilter(tokens), UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new McpAcceptFilter(), TokenFilter.class)
                .authorizeHttpRequests(rules -> rules
                        // second steps of a request that was already checked: an error page, a streamed answer
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()
                        .requestMatchers("/api/health", "/api/auth/**", "/api/eval/token").permitAll()
                        .requestMatchers("/api/**", "/mcp/**").authenticated()
                        .anyRequest().permitAll())      // the React page and its files
                .exceptionHandling(errors -> errors.authenticationEntryPoint(askForAToken(json)))
                // Only our own scripts may run on our pages. MUI writes its styles into the page, so styles may be inline.
                // The two fonts come from Google
                .headers(headers -> headers.contentSecurityPolicy(policy -> policy.policyDirectives(
                        "default-src 'self'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                                + "font-src https://fonts.gstatic.com; img-src 'self' data:; frame-ancestors 'none'")))
                .build();
    }

    private static AuthenticationEntryPoint askForAToken(JsonMapper json) {
        String body = json.writeValueAsString(RefusalBody.of(new Refusal(RefusalCode.NOT_SIGNED_IN, "Please sign in first.")));
        return (request, response, problem) -> {
            response.setStatus(RefusalCode.NOT_SIGNED_IN.httpStatus());
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(body);
        };
    }
}
