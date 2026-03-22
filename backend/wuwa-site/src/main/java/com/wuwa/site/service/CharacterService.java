package com.wuwa.site.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wuwa.site.dto.CharacterUpsertRequest;
import com.wuwa.site.entity.Character;
import com.wuwa.site.mapper.CharacterMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
public class CharacterService {
  private final CharacterMapper characterMapper;
  private final StringRedisTemplate redisTemplate;

  public CharacterService(CharacterMapper characterMapper, StringRedisTemplate redisTemplate) {
    this.characterMapper = characterMapper;
    this.redisTemplate = redisTemplate;
  }

  public Page<Character> listPublished(String keyword, Long nationId, Long elementId, Long weaponTypeId, Integer rarity, long page, long size) {
    LambdaQueryWrapper<Character> wrapper = new LambdaQueryWrapper<Character>()
      .eq(Character::getIsPublished, 1)
      .like(StringUtils.hasText(keyword), Character::getNameZh, keyword)
      .eq(nationId != null, Character::getNationId, nationId)
      .eq(elementId != null, Character::getElementId, elementId)
      .eq(weaponTypeId != null, Character::getWeaponTypeId, weaponTypeId)
      .eq(rarity != null, Character::getRarity, rarity)
      .orderByDesc(Character::getUpdatedAt);
    return characterMapper.selectPage(new Page<>(page, size), wrapper);
  }

  public Character getPublishedBySlug(String slug) {
    return characterMapper.selectOne(new LambdaQueryWrapper<Character>()
      .eq(Character::getSlug, slug)
      .eq(Character::getIsPublished, 1)
      .last("limit 1"));
  }

  public Page<Character> listAdmin(String keyword, long page, long size) {
    LambdaQueryWrapper<Character> wrapper = new LambdaQueryWrapper<Character>()
      .like(StringUtils.hasText(keyword), Character::getNameZh, keyword)
      .orderByDesc(Character::getUpdatedAt);
    return characterMapper.selectPage(new Page<>(page, size), wrapper);
  }

  public Character create(CharacterUpsertRequest request) {
    Character character = new Character();
    applyRequest(character, request);
    characterMapper.insert(character);
    clearCharacterCache(character.getSlug());
    return character;
  }

  public Character update(Long id, CharacterUpsertRequest request) {
    Character existed = characterMapper.selectById(id);
    if (existed == null) {
      return null;
    }
    String oldSlug = existed.getSlug();
    applyRequest(existed, request);
    characterMapper.updateById(existed);
    clearCharacterCache(oldSlug);
    clearCharacterCache(existed.getSlug());
    return existed;
  }

  public boolean delete(Long id) {
    Character existed = characterMapper.selectById(id);
    if (existed == null) {
      return false;
    }
    int rows = characterMapper.deleteById(id);
    if (rows > 0) {
      clearCharacterCache(existed.getSlug());
      return true;
    }
    return false;
  }

  public void clearListCachePatterns() {
    try {
      Set<String> keys = redisTemplate.keys("characters:list:*");
      if (keys != null && !keys.isEmpty()) {
        redisTemplate.delete(keys);
      }
    } catch (Exception ignored) {
    }
  }

  /** 清除所有角色详情缓存（列表接口变更后详情页仍可能读到旧 JSON） */
  public void clearDetailCaches() {
    try {
      Set<String> keys = redisTemplate.keys("characters:detail:*");
      if (keys != null && !keys.isEmpty()) {
        redisTemplate.delete(keys);
      }
    } catch (Exception ignored) {
    }
  }

  public String getCache(String key) {
    try {
      return redisTemplate.opsForValue().get(key);
    } catch (Exception ignored) {
      return null;
    }
  }

  public void putCache(String key, String value, long seconds) {
    try {
      redisTemplate.opsForValue().set(key, value, seconds, TimeUnit.SECONDS);
    } catch (Exception ignored) {
    }
  }

  private void applyRequest(Character character, CharacterUpsertRequest request) {
    character.setSlug(request.getSlug());
    character.setNameZh(request.getNameZh());
    character.setNameEn(request.getNameEn());
    character.setRarity(request.getRarity());
    character.setNationId(request.getNationId());
    character.setFactionId(request.getFactionId());
    character.setElementId(request.getElementId());
    character.setWeaponTypeId(request.getWeaponTypeId());
    character.setIntro(request.getIntro());
    character.setProfile(request.getProfile());
    character.setAvatarUrl(request.getAvatarUrl());
    character.setCoverUrl(request.getCoverUrl());
    character.setIsPublished(request.getIsPublished() == null ? 1 : request.getIsPublished());
  }

  private void clearCharacterCache(String slug) {
    try {
      redisTemplate.delete("characters:detail:" + slug);
    } catch (Exception ignored) {
    }
    clearListCachePatterns();
  }
}

