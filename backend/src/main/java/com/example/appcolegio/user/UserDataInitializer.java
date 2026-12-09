package com.example.appcolegio.user;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class UserDataInitializer {
  @Bean
  @org.springframework.core.annotation.Order(0)
  CommandLineRunner seedUsers(UserRepository repository, PasswordEncoder encoder) {
    return args -> {
      seedAccount(repository, encoder, "alumno1", Role.ESTUDIANTE);
      seedAccount(repository, encoder, "alumno2", Role.ESTUDIANTE);
      seedAccount(repository, encoder, "alumno3", Role.ESTUDIANTE);
      seedAccount(repository, encoder, "profe1", Role.DOCENTE);
      seedAccount(repository, encoder, "profe2", Role.DOCENTE);
      seedAccount(repository, encoder, "utp1", Role.UTP);
    };
  }

  private void seedAccount(UserRepository repository, PasswordEncoder encoder, String username, Role role) {
    if (repository.findByUsername(username).isEmpty()) {
      repository.save(new User(username, encoder.encode("1234"), role));
    }
  }
}