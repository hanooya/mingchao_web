package com.wuwa.site.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wuwa.site.common.ApiResponse;
import com.wuwa.site.dto.CharacterUpsertRequest;
import com.wuwa.site.entity.Character;
import com.wuwa.site.service.CharacterService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/characters")
public class AdminCharacterController {
  private final CharacterService characterService;

  public AdminCharacterController(CharacterService characterService) {
    this.characterService = characterService;
  }

  @GetMapping
  public ApiResponse<Map<String, Object>> list(
    @RequestParam(required = false) String keyword,
    @RequestParam(defaultValue = "1") long page,
    @RequestParam(defaultValue = "20") long size
  ) {
    Page<Character> result = characterService.listAdmin(keyword, page, size);
    Map<String, Object> data = new HashMap<>();
    data.put("records", result.getRecords());
    data.put("total", result.getTotal());
    data.put("current", result.getCurrent());
    data.put("size", result.getSize());
    return ApiResponse.ok(data);
  }

  @PostMapping
  public ApiResponse<Character> create(@Valid @RequestBody CharacterUpsertRequest request) {
    return ApiResponse.ok(characterService.create(request));
  }

  @PutMapping("/{id}")
  public ApiResponse<Character> update(@PathVariable Long id, @Valid @RequestBody CharacterUpsertRequest request) {
    Character updated = characterService.update(id, request);
    if (updated == null) {
      return ApiResponse.fail("角色不存在");
    }
    return ApiResponse.ok(updated);
  }

  @DeleteMapping("/{id}")
  public ApiResponse<Boolean> delete(@PathVariable Long id) {
    return ApiResponse.ok(characterService.delete(id));
  }
}

