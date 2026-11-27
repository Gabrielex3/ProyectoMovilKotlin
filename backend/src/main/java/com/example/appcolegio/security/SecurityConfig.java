package com.example.appcolegio.security;

import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
  @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

  @Bean
  org.springframework.security.core.userdetails.UserDetailsService userDetailsService(
      com.example.appcolegio.user.UserRepository users) {
    return username -> users.findByUsername(username)
        .map(user -> org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
            .password(user.getPassword()).roles(user.getRole().name()).build())
        .orElseThrow(() -> new org.springframework.security.core.userdetails.UsernameNotFoundException(
            "Cuenta no encontrada"));
  }

  @Bean SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http.cors(cors -> cors.configurationSource(request -> {
        var config = new org.springframework.web.cors.CorsConfiguration();
        config.setAllowedOriginPatterns(java.util.List.of("http://localhost:*", "http://127.0.0.1:*", "http://10.0.2.2:*"));
        config.setAllowedMethods(java.util.List.of("GET", "POST", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(java.util.List.of("Authorization", "Content-Type"));
        return config;
      }))
      .sessionManagement(session -> session.sessionCreationPolicy(
          org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
      .csrf(csrf -> csrf.disable())
      .authorizeHttpRequests(auth -> auth.requestMatchers("/api/auth/**").permitAll().anyRequest().authenticated())
      .httpBasic(basic -> {});
    return http.build();
  }
}