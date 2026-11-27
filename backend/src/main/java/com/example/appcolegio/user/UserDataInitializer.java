package com.example.appcolegio.user;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class UserDataInitializer {
  @Bean CommandLineRunner seedUsers(UserRepository repository, PasswordEncoder encoder) {
    return args -> {
      if (repository.count() == 0) {
        repository.save(new User("alumno1", encoder.encode("1234"), Role.ESTUDIANTE));
        repository.save(new User("profe1", encoder.encode("1234"), Role.DOCENTE));
        repository.save(new User("utp1", encoder.encode("1234"), Role.UTP));
      }
    };
  }
}