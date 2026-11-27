package com.example.appcolegio.activity;
import jakarta.persistence.*; import lombok.*; import java.time.Instant;
@Entity @Getter @Setter @NoArgsConstructor
public class Attempt { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @Column(nullable=false) String username; @Column(nullable=false) Long quizId; @Column(nullable=false) int score; @Column(nullable=false) Instant createdAt=Instant.now(); public Attempt(String u,Long q,int s){username=u;quizId=q;score=s;} }