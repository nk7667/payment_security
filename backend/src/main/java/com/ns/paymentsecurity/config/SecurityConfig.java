package com.ns.paymentsecurity.config;

import com.ns.paymentsecurity.security.JwtAuthFilter;
import com.ns.paymentsecurity.security.UserPrincipal;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthFilter jwtAuthFilter)
      throws Exception {
    http
        .csrf(csrf -> csrf.disable())
        .authorizeHttpRequests(auth -> auth
            // 字符串路径在 Servlet 环境下与 /api/auth/login 等匹配更直观；避免仅用 PathPattern 包装时偶发未命中 permitAll
            // /error 需要放开：否则请求体反序列化/校验失败会走 ERROR dispatch，JwtAuthFilter 默认不跑，最终被误判为 401
            .requestMatchers("/error").permitAll()
            .requestMatchers("/api/health", "/api/auth/**").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/products").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/inventory").authenticated()
            .requestMatchers("/api/keys/**").authenticated()
            .anyRequest().authenticated())
        .exceptionHandling(
            ex ->
                ex.authenticationEntryPoint(
                        (request, response, authException) -> writeUnauthorizedJson(response))
                    .accessDeniedHandler(
                        (request, response, accessDeniedException) ->
                            handleAccessDeniedJson(response)))
        .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }

  /**
   * Spring Security 默认对「未登录访问受保护 URL」常返回 403；前端若把 403 当作会话失效会误清 token。已登录用户才返回 403。
   */
  private static void handleAccessDeniedJson(HttpServletResponse response) throws IOException {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (isLoggedInApiUser(auth)) {
      response.setStatus(HttpServletResponse.SC_FORBIDDEN);
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      response.getWriter().write("{\"error\":\"forbidden\"}");
    } else {
      writeUnauthorizedJson(response);
    }
  }

  private static boolean isLoggedInApiUser(Authentication auth) {
    return auth != null
        && auth.isAuthenticated()
        && auth.getPrincipal() instanceof UserPrincipal;
  }

  private static void writeUnauthorizedJson(HttpServletResponse response) throws IOException {
    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.getWriter().write("{\"error\":\"unauthorized\"}");
  }
}

