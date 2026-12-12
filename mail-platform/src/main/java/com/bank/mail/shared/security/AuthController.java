package com.bank.mail.shared.security;

import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Interim RBAC endpoints (username / password / rolename — the same contract the
 * external RBAC product exposes, so swapping it in later only replaces this class
 * and the token filter). Roles: MONITORING · SEMI_TECH · TECH · COMPLIANCE ·
 * ADMIN · AUDITOR (§16.6). Demo password for seeded users: {@code Geniusmail@123}.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final NamedParameterJdbcTemplate jdbc;
    private final TokenService tokenService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthController(NamedParameterJdbcTemplate jdbc, TokenService tokenService) {
        this.jdbc = jdbc;
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest request) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, username, full_name, role, level, password_hash
                FROM user_account WHERE username = :u AND active = true
                """, new MapSqlParameterSource("u", request.username() == null ? "" : request.username().trim()));

        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        Map<String, Object> user = rows.get(0);
        String hash = (String) user.get("password_hash");
        if (hash == null || !encoder.matches(request.password(), hash)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        RbacPrincipal principal = new RbacPrincipal(
                (UUID) user.get("id"), (String) user.get("username"),
                (String) user.get("role"), (String) user.get("level"));
        return Map.of(
                "token", tokenService.issue(principal),
                "username", principal.username(),
                "fullName", String.valueOf(user.get("full_name")),
                "role", principal.role(),
                "level", principal.level() == null ? "" : principal.level());
    }

    /** Who am I (valid token required). */
    @GetMapping("/me")
    public Map<String, Object> me() {
        RbacPrincipal p = RbacFilter.currentPrincipal();
        if (p == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }
        return Map.of("username", p.username(), "role", p.role(),
                "level", p.level() == null ? "" : p.level());
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) { }
}
