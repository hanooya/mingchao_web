package com.wuwa.site.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wuwa.site.common.ApiResponse;
import com.wuwa.site.entity.Character;
import com.wuwa.site.service.CharacterService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/characters")
public class CharacterController {
  private final CharacterService characterService;
  private final ObjectMapper objectMapper;

  public CharacterController(CharacterService characterService, ObjectMapper objectMapper) {
    this.characterService = characterService;
    this.objectMapper = objectMapper;
  }

  @GetMapping
  public ApiResponse<Map<String, Object>> list(
    @RequestParam(required = false) String keyword,
    @RequestParam(required = false) Long nationId,
    @RequestParam(required = false) Long elementId,
    @RequestParam(required = false) Long weaponTypeId,
    @RequestParam(required = false) Integer rarity,
    @RequestParam(defaultValue = "1") long page,
    @RequestParam(defaultValue = "12") long size
  ) throws JsonProcessingException {
    String cacheKey = String.format("characters:list:%s:%s:%s:%s:%s:%d:%d",
      safe(keyword), safe(nationId), safe(elementId), safe(weaponTypeId), safe(rarity), page, size);
    String cached = characterService.getCache(cacheKey);
    if (cached != null) {
      Map<String, Object> data = objectMapper.readValue(cached, Map.class);
      return ApiResponse.ok(data);
    }

    Page<Character> result = characterService.listPublished(keyword, nationId, elementId, weaponTypeId, rarity, page, size);
    Map<String, Object> data = toPageMap(result);
    characterService.putCache(cacheKey, objectMapper.writeValueAsString(data), 60);
    return ApiResponse.ok(data);
  }

  @GetMapping("/{slug}")
  public ApiResponse<Character> detail(@PathVariable String slug) throws JsonProcessingException {
    String cacheKey = "characters:detail:" + slug;
    String cached = characterService.getCache(cacheKey);
    if (cached != null) {
      return ApiResponse.ok(objectMapper.readValue(cached, Character.class));
    }
    Character character = characterService.getPublishedBySlug(slug);
    if (character == null) {
      return ApiResponse.fail("角色不存在");
    }
    characterService.putCache(cacheKey, objectMapper.writeValueAsString(character), 300);
    return ApiResponse.ok(character);
  }

  private String safe(Object value) {
    return value == null ? "null" : value.toString();
  }

  private Map<String, Object> toPageMap(Page<Character> page) {
    Map<String, Object> map = new HashMap<>();
    map.put("records", page.getRecords());
    map.put("total", page.getTotal());
    map.put("current", page.getCurrent());
    map.put("size", page.getSize());
    return map;
  }
}

