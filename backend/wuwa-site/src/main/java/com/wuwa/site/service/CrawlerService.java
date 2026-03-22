package com.wuwa.site.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wuwa.site.config.WikiProperties;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.FormBody;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CrawlerService {
  private static final Pattern INITIAL_PATTERN = Pattern.compile("window\\.__INITIAL__\\s*=\\s*(\\{.*?\\})\\s*(?:;|window\\.__CURRENTLOCALE__)", Pattern.DOTALL);
  private static final Pattern HTTP_JSON_PATTERN = Pattern.compile("https?://[^\"'\\\\\\s]+\\.json");
  private static final Pattern REL_JSON_PATTERN = Pattern.compile("/[^\"'\\\\\\s]+\\.json");
  private static final Pattern NAME_PATTERN = Pattern.compile("^[\\u4e00-\\u9fa5A-Za-z]{2,12}$");

  private final OkHttpClient okHttpClient;
  private final JdbcTemplate jdbcTemplate;
  private final ObjectMapper objectMapper;
  private final WikiProperties wikiProperties;
  private final CharacterService characterService;
  /** 自注入代理，用于触发 {@link Async}（同步跑采集会超过前端 HTTP 超时，导致按钮「没反应」） */
  private final CrawlerService crawlSelf;

  @Value("${wuwa.crawler.main-menu-relaxed-titles:true}")
  private boolean mainMenuRelaxedTitles;

  public CrawlerService(
    OkHttpClient okHttpClient,
    JdbcTemplate jdbcTemplate,
    ObjectMapper objectMapper,
    WikiProperties wikiProperties,
    CharacterService characterService,
    @Lazy CrawlerService crawlSelf
  ) {
    this.okHttpClient = okHttpClient;
    this.jdbcTemplate = jdbcTemplate;
    this.objectMapper = objectMapper;
    this.wikiProperties = wikiProperties;
    this.characterService = characterService;
    this.crawlSelf = crawlSelf;
  }

  /**
   * 创建任务并立即返回；实际抓取在后台线程执行，避免管理端请求 10s 超时。
   */
  public Long run(String mode) {
    long jobId = IdWorker.getId();
    jdbcTemplate.update("INSERT INTO crawl_jobs (id, mode, status, started_at) VALUES (?, ?, ?, ?)",
      jobId, mode, "running", LocalDateTime.now());
    crawlSelf.executeCrawlJob(jobId, mode);
    return jobId;
  }

  @Async
  public void executeCrawlJob(long jobId, String mode) {
    try {
      MainMenuCrawlOutcome outcome = crawlFromMainMenu(jobId, mode);
      characterService.clearListCachePatterns();
      characterService.clearDetailCaches();
      String summary = "Crawler completed. upserted=" + outcome.upserted()
        + ", candidates=" + outcome.totalCandidates();
      if (outcome.skippedUnchanged() > 0) {
        summary += ", skipped_unchanged=" + outcome.skippedUnchanged();
      }
      if (outcome.emptyNameSkipped() > 0) {
        summary += ", empty_name_skipped=" + outcome.emptyNameSkipped();
      }
      jdbcTemplate.update("UPDATE crawl_jobs SET status = ?, finished_at = ?, summary = ? WHERE id = ?",
        "success", LocalDateTime.now(), summary, jobId);
    } catch (Exception ex) {
      log(jobId, "error", ex.getMessage());
      jdbcTemplate.update("UPDATE crawl_jobs SET status = ?, finished_at = ?, summary = ? WHERE id = ?",
        "failed", LocalDateTime.now(), ex.getMessage(), jobId);
    }
  }

  /**
   * 官网 MainMenu 里文章标题格式会变：原先要求同时含「档案公开」「介绍」，若改版会导致 0 条候选、只有日志没有新角色。
   */
  private boolean isCharacterArticleTitle(String title) {
    if (!StringUtils.hasText(title) || !title.contains("介绍")) {
      return false;
    }
    if (!mainMenuRelaxedTitles) {
      return title.contains("档案公开");
    }
    if (title.contains("档案公开")) {
      return true;
    }
    if (title.contains("档案")) {
      return true;
    }
    if (title.contains("共鸣者") || title.contains("角色")) {
      return true;
    }
    return false;
  }

  private String sampleArticleTitlesForLog(JsonNode articles, int max) {
    StringBuilder sb = new StringBuilder();
    int n = 0;
    for (JsonNode a : articles) {
      if (n >= max) {
        break;
      }
      String t = a.path("articleTitle").asText(null);
      if (StringUtils.hasText(t)) {
        if (n > 0) {
          sb.append(" | ");
        }
        sb.append(t.length() > 48 ? t.substring(0, 48) + "…" : t);
        n++;
      }
    }
    return sb.length() == 0 ? "(no titles)" : sb.toString();
  }

  private String extractCharacterNameFromTitle(String articleTitle, Pattern titlePattern, Pattern simpleArticleTitleNamePattern) {
    if (!StringUtils.hasText(articleTitle)) {
      return null;
    }
    Matcher mt = simpleArticleTitleNamePattern.matcher(articleTitle);
    if (mt.find()) {
      return mt.group(1).trim();
    }
    Matcher mt2 = titlePattern.matcher(articleTitle);
    if (mt2.find()) {
      return mt2.group(1).trim();
    }
    String t = articleTitle.replace("介绍", "").trim();
    for (String sep : new String[]{"——", "|", "｜"}) {
      int idx = t.lastIndexOf(sep);
      if (idx >= 0 && idx < t.length() - 1) {
        String tail = t.substring(idx + sep.length()).trim();
        if (StringUtils.hasText(tail) && tail.length() <= 20 && NAME_PATTERN.matcher(tail).matches()) {
          return tail;
        }
      }
    }
    return null;
  }

  private record MainMenuCrawlOutcome(int upserted, int skippedUnchanged, int totalCandidates, int emptyNameSkipped) {}

  private MainMenuCrawlOutcome crawlFromMainMenu(Long jobId, String mode) throws Exception {
    String apiPrefix = "https://media-cdn-mingchao.kurogame.com/akiwebsite/website2.0/json/G152/zh";
    String mainMenuUrl = apiPrefix + "/MainMenu.json?t=" + System.currentTimeMillis();

    String mainMenuJson = fetchText(mainMenuUrl);
    JsonNode root = objectMapper.readTree(mainMenuJson);
    JsonNode articles = root.get("article");
    if (articles == null || !articles.isArray()) {
      log(jobId, "error", "MainMenu.json article array not found");
      return new MainMenuCrawlOutcome(0, 0, 0, 0);
    }

    Pattern titlePattern = Pattern.compile("档案公开\\s*\\|\\s*.+?——\\s*(.+?)介绍");
    Pattern simpleArticleTitleNamePattern = Pattern.compile(".*?——\\s*(.+?)介绍");
    int upserted = 0;
    int skippedUnchanged = 0;
    int emptyNameSkipped = 0;

    int totalCandidates = 0;
    for (JsonNode a : articles) {
      String title = a.path("articleTitle").asText(null);
      if (!StringUtils.hasText(title)) {
        continue;
      }

      if (!isCharacterArticleTitle(title)) {
        continue;
      }

      long articleId = a.path("articleId").asLong(0);
      if (articleId <= 0) {
        continue;
      }

      // First try to derive name from MainMenu title; later re-derive from article JSON title.
      String nameZh = extractCharacterNameFromTitle(title, titlePattern, simpleArticleTitleNamePattern);
      if (!StringUtils.hasText(nameZh)) {
        String fallback = title.replace("介绍", "");
        int idx = fallback.lastIndexOf("——");
        if (idx >= 0) {
          fallback = fallback.substring(idx + 2);
        }
        nameZh = fallback.trim();
      }

      totalCandidates++;
      String articleUrl = apiPrefix + "/article/" + articleId + ".json";
      try {
        String articleJson = fetchText(articleUrl);
        JsonNode articleRoot = objectMapper.readTree(articleJson);
        String articleContentHtml = articleRoot.path("articleContent").asText("");
        String articleTitle = articleRoot.path("articleTitle").asText(title);

        String derived = extractCharacterNameFromTitle(articleTitle, titlePattern, simpleArticleTitleNamePattern);
        if (StringUtils.hasText(derived)) {
          nameZh = derived;
        }

        if (!StringUtils.hasText(nameZh)) {
          emptyNameSkipped++;
          log(jobId, "warn", "Empty name after parse articleId=" + articleId + " title=" + articleTitle);
          continue;
        }

        String profileText = Jsoup.parse(articleContentHtml).text();
        profileText = profileText == null ? "" : profileText.replaceAll("\\s+", " ").trim();
        String intro = profileText.length() > 220 ? profileText.substring(0, 220) : profileText;

        CharacterPayload payload = new CharacterPayload();
        payload.nameZh = nameZh;
        payload.slug = buildSlug(nameZh);
        assignAvatarAndCoverFromArticleHtml(articleContentHtml, payload);
        payload.intro = intro;
        payload.profile = profileText;
        payload.rarity = 5; // 未从该接口拿到星级信息，先默认；后续可再从详情接口补齐
        payload.elementName = "unknown";
        payload.weaponName = "unknown";
        payload.nationName = "unknown";
        payload.sourceUrl = articleUrl;
        payload.sourceHash = DigestUtils.md5DigestAsHex(articleContentHtml.getBytes(StandardCharsets.UTF_8));

        if ("incremental".equalsIgnoreCase(mode)) {
          List<String> existingHashes = jdbcTemplate.queryForList(
            "SELECT source_hash FROM characters WHERE slug = ? LIMIT 1",
            String.class,
            payload.slug
          );
          if (!existingHashes.isEmpty()
            && StringUtils.hasText(payload.sourceHash)
            && payload.sourceHash.equals(existingHashes.get(0))) {
            skippedUnchanged++;
            continue;
          }
        }

        if (upsertCharacter(payload)) {
          upserted++;
        }
      } catch (Exception e) {
        log(jobId, "warn", "Parse articleId=" + articleId + " failed: " + e.getMessage());
      }
    }

    log(jobId, "info", "MainMenu: candidates=" + totalCandidates + ", upserted=" + upserted
      + ", skipped_unchanged=" + skippedUnchanged + ", empty_name_skipped=" + emptyNameSkipped);
    if (totalCandidates == 0) {
      log(jobId, "warn", "No articles matched character title rules. Sample articleTitle from MainMenu: "
        + sampleArticleTitlesForLog(articles, 10));
    }
    return new MainMenuCrawlOutcome(upserted, skippedUnchanged, totalCandidates, emptyNameSkipped);
  }

  public String fetchWikiEntryDetailRaw(String entryId) throws Exception {
    // Based on the observed browser request:
    // POST https://api.kurobbs.com/wiki/core/catalogue/item/getEntryDetail
    // Content-Type: application/x-www-form-urlencoded;charset=UTF-8
    // Body: id=<entryId>
    Request.Builder b = new Request.Builder()
      .url(wikiProperties.getEntryDetailUrl())
      .post(new FormBody.Builder()
        .add("id", entryId)
        .build())
      .header("Accept", "application/json, text/plain, */*")
      .header("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
      .header("User-Agent", wikiProperties.getUserAgent());

    if (StringUtils.hasText(wikiProperties.getOrigin())) {
      b.header("Origin", wikiProperties.getOrigin());
    }
    if (StringUtils.hasText(wikiProperties.getReferer())) {
      b.header("Referer", wikiProperties.getReferer());
    }
    if (StringUtils.hasText(wikiProperties.getSource())) {
      b.header("source", wikiProperties.getSource());
    }
    if (StringUtils.hasText(wikiProperties.getWikiType())) {
      b.header("wiki_type", wikiProperties.getWikiType());
    }
    if (StringUtils.hasText(wikiProperties.getDevcode())) {
      b.header("devcode", wikiProperties.getDevcode());
    }

    Request request = b.build();

    try (Response response = okHttpClient.newCall(request).execute()) {
      if (response.body() == null) {
        return "";
      }
      // This endpoint returns JSON; OkHttp can pick charset from headers when present.
      String text = response.body().string();
      return fixMojibakeIfNeeded(text);
    }
  }

  /**
   * Fetch wiki entry detail, parse structured fields, and upsert into DB.
   *
   * @param entryId wiki entry id (stringified long)
   * @param slugOverride optional slug to match existing row; if blank, derived from wiki name
   */
  public Map<String, Object> importWikiEntry(String entryId, String slugOverride) throws Exception {
    String raw = fetchWikiEntryDetailRaw(entryId);
    JsonNode root = objectMapper.readTree(raw);

    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("entryId", entryId);
    summary.put("success", root.path("success").asBoolean(false));
    summary.put("code", root.path("code").asInt(0));

    if (!root.path("success").asBoolean(false) || root.path("code").asInt(0) != 200) {
      summary.put("imported", false);
      summary.put("reason", "wiki api not successful: " + root.path("msg").asText(""));
      return summary;
    }

    JsonNode data = root.get("data");
    if (data == null || data.isNull()) {
      summary.put("imported", false);
      summary.put("reason", "missing data");
      return summary;
    }

    WikiParsed parsed = parseWikiEntry(data);
    CharacterPayload payload = parsed.payload;
    payload.wikiEntryId = entryId;
    payload.wikiRawJson = raw;
    payload.sourceHash = DigestUtils.md5DigestAsHex(raw.getBytes(StandardCharsets.UTF_8));

    if (StringUtils.hasText(slugOverride)) {
      payload.slug = slugOverride.trim();
    } else if (!StringUtils.hasText(payload.slug)) {
      payload.slug = buildSlug(payload.nameZh);
    }

    if (!StringUtils.hasText(payload.elementName)) {
      payload.elementName = "unknown";
    }
    if (!StringUtils.hasText(payload.weaponName)) {
      payload.weaponName = "unknown";
    }
    if (!StringUtils.hasText(payload.nationName)) {
      payload.nationName = "unknown";
    }
    if (payload.rarity == null || payload.rarity <= 0) {
      payload.rarity = 5;
    }

    Long characterId = findCharacterIdForWiki(payload.wikiEntryId, payload.slug, payload.nameZh);
    if (characterId == null) {
      insertCharacterWiki(payload);
      characterId = findCharacterIdForWiki(payload.wikiEntryId, payload.slug, payload.nameZh);
    } else {
      mergeWikiIntoCharacter(characterId, payload);
    }

    if (characterId == null) {
      summary.put("imported", false);
      summary.put("reason", "failed to resolve character id after upsert");
      return summary;
    }

    replaceWikiDerivedSkills(characterId, parsed.skillTabs);
    replaceWikiVoices(characterId, parsed.voices);
    replaceWikiImages(characterId, parsed.images);

    summary.put("imported", true);
    summary.put("characterId", characterId);
    summary.put("slug", payload.slug);
    summary.put("nameZh", payload.nameZh);
    summary.put("skillsUpserted", parsed.skillTabs.stream().mapToInt(t -> t.blocks.size()).sum());
    summary.put("voicesUpserted", parsed.voices.size());
    summary.put("imagesUpserted", parsed.images.size());

    characterService.clearListCachePatterns();
    characterService.clearDetailCaches();
    return summary;
  }

  private Long findCharacterIdForWiki(String wikiEntryId, String slug, String nameZh) {
    // `wiki_entry_id/wiki_raw_json` 可能尚未通过 Flyway 落库（例如你为了联调临时跳过 Flyway）。
    // 为了让“技能/语音/图片”先能导入，这里对缺列做兼容。
    boolean hasWikiEntryId = columnExists("characters", "wiki_entry_id");
    if (hasWikiEntryId && StringUtils.hasText(wikiEntryId)) {
      List<Long> ids = jdbcTemplate.queryForList(
        "SELECT id FROM characters WHERE wiki_entry_id = ? LIMIT 1",
        Long.class,
        wikiEntryId
      );
      if (!ids.isEmpty()) {
        return ids.get(0);
      }
    }
    if (StringUtils.hasText(slug)) {
      List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM characters WHERE slug = ? LIMIT 1", Long.class, slug);
      if (!ids.isEmpty()) {
        return ids.get(0);
      }
    }
    if (StringUtils.hasText(nameZh)) {
      List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM characters WHERE name_zh = ? LIMIT 1", Long.class, nameZh);
      if (!ids.isEmpty()) {
        return ids.get(0);
      }
    }
    return null;
  }

  private void insertCharacterWiki(CharacterPayload p) {
    Long elementId = ensureDict("dict_elements", normalizeDictCode(p.elementName, "unknown"), normalizeName(p.elementName, "未知"));
    Long weaponId = ensureDict("dict_weapon_types", normalizeDictCode(p.weaponName, "unknown"), normalizeName(p.weaponName, "未知"));
    Long nationId = ensureDict("dict_nations", normalizeDictCode(p.nationName, "unknown"), normalizeName(p.nationName, "未知"));

    boolean hasWikiEntryId = columnExists("characters", "wiki_entry_id");
    boolean hasWikiRawJson = columnExists("characters", "wiki_raw_json");

    if (hasWikiEntryId && hasWikiRawJson) {
      jdbcTemplate.update(
        "INSERT INTO characters (slug, name_zh, name_en, rarity, nation_id, element_id, weapon_type_id, intro, profile, avatar_url, cover_url, is_published, source_url, source_hash, wiki_entry_id, wiki_raw_json, last_crawled_at) "
          + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?, ?, ?, NOW())",
        p.slug,
        p.nameZh,
        p.nameEn,
        p.rarity,
        nationId,
        elementId,
        weaponId,
        p.intro,
        p.profile,
        p.avatarUrl,
        p.coverUrl,
        p.sourceUrl,
        p.sourceHash,
        p.wikiEntryId,
        p.wikiRawJson
      );
      return;
    }

    // Fallback: 不写 wiki 字段（保证导入技能/语音/图片可跑通）。
    jdbcTemplate.update(
      "INSERT INTO characters (slug, name_zh, name_en, rarity, nation_id, element_id, weapon_type_id, intro, profile, avatar_url, cover_url, is_published, source_url, source_hash, last_crawled_at) "
        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?, NOW())",
      p.slug,
      p.nameZh,
      p.nameEn,
      p.rarity,
      nationId,
      elementId,
      weaponId,
      p.intro,
      p.profile,
      p.avatarUrl,
      p.coverUrl,
      p.sourceUrl,
      p.sourceHash
    );
  }

  private void mergeWikiIntoCharacter(long characterId, CharacterPayload p) {
    Long elementId = ensureDict("dict_elements", normalizeDictCode(p.elementName, "unknown"), normalizeName(p.elementName, "未知"));
    Long weaponId = ensureDict("dict_weapon_types", normalizeDictCode(p.weaponName, "unknown"), normalizeName(p.weaponName, "未知"));
    Long nationId = ensureDict("dict_nations", normalizeDictCode(p.nationName, "unknown"), normalizeName(p.nationName, "未知"));

    String existingProfile = jdbcTemplate.queryForObject("SELECT profile FROM characters WHERE id = ?", String.class, characterId);
    String mergedProfile = mergeTextPreferLonger(existingProfile, p.profile);

    Integer existingRarity = jdbcTemplate.queryForObject("SELECT rarity FROM characters WHERE id = ?", Integer.class, characterId);
    int rarityToStore = existingRarity != null && existingRarity > 0 ? existingRarity : (p.rarity == null ? 5 : p.rarity);

    boolean hasWikiEntryId = columnExists("characters", "wiki_entry_id");
    boolean hasWikiRawJson = columnExists("characters", "wiki_raw_json");

    if (hasWikiEntryId && hasWikiRawJson) {
      jdbcTemplate.update(
        "UPDATE characters SET "
          + "name_zh=?, name_en=COALESCE(?, name_en), "
          + "rarity=?, nation_id=?, element_id=?, weapon_type_id=?, "
          + "intro=?, profile=?, avatar_url=COALESCE(?, avatar_url), cover_url=COALESCE(?, cover_url), "
          + "source_url=?, source_hash=?, wiki_entry_id=?, wiki_raw_json=?, last_crawled_at=NOW() "
          + "WHERE id=?",
        p.nameZh,
        p.nameEn,
        rarityToStore,
        nationId,
        elementId,
        weaponId,
        p.intro,
        mergedProfile,
        p.avatarUrl,
        p.coverUrl,
        p.sourceUrl,
        p.sourceHash,
        p.wikiEntryId,
        p.wikiRawJson,
        characterId
      );
      return;
    }

    // Fallback: 不更新 wiki 字段。
    jdbcTemplate.update(
      "UPDATE characters SET "
        + "name_zh=?, name_en=COALESCE(?, name_en), "
        + "rarity=?, nation_id=?, element_id=?, weapon_type_id=?, "
        + "intro=?, profile=?, avatar_url=COALESCE(?, avatar_url), cover_url=COALESCE(?, cover_url), "
        + "source_url=?, source_hash=?, last_crawled_at=NOW() "
        + "WHERE id=?",
      p.nameZh,
      p.nameEn,
      rarityToStore,
      nationId,
      elementId,
      weaponId,
      p.intro,
      mergedProfile,
      p.avatarUrl,
      p.coverUrl,
      p.sourceUrl,
      p.sourceHash,
      characterId
    );
  }

  private boolean columnExists(String table, String column) {
    Integer count = jdbcTemplate.queryForObject(
      "SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?",
      Integer.class,
      table,
      column
    );
    return count != null && count > 0;
  }

  private String mergeTextPreferLonger(String existing, String incoming) {
    String a = existing == null ? "" : existing.trim();
    String b = incoming == null ? "" : incoming.trim();
    if (!StringUtils.hasText(a)) {
      return b;
    }
    if (!StringUtils.hasText(b)) {
      return a;
    }
    return b.length() > a.length() ? b : a;
  }

  private void replaceWikiDerivedSkills(long characterId, List<WikiSkillTab> tabs) {
    jdbcTemplate.update("DELETE FROM character_skills WHERE character_id = ? AND (type LIKE 'wiki\\_skill\\_%' ESCAPE '\\\\' OR type LIKE 'wiki\\_skill\\_misc\\_%' ESCAPE '\\\\')", characterId);
    if (tabs == null || tabs.isEmpty()) {
      return;
    }

    List<Object[]> batch = new ArrayList<>();
    int sort = 0;
    for (WikiSkillTab tab : tabs) {
      for (WikiSkillBlock block : tab.blocks) {
        String name = truncate(block.name, 64);
        String icon = truncate(block.iconUrl, 512);
        String desc = block.descHtml;
        batch.add(new Object[] {characterId, tab.skillType, name, icon, desc, sort++});
      }
    }

    jdbcTemplate.batchUpdate(
      "INSERT INTO character_skills (character_id, type, name, icon_url, desc_md, sort) VALUES (?, ?, ?, ?, ?, ?)",
      batch
    );
  }

  private void replaceWikiVoices(long characterId, List<WikiVoiceLine> voices) {
    jdbcTemplate.update("DELETE FROM character_skills WHERE character_id = ? AND type = 'voice'", characterId);
    if (voices == null || voices.isEmpty()) {
      return;
    }

    List<Object[]> batch = new ArrayList<>();
    int sort = 0;
    for (WikiVoiceLine v : voices) {
      String name = truncate(v.name, 64);
      String url = truncate(v.playUrl, 512);
      String desc = v.transcript;
      batch.add(new Object[] {characterId, "voice", name, url, desc, sort++});
    }
    jdbcTemplate.batchUpdate(
      "INSERT INTO character_skills (character_id, type, name, icon_url, desc_md, sort) VALUES (?, ?, ?, ?, ?, ?)",
      batch
    );
  }

  private void replaceWikiImages(long characterId, List<WikiImage> images) {
    jdbcTemplate.update("DELETE FROM character_images WHERE character_id = ? AND type LIKE 'wiki\\_img\\_%' ESCAPE '\\\\'", characterId);
    if (images == null || images.isEmpty()) {
      return;
    }

    List<Object[]> batch = new ArrayList<>();
    for (WikiImage img : images) {
      batch.add(new Object[] {characterId, img.type, truncate(img.url, 512), img.sort});
    }
    jdbcTemplate.batchUpdate(
      "INSERT INTO character_images (character_id, type, url, sort) VALUES (?, ?, ?, ?)",
      batch
    );
  }

  private WikiParsed parseWikiEntry(JsonNode data) {
    WikiParsed out = new WikiParsed();
    CharacterPayload p = out.payload;

    String nameZh = data.path("name").asText("").trim();
    String entryId = data.path("id").asText("").trim();

    String itemBase = wikiProperties.getItemPageBase();
    if (!StringUtils.hasText(itemBase)) {
      itemBase = "https://wiki.kurobbs.com/mc/item/";
    }
    if (!itemBase.endsWith("/")) {
      itemBase = itemBase + "/";
    }

    p.nameZh = nameZh;
    p.slug = buildSlug(nameZh);
    p.rarity = 5;
    p.elementName = null;
    p.weaponName = null;
    p.nationName = null;
    p.intro = "";
    p.profile = "";
    p.avatarUrl = null;
    p.coverUrl = null;
    p.nameEn = null;
    p.sourceUrl = StringUtils.hasText(entryId) ? (itemBase + entryId) : itemBase;

    JsonNode content = data.path("content");
    JsonNode modules = content.path("modules");
    if (modules.isArray()) {
      for (JsonNode mod : modules) {
        JsonNode comps = mod.path("components");
        if (!comps.isArray()) {
          continue;
        }
        for (JsonNode comp : comps) {
          ingestWikiComponent(comp, out);
        }
      }
    }

    if (!StringUtils.hasText(p.intro) && StringUtils.hasText(p.profile)) {
      p.intro = p.profile.length() > 220 ? p.profile.substring(0, 220) : p.profile;
    }

    return out;
  }

  private void ingestWikiComponent(JsonNode comp, WikiParsed out) {
    if (comp == null || comp.isNull() || !comp.isObject()) {
      return;
    }

    CharacterPayload payload = out.payload;

    String type = comp.path("type").asText("");
    if ("role-component".equals(type)) {
      applyRoleComponent(comp.path("role"), out);
      return;
    }

    if ("tabs-component".equals(type)) {
      String title = comp.path("title").asText("");
      if (containsAny(title, "技能介绍")) {
        parseSkillIntroTabs(comp, out);
      }
      JsonNode tabs = comp.path("tabs");
      if (tabs.isArray()) {
        for (JsonNode tab : tabs) {
          JsonNode innerComps = tab.path("components");
          if (innerComps.isArray()) {
            for (JsonNode inner : innerComps) {
              ingestWikiComponent(inner, out);
            }
          }
        }
      }
      return;
    }

    if ("audio-component".equals(type)) {
      String groupTitle = comp.path("title").asText("");
      JsonNode mediaTabs = comp.path("mediaTabs");
      if (mediaTabs.isArray()) {
        for (JsonNode mt : mediaTabs) {
          String subTitle = mt.path("title").asText("");
          JsonNode mediaList = mt.path("mediaList");
          if (!mediaList.isArray()) {
            continue;
          }
          for (JsonNode m : mediaList) {
            String playUrl = m.path("playUrl").asText("");
            if (!StringUtils.hasText(playUrl)) {
              continue;
            }
            String audioTitle = m.path("audioTitle").asText("").trim();
            String transcript = m.path("content").asText("").trim();
            String name = (StringUtils.hasText(groupTitle) ? (groupTitle + "·") : "")
              + (StringUtils.hasText(subTitle) ? (subTitle + "·") : "")
              + audioTitle;
            out.voices.add(new WikiVoiceLine(name, playUrl, transcript));
          }
        }
      }
      return;
    }

    if ("basic-component".equals(type)) {
      String title = comp.path("title").asText("");
      String html = comp.path("content").asText("");
      if (!StringUtils.hasText(html)) {
        return;
      }
      String text = Jsoup.parse(html).text();
      text = text == null ? "" : text.replaceAll("\\s+", " ").trim();
      if (!StringUtils.hasText(text)) {
        return;
      }
      if (containsAny(title, "更多信息", "角色信息", "基础信息")) {
        payload.profile = mergeTextPreferLonger(payload.profile, text);
      }
    }
  }

  private void applyRoleComponent(JsonNode role, WikiParsed out) {
    CharacterPayload payload = out.payload;
    if (role == null || role.isNull() || !role.isObject()) {
      return;
    }

    String subtitle = role.path("subtitle").asText("").trim();
    if (StringUtils.hasText(subtitle)) {
      payload.nameEn = subtitle;
    }

    String desc = role.path("roleDescription").asText("").trim();
    if (StringUtils.hasText(desc)) {
      payload.profile = mergeTextPreferLonger(payload.profile, desc);
    }

    JsonNode info = role.path("info");
    if (info.isArray()) {
      for (JsonNode it : info) {
        String line = it.path("text").asText("").trim();
        inferElementWeaponNationFromInfoLine(line, payload);
      }
    }

    JsonNode figures = role.path("figures");
    if (figures.isArray()) {
      int sort = 0;
      for (JsonNode fig : figures) {
        String figName = fig.path("name").asText("").trim();
        String url = fig.path("url").asText("").trim();
        String vUrl = fig.path("verticalFigureUrl").asText("").trim();

        if (StringUtils.hasText(url)) {
          out.images.add(new WikiImage("wiki_img_figure_" + safeTypeSuffix(figName), url, sort++));
        }
        if (StringUtils.hasText(vUrl)) {
          out.images.add(new WikiImage("wiki_img_figure_v_" + safeTypeSuffix(figName), vUrl, sort++));
        }

        if (containsAny(figName, "头像") && StringUtils.hasText(url) && !StringUtils.hasText(payload.avatarUrl)) {
          payload.avatarUrl = url;
        }
        if ((containsAny(figName, "立绘") || containsAny(figName, "全身")) && StringUtils.hasText(vUrl) && !StringUtils.hasText(payload.coverUrl)) {
          payload.coverUrl = vUrl;
        } else if ((containsAny(figName, "立绘") || containsAny(figName, "全身")) && StringUtils.hasText(url) && !StringUtils.hasText(payload.coverUrl)) {
          payload.coverUrl = url;
        }
      }
    }
  }

  private void inferElementWeaponNationFromInfoLine(String line, CharacterPayload payload) {
    if (!StringUtils.hasText(line)) {
      return;
    }

    String element = mapElementFromText(line);
    if (element != null && !StringUtils.hasText(payload.elementName)) {
      payload.elementName = element;
    }

    String weapon = mapWeaponFromText(line);
    if (weapon != null && !StringUtils.hasText(payload.weaponName)) {
      payload.weaponName = weapon;
    }
  }

  private String mapElementFromText(String line) {
    if (line.contains("冷凝") || line.contains("寒霜")) {
      return "冷凝";
    }
    if (line.contains("热熔") || line.contains("熔火") || line.contains("火焰")) {
      return "热熔";
    }
    if (line.contains("导电") || line.contains("雷电") || line.contains("霆霓")) {
      return "导电";
    }
    if (line.contains("气动") || line.contains("风")) {
      return "气动";
    }
    if (line.contains("衍射") || line.contains("光")) {
      return "衍射";
    }
    if (line.contains("湮灭") || line.contains("暗")) {
      return "湮灭";
    }
    return null;
  }

  private String mapWeaponFromText(String line) {
    if (line.contains("配枪") || line.contains("手枪")) {
      return "配枪";
    }
    if (line.contains("长刃") || line.contains("长刀")) {
      return "长刃";
    }
    if (line.contains("臂铠") || line.contains("拳套") || line.contains("拳")) {
      return "臂铠";
    }
    if (line.contains("迅刀")) {
      return "迅刀";
    }
    if (line.contains("音感仪")) {
      return "音感仪";
    }
    return null;
  }

  private void parseSkillIntroTabs(JsonNode tabsComponent, WikiParsed out) {
    JsonNode tabs = tabsComponent.path("tabs");
    if (!tabs.isArray()) {
      return;
    }

    for (JsonNode tab : tabs) {
      String tabTitle = tab.path("title").asText("").trim();
      String html = tab.path("content").asText("");
      if (!StringUtils.hasText(html)) {
        continue;
      }

      String skillType = mapWikiSkillTabType(tabTitle);
      List<WikiSkillBlock> blocks = extractSkillBlocksFromHtml(html);
      if (blocks.isEmpty()) {
        // `extractSkillBlocksFromHtml` may return immutable `List.of()`.
        // Make it mutable before we append the fallback block.
        blocks = new ArrayList<>(blocks);
        blocks.add(new WikiSkillBlock(tabTitle, null, html));
      }
      out.skillTabs.add(new WikiSkillTab(skillType, blocks));
    }
  }

  private String mapWikiSkillTabType(String tabTitle) {
    if (containsAny(tabTitle, "常态")) {
      return "wiki_skill_basic";
    }
    if (containsAny(tabTitle, "共鸣技能")) {
      return "wiki_skill_skill";
    }
    if (containsAny(tabTitle, "共鸣解放")) {
      return "wiki_skill_liberation";
    }
    if (containsAny(tabTitle, "共鸣回路")) {
      return "wiki_skill_forte";
    }
    if (containsAny(tabTitle, "变奏技能")) {
      return "wiki_skill_in";
    }
    if (containsAny(tabTitle, "延奏技能")) {
      return "wiki_skill_out";
    }
    if (containsAny(tabTitle, "固有")) {
      return "wiki_skill_passive";
    }
    return "wiki_skill_misc_" + safeTypeSuffix(tabTitle);
  }

  private List<WikiSkillBlock> extractSkillBlocksFromHtml(String html) {
    Document doc = Jsoup.parse(html);
    Elements titles = doc.select("span.Title");
    if (titles == null || titles.isEmpty()) {
      return List.of();
    }

    List<WikiSkillBlock> blocks = new ArrayList<>();
    for (Element titleEl : titles) {
      Element strong = titleEl.closest("strong");
      Element holder = strong != null ? strong : titleEl;
      String name = titleEl.text() == null ? "" : titleEl.text().trim();
      if (!StringUtils.hasText(name)) {
        continue;
      }

      Element img = holder.selectFirst("img");
      String iconUrl = img == null ? null : img.attr("src");

      Element start = holder.parent();
      if (start == null) {
        continue;
      }

      StringBuilder desc = new StringBuilder();
      Element sib = start.nextElementSibling();
      while (sib != null) {
        if ("hr".equalsIgnoreCase(sib.tagName())) {
          break;
        }
        if (sib.select("span.Title").first() != null) {
          break;
        }
        desc.append(sib.outerHtml());
        sib = sib.nextElementSibling();
      }

      String descHtml = desc.toString().trim();
      blocks.add(new WikiSkillBlock(name, emptyToNull(iconUrl), descHtml));
    }
    return blocks;
  }

  private static String emptyToNull(String s) {
    return StringUtils.hasText(s) ? s : null;
  }

  private static String truncate(String s, int max) {
    if (s == null) {
      return null;
    }
    if (s.length() <= max) {
      return s;
    }
    return s.substring(0, max);
  }

  private static String safeTypeSuffix(String s) {
    if (!StringUtils.hasText(s)) {
      return "x";
    }
    String x = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u4e00-\\u9fa5]+", "_");
    if (!StringUtils.hasText(x)) {
      return "x";
    }
    if (x.length() > 40) {
      return x.substring(0, 40);
    }
    return x;
  }

  private static boolean containsAny(String haystack, String... needles) {
    if (!StringUtils.hasText(haystack)) {
      return false;
    }
    for (String n : needles) {
      if (haystack.contains(n)) {
        return true;
      }
    }
    return false;
  }

  private static final class WikiParsed {
    final CharacterPayload payload = new CharacterPayload();
    final List<WikiSkillTab> skillTabs = new ArrayList<>();
    final List<WikiVoiceLine> voices = new ArrayList<>();
    final List<WikiImage> images = new ArrayList<>();
  }

  private static final class WikiSkillTab {
    final String skillType;
    final List<WikiSkillBlock> blocks;

    private WikiSkillTab(String skillType, List<WikiSkillBlock> blocks) {
      this.skillType = skillType;
      this.blocks = blocks;
    }
  }

  private static final class WikiSkillBlock {
    final String name;
    final String iconUrl;
    final String descHtml;

    private WikiSkillBlock(String name, String iconUrl, String descHtml) {
      this.name = name;
      this.iconUrl = iconUrl;
      this.descHtml = descHtml;
    }
  }

  private static final class WikiVoiceLine {
    final String name;
    final String playUrl;
    final String transcript;

    private WikiVoiceLine(String name, String playUrl, String transcript) {
      this.name = name;
      this.playUrl = playUrl;
      this.transcript = transcript;
    }
  }

  private static final class WikiImage {
    final String type;
    final String url;
    final int sort;

    private WikiImage(String type, String url, int sort) {
      this.type = type;
      this.url = url;
      this.sort = sort;
    }
  }

  private String fixMojibakeIfNeeded(String s) {
    if (!StringUtils.hasText(s)) {
      return s;
    }
    // Some clients may prepend a UTF-8 BOM in text responses.
    if (!s.isEmpty() && s.charAt(0) == '\uFEFF') {
      s = s.substring(1);
    }
    // Some upstream JSON strings contain sequences like "æä½æå" which are NOT valid CJK,
    // but can be repaired by: UTF-8(bytes of current string) -> ISO-8859-1 -> UTF-8.
    // This matches the common "double-decoding" pattern seen when UTF-8 text is carried as Latin-1-ish chars.
    try {
      if (countCjk(s) > 0) {
        return s;
      }

      // Correct repair for "UTF-8 bytes represented as ISO-8859-1 chars inside a Java String":
      // bytes = s.getBytes(ISO_8859_1)  (NOT UTF-8)
      // repaired = new String(bytes, UTF_8)
      String repaired = new String(s.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);

      int cjkOriginal = countCjk(s);
      int cjkRepaired = countCjk(repaired);
      if (cjkRepaired > cjkOriginal) {
        return repaired;
      }

      // If both look "non-CJK" in JSON fields, prefer repaired when it removes typical mojibake markers.
      if (cjkRepaired == cjkOriginal && looksLikeUtf8Mojibake(s) && !looksLikeUtf8Mojibake(repaired)) {
        return repaired;
      }

      return s;
    } catch (Exception ignored) {
      return s;
    }
  }

  private boolean looksLikeUtf8Mojibake(String s) {
    // Heuristic: lots of Latin-1 extended letters often indicates UTF-8 bytes misrepresented as chars.
    int latin1Ext = 0;
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if (ch >= '\u00C0' && ch <= '\u00FF') {
        latin1Ext++;
      }
    }
    return latin1Ext > 200;
  }

  private int countCjk(String s) {
    if (!StringUtils.hasText(s)) {
      return 0;
    }
    int cjk = 0;
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if (ch >= '\u4e00' && ch <= '\u9fff') {
        cjk++;
      }
    }
    return cjk;
  }

  private String extractFirstImgSrc(String html) {
    if (!StringUtils.hasText(html)) {
      return null;
    }
    Pattern p = Pattern.compile("<img[^>]+src=\"([^\"]+)\"");
    Matcher m = p.matcher(html);
    if (m.find()) {
      return m.group(1);
    }
    return null;
  }

  /**
   * 官网文章 HTML 里常有多张图：首张多为头像/小图，横幅或第二张多为立绘/KV，用于 cover。
   */
  private void assignAvatarAndCoverFromArticleHtml(String html, CharacterPayload payload) {
    if (!StringUtils.hasText(html)) {
      return;
    }
    Document doc = Jsoup.parse(html);
    Elements imgs = doc.select("img[src]");
    List<String> urls = new ArrayList<>();
    for (Element img : imgs) {
      String src = img.attr("src").trim();
      if (StringUtils.hasText(src)) {
        urls.add(src);
      }
    }
    if (urls.isEmpty()) {
      return;
    }
    String cover = null;
    for (String u : urls) {
      String lower = u.toLowerCase(Locale.ROOT);
      if (lower.contains("kv")
        || lower.contains("banner")
        || lower.contains("keyvisual")
        || lower.contains("cover")
        || lower.contains("立绘")
        || lower.contains("全身")) {
        cover = u;
        break;
      }
    }
    if (cover == null && urls.size() >= 2) {
      cover = urls.get(1);
    }
    String avatar = urls.get(0);
    if (cover != null && cover.equals(avatar) && urls.size() >= 2) {
      cover = urls.get(1);
    }
    payload.avatarUrl = avatar;
    payload.coverUrl = cover != null ? cover : avatar;
  }

  private Set<CharacterPayload> parseInitialPayloads(String html, String sourceUrl) throws Exception {
    Set<CharacterPayload> payloads = new HashSet<>();
    Matcher matcher = INITIAL_PATTERN.matcher(html);
    if (!matcher.find()) {
      return payloads;
    }

    String jsonText = matcher.group(1);
    JsonNode root = objectMapper.readTree(jsonText);
    payloads.addAll(extractCharacterCandidates(root, sourceUrl));
    return payloads;
  }

  private Set<CharacterPayload> parseJsonAssetsFromBundles(Document doc, String sourceUrl) throws Exception {
    Set<CharacterPayload> payloads = new HashSet<>();
    Set<String> jsonUrls = new HashSet<>();

    for (Element script : doc.select("script[src]")) {
      String src = script.attr("src");
      if (!StringUtils.hasText(src) || !src.contains("assets/index")) {
        continue;
      }
      String jsUrl = normalizeUrl(src, sourceUrl);
      String js = fetchText(jsUrl);
      jsonUrls.addAll(findJsonUrls(js, sourceUrl));
    }

    for (String jsonUrl : jsonUrls) {
      try {
        String json = fetchText(jsonUrl);
        JsonNode root = objectMapper.readTree(json);
        payloads.addAll(extractCharacterCandidates(root, jsonUrl));
      } catch (Exception ignored) {
      }
    }
    return payloads;
  }

  private Set<String> findJsonUrls(String js, String sourceUrl) {
    Set<String> urls = new HashSet<>();
    Matcher httpMatcher = HTTP_JSON_PATTERN.matcher(js);
    while (httpMatcher.find()) {
      urls.add(httpMatcher.group());
    }

    Matcher relMatcher = REL_JSON_PATTERN.matcher(js);
    while (relMatcher.find()) {
      urls.add(normalizeUrl(relMatcher.group(), sourceUrl));
    }
    return urls;
  }

  private Set<CharacterPayload> extractCharacterCandidates(JsonNode root, String sourceUrl) {
    Set<CharacterPayload> out = new HashSet<>();
    walk(root, sourceUrl, out);
    return out;
  }

  private void walk(JsonNode node, String sourceUrl, Set<CharacterPayload> out) {
    if (node == null) {
      return;
    }
    if (node.isObject()) {
      CharacterPayload payload = tryBuildPayload(node, sourceUrl);
      if (payload != null) {
        out.add(payload);
      }
      Iterator<String> fields = node.fieldNames();
      while (fields.hasNext()) {
        String f = fields.next();
        walk(node.get(f), sourceUrl, out);
      }
      return;
    }
    if (node.isArray()) {
      for (JsonNode item : node) {
        walk(item, sourceUrl, out);
      }
    }
  }

  private CharacterPayload tryBuildPayload(JsonNode obj, String sourceUrl) {
    String name = firstText(obj, "name", "title", "roleName", "characterName", "resonatorName");
    if (!StringUtils.hasText(name) || !NAME_PATTERN.matcher(name).find()) {
      return null;
    }

    String avatar = firstText(obj, "avatar", "avatarUrl", "icon", "head", "image", "cover", "img");
    String intro = firstText(obj, "intro", "desc", "description", "summary", "profile");
    String element = firstText(obj, "element", "attribute", "property");
    String weapon = firstText(obj, "weapon", "weaponType");
    String nation = firstText(obj, "nation", "country", "region", "camp", "faction");
    Integer rarity = parseRarity(firstText(obj, "rarity", "star", "stars"));

    boolean hasRoleShape = hasAnyField(obj, "element", "attribute", "weapon", "weaponType", "rarity", "star", "stars")
      || hasAnyField(obj, "resonatorName", "characterName", "roleName");
    boolean hasImageLike = StringUtils.hasText(avatar) && avatar.matches("(?i).*(\\.png|\\.jpg|\\.jpeg|\\.webp|/images?/|/avatar|/role/).*");
    if (!hasRoleShape || (!hasImageLike && rarity == null)) {
      return null;
    }

    CharacterPayload payload = new CharacterPayload();
    payload.nameZh = name.trim();
    payload.slug = buildSlug(payload.nameZh);
    payload.avatarUrl = normalizeUrl(avatar, sourceUrl);
    payload.intro = intro;
    payload.rarity = rarity == null ? 5 : rarity;
    payload.elementName = element;
    payload.weaponName = weapon;
    payload.nationName = nation;
    payload.sourceUrl = sourceUrl;
    payload.sourceHash = DigestUtils.md5DigestAsHex((payload.nameZh + "|" + payload.intro + "|" + payload.avatarUrl).getBytes(StandardCharsets.UTF_8));
    return payload;
  }

  private boolean hasAnyField(JsonNode obj, String... keys) {
    for (String key : keys) {
      if (obj.has(key)) {
        return true;
      }
    }
    return false;
  }

  private boolean upsertCharacter(CharacterPayload p) {
    if (!StringUtils.hasText(p.slug) || !StringUtils.hasText(p.nameZh)) {
      return false;
    }

    Long elementId = ensureDict("dict_elements", normalizeDictCode(p.elementName, "unknown"), normalizeName(p.elementName, "未知"));
    Long weaponId = ensureDict("dict_weapon_types", normalizeDictCode(p.weaponName, "unknown"), normalizeName(p.weaponName, "未知"));
    Long nationId = ensureDict("dict_nations", normalizeDictCode(p.nationName, "unknown"), normalizeName(p.nationName, "未知"));

    Integer exists = jdbcTemplate.queryForObject("SELECT COUNT(1) FROM characters WHERE slug = ?", Integer.class, p.slug);
    if (exists != null && exists > 0) {
      jdbcTemplate.update(
        "UPDATE characters SET name_zh=?, rarity=?, nation_id=?, element_id=?, weapon_type_id=?, intro=?, profile=?, "
          + "avatar_url=COALESCE(?, avatar_url), cover_url=COALESCE(?, cover_url), source_url=?, source_hash=?, last_crawled_at=NOW() WHERE slug=?",
        p.nameZh,
        p.rarity,
        nationId,
        elementId,
        weaponId,
        p.intro,
        p.profile,
        p.avatarUrl,
        p.coverUrl,
        p.sourceUrl,
        p.sourceHash,
        p.slug
      );
    } else {
      jdbcTemplate.update(
        "INSERT INTO characters (slug, name_zh, rarity, nation_id, element_id, weapon_type_id, intro, profile, avatar_url, cover_url, is_published, source_url, source_hash, last_crawled_at) "
          + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?, NOW())",
        p.slug,
        p.nameZh,
        p.rarity,
        nationId,
        elementId,
        weaponId,
        p.intro,
        p.profile,
        p.avatarUrl,
        p.coverUrl,
        p.sourceUrl,
        p.sourceHash
      );
    }
    return true;
  }

  private Long ensureDict(String table, String code, String nameZh) {
    List<Long> ids = jdbcTemplate.queryForList(
      "SELECT id FROM " + table + " WHERE code = ? LIMIT 1",
      Long.class,
      code
    );
    if (!ids.isEmpty()) {
      return ids.get(0);
    }
    jdbcTemplate.update("INSERT INTO " + table + " (code, name_zh) VALUES (?, ?)", code, nameZh);
    return jdbcTemplate.queryForObject("SELECT id FROM " + table + " WHERE code = ? LIMIT 1", Long.class, code);
  }

  private String fetchText(String url) throws Exception {
    Request request = new Request.Builder()
      .url(url)
      .header("User-Agent", "Mozilla/5.0")
      .build();
    try (Response response = okHttpClient.newCall(request).execute()) {
      if (response.body() == null) {
        return "";
      }
      byte[] bytes = response.body().bytes();
      String sUtf8 = new String(bytes, StandardCharsets.UTF_8);
      // GB18030 能覆盖更多中文编码，且不依赖服务器 charset 声明。
      String sGb18030 = new String(bytes, Charset.forName("GB18030"));

      // Pick the decode that contains fewer replacement chars and more CJK.
      int scoreUtf8 = decodeScore(sUtf8);
      int scoreGb = decodeScore(sGb18030);
      return scoreUtf8 >= scoreGb ? sUtf8 : sGb18030;
    }
  }

  private int decodeScore(String s) {
    if (s == null || s.isEmpty()) {
      return Integer.MIN_VALUE;
    }
    int replacement = 0;
    int cjk = 0;
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if (ch == '\uFFFD') {
        replacement++;
      }
      if (ch >= '\u4e00' && ch <= '\u9fff') {
        cjk++;
      }
    }
    // Higher is better.
    return cjk - replacement * 50;
  }

  private void log(Long jobId, String level, String message) {
    jdbcTemplate.update("INSERT INTO crawl_logs (job_id, level, message) VALUES (?, ?, ?)",
      jobId, level, message);
  }

  private String firstText(JsonNode obj, String... keys) {
    for (String key : keys) {
      JsonNode node = obj.get(key);
      if (node != null && !node.isNull()) {
        String text = node.asText();
        if (StringUtils.hasText(text) && !"null".equalsIgnoreCase(text)) {
          return text;
        }
      }
    }
    return null;
  }

  private Integer parseRarity(String text) {
    if (!StringUtils.hasText(text)) {
      return null;
    }
    String digits = text.replaceAll("[^0-9]", "");
    if (!StringUtils.hasText(digits)) {
      return null;
    }
    try {
      int value = Integer.parseInt(digits);
      if (value >= 1 && value <= 6) {
        return value;
      }
      return null;
    } catch (Exception ex) {
      return null;
    }
  }

  private String normalizeUrl(String maybeUrl, String sourceUrl) {
    if (!StringUtils.hasText(maybeUrl)) {
      return null;
    }
    if (maybeUrl.startsWith("http://") || maybeUrl.startsWith("https://")) {
      return maybeUrl;
    }
    if (maybeUrl.startsWith("//")) {
      return "https:" + maybeUrl;
    }
    if (maybeUrl.startsWith("/")) {
      return "https://mc.kurogames.com" + maybeUrl;
    }
    if (sourceUrl.startsWith("http")) {
      int slash = sourceUrl.indexOf('/', sourceUrl.indexOf("//") + 2);
      if (slash > 0) {
        return sourceUrl.substring(0, slash) + "/" + maybeUrl;
      }
    }
    return maybeUrl;
  }

  private String normalizeDictCode(String text, String fallback) {
    if (!StringUtils.hasText(text)) {
      return fallback;
    }
    String s = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u4e00-\\u9fa5]+", "_");
    return StringUtils.hasText(s) ? s : fallback;
  }

  private String normalizeName(String text, String fallback) {
    return StringUtils.hasText(text) ? text : fallback;
  }

  private String buildSlug(String name) {
    String slug = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u4e00-\\u9fa5]+", "-");
    if (!StringUtils.hasText(slug)) {
      slug = "char-" + System.currentTimeMillis();
    }
    return slug;
  }

  private static class CharacterPayload {
    String slug;
    String nameZh;
    String nameEn;
    Integer rarity;
    String elementName;
    String weaponName;
    String nationName;
    String intro;
    String profile;
    String avatarUrl;
    String coverUrl;
    String sourceUrl;
    String sourceHash;
    String wikiEntryId;
    String wikiRawJson;

    @Override
    public int hashCode() {
      return slug == null ? 0 : slug.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
      if (!(obj instanceof CharacterPayload other)) {
        return false;
      }
      return slug != null && slug.equals(other.slug);
    }
  }
}

