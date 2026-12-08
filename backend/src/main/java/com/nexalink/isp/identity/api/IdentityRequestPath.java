package com.nexalink.isp.identity.api;

import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayDeque;
import java.util.Deque;

/** Canonical path view shared by the CSRF and session filters. */
final class IdentityRequestPath {
    private IdentityRequestPath() {}

    static String from(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        if (requestUri == null || requestUri.isEmpty()) return "/";

        String decodedDots = requestUri.replaceAll("(?i)%2e", ".");
        Deque<String> segments = new ArrayDeque<>();
        for (String rawSegment : decodedDots.split("/", -1)) {
            int matrixParameters = rawSegment.indexOf(';');
            String segment = matrixParameters < 0 ? rawSegment : rawSegment.substring(0, matrixParameters);
            if (segment.isEmpty() || ".".equals(segment)) continue;
            if ("..".equals(segment)) {
                if (!segments.isEmpty()) segments.removeLast();
            } else {
                segments.addLast(segment);
            }
        }
        return "/" + String.join("/", segments);
    }
}
