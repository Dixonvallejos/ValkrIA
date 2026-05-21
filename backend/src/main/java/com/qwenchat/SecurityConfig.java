package com.qwenchat;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Configuration
public class SecurityConfig {

    private final String tenantId;
    private final String postLogoutRedirectUri;

    public SecurityConfig(
            @Value("${entra.tenant-id}") String tenantId,
            @Value("${entra.post-logout-redirect-uri}") String postLogoutRedirectUri
    ) {
        this.tenantId = tenantId;
        this.postLogoutRedirectUri = postLogoutRedirectUri;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/images/**", "/favicon.ico", "/error").permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2Login(oauth -> oauth
                        .defaultSuccessUrl("/", true)
                )
                .logout(logout -> logout
                        .logoutSuccessHandler(entraLogoutSuccessHandler())
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                );

        return http.build();
    }

    @Bean
    LogoutSuccessHandler entraLogoutSuccessHandler() {
        return (HttpServletRequest request, HttpServletResponse response, Authentication authentication) -> {
            String logoutUrl = UriComponentsBuilder
                    .fromUriString("https://login.microsoftonline.com/{tenantId}/oauth2/v2.0/logout")
                    .queryParam("post_logout_redirect_uri", postLogoutRedirectUri)
                    .buildAndExpand(tenantId)
                    .encode(StandardCharsets.UTF_8)
                    .toUriString();

            redirect(response, logoutUrl);
        };
    }

    private void redirect(HttpServletResponse response, String logoutUrl) throws IOException {
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", logoutUrl);
    }
}
