package com.wuwa.site.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "wuwa.wiki")
public class WikiProperties {
  /**
   * POST endpoint for entry detail.
   */
  private String entryDetailUrl = "https://api.kurobbs.com/wiki/core/catalogue/item/getEntryDetail";

  /**
   * Public wiki item page base (used as source_url hint), e.g. https://wiki.kurobbs.com/mc/item/
   */
  private String itemPageBase = "https://wiki.kurobbs.com/mc/item/";

  private String origin = "https://wiki.kurobbs.com";
  private String referer = "https://wiki.kurobbs.com/";
  private String source = "h5";
  private String wikiType = "9";
  private String devcode = "";
  private String userAgent = "Mozilla/5.0";

  public String getEntryDetailUrl() {
    return entryDetailUrl;
  }

  public void setEntryDetailUrl(String entryDetailUrl) {
    this.entryDetailUrl = entryDetailUrl;
  }

  public String getItemPageBase() {
    return itemPageBase;
  }

  public void setItemPageBase(String itemPageBase) {
    this.itemPageBase = itemPageBase;
  }

  public String getOrigin() {
    return origin;
  }

  public void setOrigin(String origin) {
    this.origin = origin;
  }

  public String getReferer() {
    return referer;
  }

  public void setReferer(String referer) {
    this.referer = referer;
  }

  public String getSource() {
    return source;
  }

  public void setSource(String source) {
    this.source = source;
  }

  public String getWikiType() {
    return wikiType;
  }

  public void setWikiType(String wikiType) {
    this.wikiType = wikiType;
  }

  public String getDevcode() {
    return devcode;
  }

  public void setDevcode(String devcode) {
    this.devcode = devcode;
  }

  public String getUserAgent() {
    return userAgent;
  }

  public void setUserAgent(String userAgent) {
    this.userAgent = userAgent;
  }
}
