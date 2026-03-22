package com.wuwa.site.service;

import com.wuwa.site.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
  private final JwtProperties jwtProperties;

  public JwtService(JwtProperties jwtProperties) {
    this.jwtProperties = jwtProperties;
  }

  public String generateToken(String username) {
    Instant now = Instant.now();
    Instant exp = now.plusSeconds(jwtProperties.getAccessTokenExpirationMinutes() * 60);
    return Jwts.builder()
      .subject(username)
      .issuedAt(Date.from(now))
      .expiration(Date.from(exp))
      .signWith(Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8)))
      .compact();
  }

  public String parseUsername(String token) {
    Claims claims = Jwts.parser()
      .verifyWith(Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8)))
      .build()
      .parseSignedClaims(token)
      .getPayload();
    return claims.getSubject();
  }
}

