package com.wuwa.site.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wuwa.site.entity.AdminUser;
import com.wuwa.site.mapper.AdminUserMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminInitializer implements CommandLineRunner {
  private final AdminUserMapper adminUserMapper;
  private final PasswordEncoder passwordEncoder;
  private final AdminProperties adminProperties;

  public AdminInitializer(
    AdminUserMapper adminUserMapper,
    PasswordEncoder passwordEncoder,
    AdminProperties adminProperties
  ) {
    this.adminUserMapper = adminUserMapper;
    this.passwordEncoder = passwordEncoder;
    this.adminProperties = adminProperties;
  }

  @Override
  public void run(String... args) {
    Long count = adminUserMapper.selectCount(new LambdaQueryWrapper<AdminUser>()
      .eq(AdminUser::getUsername, adminProperties.getUsername()));
    if (count != null && count == 0) {
      AdminUser user = new AdminUser();
      user.setUsername(adminProperties.getUsername());
      user.setPasswordHash(passwordEncoder.encode(adminProperties.getPassword()));
      adminUserMapper.insert(user);
    }
  }
}

