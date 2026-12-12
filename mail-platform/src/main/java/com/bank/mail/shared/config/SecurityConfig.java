package com.bank.mail.shared.config;

import com.bank.mail.shared.security.RbacFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import static org.springframework.security.config.Customizer.withDefaults;

/**
 * RBAC entry point (§16.6). Modes via {@code app.security.mode}:
 *
 * <ul>
 *   <li><b>builtin</b> (default) — interim GENIUSMAIL RBAC: /auth/login issues an
 *       HMAC token; {@link RbacFilter} resolves it; route rules below enforce roles
 *       MONITORING / SEMI_TECH / TECH / COMPLIANCE / ADMIN / AUDITOR.</li>
 *   <li><b>permit-all</b> — dev/tests, everything open.</li>
 *   <li><b>oauth2</b> — external IdP / RBAC product later (JWT resource server).</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    private final AppProperties props;
    private final RbacFilter rbacFilter;

    public SecurityConfig(AppProperties props, RbacFilter rbacFilter) {
        this.props = props;
        this.rbacFilter = rbacFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())                 // stateless token API
            .cors(withDefaults())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (props.getSecurity().isPermitAll()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        if ("oauth2".equals(props.getSecurity().getMode())) {
            http.authorizeHttpRequests(auth -> auth
                    .requestMatchers("/actuator/health/**", "/api/webhook/**").permitAll()
                    .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(withDefaults()));
            return http.build();
        }

        // --- builtin RBAC ----------------------------------------------------
        http.addFilterBefore(rbacFilter, UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth
                // public: SPA assets, login, health, Graph webhooks, WebSocket handshake
                .requestMatchers("/", "/index.html", "/favicon.ico", "/assets/**",
                        "/*.js", "/*.css", "/*.ico", "/*.woff2").permitAll()
                .requestMatchers("/api/v1/auth/login", "/error").permitAll()
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/api/webhook/**").permitAll()      // Graph validates by signature
                .requestMatchers("/ws/**").permitAll()

                // admin/compliance surfaces
                .requestMatchers(HttpMethod.POST, "/api/v1/mode/**").hasAnyRole("ADMIN", "COMPLIANCE")
                .requestMatchers(HttpMethod.POST, "/api/v1/policies/**").hasAnyRole("ADMIN", "COMPLIANCE")
                .requestMatchers(HttpMethod.POST, "/api/v1/templates/**").hasAnyRole("ADMIN", "COMPLIANCE")
                .requestMatchers(HttpMethod.POST, "/api/v1/knowledge/**").hasAnyRole("ADMIN", "COMPLIANCE")
                .requestMatchers(HttpMethod.POST, "/api/v1/training-data/run").hasAnyRole("ADMIN", "COMPLIANCE")
                .requestMatchers(HttpMethod.POST, "/api/v1/mailbox/**").hasAnyRole("ADMIN")   // test harness ops
                .requestMatchers(HttpMethod.POST, "/api/v1/tickets/*/erase").hasAnyRole("ADMIN", "COMPLIANCE")
                .requestMatchers("/api/v1/audit/**").hasAnyRole("ADMIN", "COMPLIANCE", "AUDITOR")

                // approver actions (fine-grained level checks live in ApprovalService)
                .requestMatchers(HttpMethod.POST, "/api/v1/tickets/**")
                        .hasAnyRole("MONITORING", "SEMI_TECH", "TECH", "ADMIN")

                .anyRequest().authenticated());
        return http.build();
    }
}
