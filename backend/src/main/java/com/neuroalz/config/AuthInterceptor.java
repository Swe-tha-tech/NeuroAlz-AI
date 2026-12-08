package com.neuroalz.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        HttpSession session = request.getSession(false);

        // Allow static resources and public paths
        if (uri.startsWith("/css/") || uri.startsWith("/js/") || uri.startsWith("/images/") ||
                uri.equals("/") || uri.equals("/login") || uri.equals("/register") || uri.equals("/logout")) {
            return true;
        }

        // Check if user is logged in
        if (session == null || session.getAttribute("userId") == null) {
            response.sendRedirect("/login");
            return false;
        }

        String role = (String) session.getAttribute("role");

        // Role-based routing
        if (uri.startsWith("/patient/") && !"PATIENT".equals(role)) {
            response.sendRedirect("/caregiver/dashboard");
            return false;
        }

        if (uri.startsWith("/caregiver/") && !"CAREGIVER".equals(role)) {
            response.sendRedirect("/patient/dashboard");
            return false;
        }

        return true;
    }
}
