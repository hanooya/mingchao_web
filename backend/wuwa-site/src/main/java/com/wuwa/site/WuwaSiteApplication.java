package com.wuwa.site;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@MapperScan("com.wuwa.site.mapper")
@EnableAsync
public class WuwaSiteApplication {
  public static void main(String[] args) {
    SpringApplication.run(WuwaSiteApplication.class, args);
  }
}

