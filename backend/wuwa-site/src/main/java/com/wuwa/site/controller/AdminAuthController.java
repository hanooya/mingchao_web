package com.wuwa.site.controller;

import com.wuwa.site.common.ApiResponse;
import com.wuwa.site.dto.LoginRequest;
import com.wuwa.site.dto.LoginResponse;
import com.wuwa.site.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {
  private final AuthService authService;

  public AdminAuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/login")
  public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
    LoginResponse response = authService.login(request.getUsername(), request.getPassword());
    if (response == null) {
      return ApiResponse.fail("用户名或密码错误");
    }
    return ApiResponse.ok(response);
  }
}

