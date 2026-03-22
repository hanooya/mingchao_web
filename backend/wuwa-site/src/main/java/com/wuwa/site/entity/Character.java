package com.wuwa.site.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("characters")
public class Character {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String slug;
  private String nameZh;
  private String nameEn;
  private Integer rarity;
  private Long nationId;
  private Long factionId;
  private Long elementId;
  private Long weaponTypeId;
  private String intro;
  private String profile;
  private String avatarUrl;
  private String coverUrl;
  private Integer isPublished;
  private String sourceUrl;
  private String sourceHash;
  private LocalDateTime lastCrawledAt;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getSlug() { return slug; }
  public void setSlug(String slug) { this.slug = slug; }
  public String getNameZh() { return nameZh; }
  public void setNameZh(String nameZh) { this.nameZh = nameZh; }
  public String getNameEn() { return nameEn; }
  public void setNameEn(String nameEn) { this.nameEn = nameEn; }
  public Integer getRarity() { return rarity; }
  public void setRarity(Integer rarity) { this.rarity = rarity; }
  public Long getNationId() { return nationId; }
  public void setNationId(Long nationId) { this.nationId = nationId; }
  public Long getFactionId() { return factionId; }
  public void setFactionId(Long factionId) { this.factionId = factionId; }
  public Long getElementId() { return elementId; }
  public void setElementId(Long elementId) { this.elementId = elementId; }
  public Long getWeaponTypeId() { return weaponTypeId; }
  public void setWeaponTypeId(Long weaponTypeId) { this.weaponTypeId = weaponTypeId; }
  public String getIntro() { return intro; }
  public void setIntro(String intro) { this.intro = intro; }
  public String getProfile() { return profile; }
  public void setProfile(String profile) { this.profile = profile; }
  public String getAvatarUrl() { return avatarUrl; }
  public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
  public String getCoverUrl() { return coverUrl; }
  public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
  public Integer getIsPublished() { return isPublished; }
  public void setIsPublished(Integer isPublished) { this.isPublished = isPublished; }
  public String getSourceUrl() { return sourceUrl; }
  public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
  public String getSourceHash() { return sourceHash; }
  public void setSourceHash(String sourceHash) { this.sourceHash = sourceHash; }
  public LocalDateTime getLastCrawledAt() { return lastCrawledAt; }
  public void setLastCrawledAt(LocalDateTime lastCrawledAt) { this.lastCrawledAt = lastCrawledAt; }
  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
  public LocalDateTime getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

