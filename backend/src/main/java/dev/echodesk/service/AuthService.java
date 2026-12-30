package dev.echodesk.service;

import cn.dev33.satoken.stp.StpUtil;
import dev.echodesk.mapper.UserMapper;
import dev.echodesk.model.Domain.UserAccount;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService implements ApplicationRunner {
  public record Session(String username, String role, String token) {}

  private final UserMapper users;
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
  private final String adminPassword;
  private final String viewerPassword;

  AuthService(UserMapper users, @Value("${ECHO_ADMIN_PASSWORD:}") String adminPassword,
              @Value("${ECHO_VIEWER_PASSWORD:}") String viewerPassword) {
    this.users = users;
    this.adminPassword = adminPassword;
    this.viewerPassword = viewerPassword;
  }

  @Override
  public void run(ApplicationArguments args) {
    seed("admin", adminPassword, "ADMIN");
    seed("viewer", viewerPassword, "VIEWER");
  }

  private void seed(String username, String password, String role) {
    if (!password.isBlank() && users.findByUsername(username) == null) {
      users.insert(new UserAccount(username, encoder.encode(password), role));
    }
  }

  public String role(String username) {
    UserAccount user = users.findByUsername(username);
    return user == null ? "NONE" : user.role();
  }

  public Session login(String username, String password) {
    if (username == null || password == null || username.length() > 40 || password.length() > 72) {
      throw denied();
    }
    UserAccount user = users.findByUsername(username);
    if (user == null || !encoder.matches(password, user.passwordHash())) throw denied();

    StpUtil.login(user.username());
    return new Session(user.username(), user.role(), StpUtil.getTokenValue());
  }

  public Session currentSession() {
    String username = StpUtil.getLoginIdAsString();
    return new Session(username, role(username), null);
  }

  private static ResponseStatusException denied() {
    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
  }
}
