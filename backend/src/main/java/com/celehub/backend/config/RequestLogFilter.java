package com.celehub.backend.config;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class RequestLogFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger("HTTP");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return req.getRequestURI().startsWith("/files/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        long t = System.currentTimeMillis();
        try {
            chain.doFilter(req, res);
        } finally {
            String q = req.getQueryString() == null ? "" : "?" + req.getQueryString();
            log.info("{} {}{} -> {} ({}ms)", req.getMethod(), req.getRequestURI(), q,
                    res.getStatus(), System.currentTimeMillis() - t);
        }
    }
}