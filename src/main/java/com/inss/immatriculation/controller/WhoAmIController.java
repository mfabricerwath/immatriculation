package com.inss.immatriculation.controller;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/whoami")
public class WhoAmIController {

    @GetMapping
    public Map<String, Object> whoAmI() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("authClass", auth != null ? auth.getClass().getSimpleName() : "null");
        result.put("authenticated", auth != null && auth.isAuthenticated());
        result.put("authName", auth != null ? auth.getName() : "null");

        if (auth instanceof JwtAuthenticationToken jwt) {
            result.put("subject", jwt.getToken().getSubject());
            result.put("claims", jwt.getToken().getClaims());
        }
        return result;
    }
}

