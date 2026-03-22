package com.wuwa.site.config;

import okhttp3.OkHttpClient;
import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Configuration
public class HttpClientConfig {
  @Bean
  public OkHttpClient okHttpClient() {
    return new OkHttpClient.Builder()
      .connectTimeout(Duration.ofSeconds(10))
      .readTimeout(Duration.ofSeconds(20))
      .cookieJar(new InMemoryCookieJar())
      .build();
  }

  /**
   * Minimal in-memory cookie jar for wiki anti-bot/session cookies (e.g. acw_tc).
   * This is sufficient for single-instance crawler usage.
   */
  static class InMemoryCookieJar implements CookieJar {
    private final Map<String, List<Cookie>> store = new HashMap<>();

    @Override
    public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
      if (cookies == null || cookies.isEmpty()) {
        return;
      }
      store.put(url.host(), new ArrayList<>(cookies));
    }

    @Override
    public List<Cookie> loadForRequest(HttpUrl url) {
      List<Cookie> cookies = store.get(url.host());
      if (cookies == null || cookies.isEmpty()) {
        return List.of();
      }
      List<Cookie> out = new ArrayList<>();
      for (Cookie c : cookies) {
        if (c.expiresAt() < System.currentTimeMillis()) {
          continue;
        }
        out.add(c);
      }
      return out;
    }
  }
}

