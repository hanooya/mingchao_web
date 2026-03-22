package com.wuwa.site.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wuwa.site.config.JwtProperties;
import com.wuwa.site.dto.LoginResponse;
import com.wuwa.site.entity.AdminUser;
import com.wuwa.site.mapper.AdminUserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
  private final AdminUserMapper adminUserMapper;
  private final PasswordEncoder passwordEncoder;
  private final JwtService jwtService;
  private final JwtProperties jwtProperties;

  public AuthService(
    AdminUserMapper adminUserMapper,
    PasswordEncoder passwordEncoder,
    JwtService jwtService,
    JwtProperties jwtProperties
  ) {
    this.adminUserMapper = adminUserMapper;
    this.passwordEncoder = passwordEncoder;
    this.jwtService = jwtService;
    this.jwtProperties = jwtProperties;
  }

  public LoginResponse login(String username, String password) {
    AdminUser admin = adminUserMapper.selectOne(new LambdaQueryWrapper<AdminUser>()
      .eq(AdminUser::getUsername, username)
      .last("limit 1"));
    if (admin == null || !passwordEncoder.matches(password, admin.getPasswordHash())) {
      return null;
    }
    String token = jwtService.generateToken(username);
    return new LoginResponse(token, "Bearer", jwtProperties.getAccessTokenExpirationMinutes() * 60);
  }
}

