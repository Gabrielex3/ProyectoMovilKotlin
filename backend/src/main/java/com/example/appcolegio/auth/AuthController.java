package com.example.appcolegio.auth;

import com.example.appcolegio.user.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/auth")
public class AuthController {
  private final UserRepository users; private final PasswordEncoder encoder;
  public AuthController(UserRepository users, PasswordEncoder encoder) { this.users=users; this.encoder=encoder; }
  public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
  public record LoginResponse(Long id, String username, String role) {}
  @PostMapping("/login") public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
    return users.findByUsername(request.username())
      .filter(u -> encoder.matches(request.password(), u.getPassword()))
      .map(u -> ResponseEntity.ok(new LoginResponse(u.getId(), u.getUsername(), u.getRole().name())))
      .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
  }
}