package dev.echodesk.controller;

import dev.echodesk.service.AuthService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  public record Login(String username, String password) {}

  private final AuthService auth;

  public AuthController(AuthService auth) {
    this.auth = auth;
  }

  @PostMapping("/login")
  public AuthService.Session login(@RequestBody Login request) {
    return auth.login(request.username(), request.password());
  }

  @GetMapping("/me")
  public AuthService.Session me() {
    return auth.currentSession();
  }
}
