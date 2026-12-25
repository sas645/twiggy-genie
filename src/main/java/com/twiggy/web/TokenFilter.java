package com.twiggy.web;

import com.twiggy.account.LoginCookie;
import com.twiggy.account.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

/** Finds out who is calling: reads the token of a request and remembers its user id until the request is answered. */
class TokenFilter extends OncePerRequestFilter {

    private final TokenService tokens;

    TokenFilter(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/") && !path.startsWith("/mcp");   // pages and pictures are the same for everyone
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = tokenIn(request);
        if (token != null) {
            tokens.findUser(token).ifPresent(userId -> remember(userId, token));
        }
        chain.doFilter(request, response);
    }

    private static String tokenIn(HttpServletRequest request) {
        String token = TokenService.inHeader(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (token != null) {
            return token;
        }
        if (request.getRequestURI().startsWith("/mcp")) {
            return null;        // the door for AI apps never looks at a browser's cookie
        }
        Cookie cookie = WebUtils.getCookie(request, LoginCookie.NAME);
        return cookie == null ? null : cookie.getValue();
    }

    /** The token stays with the request, because Genie signs in to /mcp with it. */
    private static void remember(Long userId, String token) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(userId, token, List.of()));
        SecurityContextHolder.setContext(context);
    }
}
