package dev.echodesk.config;

import dev.echodesk.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;
import cn.dev33.satoken.jwt.StpLogicJwtForStateless;
import cn.dev33.satoken.stp.*;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
class SecurityConfig implements WebMvcConfigurer {
  private final String[] origins;
  SecurityConfig(@Value("${ECHO_CORS_ORIGINS:http://127.0.0.1:5173,http://localhost:5173,http://127.0.0.1:5174,http://localhost:5174}") String[] origins) {
    this.origins = origins;
  }
  @Bean StpLogic jwtLogic() { return new StpLogicJwtForStateless(); }

  @Override public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new HandlerInterceptor() {
      @Override public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!CorsUtils.isPreFlightRequest(request)) StpUtil.checkLogin();
        return true;
      }
    })
        .addPathPatterns("/api/**").excludePathPatterns("/api/auth/login");
  }
  @Override public void addCorsMappings(CorsRegistry registry) {
    registry.addMapping("/api/**").allowedOrigins(origins)
        .allowedMethods("GET", "POST", "OPTIONS").allowedHeaders("Authorization", "Content-Type");
  }

  @Bean StpInterface roles(AuthService users) {
    return new StpInterface() {
      @Override public List<String> getPermissionList(Object id, String type) {
        return switch (users.role(id.toString())) {
          case "ADMIN" -> List.of("ticket:write", "knowledge:index");
          case "OPERATOR" -> List.of("ticket:write");
          default -> List.of();
        };
      }
      @Override public List<String> getRoleList(Object id, String type) { return List.of(users.role(id.toString())); }
    };
  }
}
