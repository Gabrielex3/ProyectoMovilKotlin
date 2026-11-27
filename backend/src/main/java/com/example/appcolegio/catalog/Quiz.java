package com.example.appcolegio.catalog;
import jakarta.persistence.*; import lombok.*;
@Entity @Getter @Setter @NoArgsConstructor
public class Quiz { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @Column(nullable=false) String title; @ManyToOne(optional=false) Subject subject; @Column(nullable=false) int maxAttempts=3; @Column(nullable=false) boolean authorized; public Quiz(String title,Subject subject){this.title=title;this.subject=subject;} }