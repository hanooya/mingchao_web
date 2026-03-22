package com.wuwa.site.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class CharacterUpsertRequest {
  @NotBlank
  private String slug;
  @NotBlank
  private String nameZh;
  private String nameEn;
  @NotNull
  private Integer rarity;
  private Long nationId;
  private Long factionId;
  @NotNull
  private Long elementId;
  @NotNull
  private Long weaponTypeId;
  private String intro;
  private String profile;
  private String avatarUrl;
  private String coverUrl;
  private Integer isPublished = 1;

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
}

