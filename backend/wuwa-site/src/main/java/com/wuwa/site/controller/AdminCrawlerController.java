// 这是后台管理端用于控制数据采集任务的接口控制器。
// 路由前缀是 /api/admin/crawler，定义了若干与爬虫/采集器相关的接口。
// 主要功能包括：触发采集任务、查询任务历史、查看采集日志以及导入 Wiki 信息等。

package com.wuwa.site.controller;

import com.wuwa.site.common.ApiResponse;
import com.wuwa.site.service.CrawlerService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/crawler")
public class AdminCrawlerController {
  // 注入两个服务:
  // - CrawlerService: 封装核心采集行为，如触发任务、处理 Wiki。
  // - JdbcTemplate: 用于直接查询采集任务(job)、日志(logs)相关的数据库表。
  private final CrawlerService crawlerService;
  private final JdbcTemplate jdbcTemplate;

  public AdminCrawlerController(CrawlerService crawlerService, JdbcTemplate jdbcTemplate) {
    this.crawlerService = crawlerService;
    this.jdbcTemplate = jdbcTemplate;
  }

  // 1. 手动触发采集任务。POST /api/admin/crawler/run
  // mode 可以是 incremental（增量模式，默认）或 full（全量爬取）。
  @PostMapping("/run")
  public ApiResponse<Map<String, Object>> run(@RequestParam(defaultValue = "incremental") String mode) {
    Long jobId = crawlerService.run(mode); // 后台异步创建一个采集任务，返回任务ID
    Map<String, Object> data = new HashMap<>();
    data.put("jobId", jobId);
    data.put("mode", mode);
    return ApiResponse.ok(data);
  }

  // 2. 查询最近 50 条采集任务。GET /api/admin/crawler/jobs
  // 返回任务 id、模式、状态、开始/结束时间、任务摘要等。
  @GetMapping("/jobs")
  public ApiResponse<List<Map<String, Object>>> jobs() {
    List<Map<String, Object>> list = jdbcTemplate.queryForList(
      "SELECT id, mode, status, started_at, finished_at, summary FROM crawl_jobs ORDER BY id DESC LIMIT 50");
    return ApiResponse.ok(list);
  }

  // 3. 查询指定任务的日志，GET /api/admin/crawler/logs?jobId=...
  // 返回该任务下的前200条日志，便于排查采集明细。
  @GetMapping("/logs")
  public ApiResponse<List<Map<String, Object>>> logs(@RequestParam Long jobId) {
    List<Map<String, Object>> list = jdbcTemplate.queryForList(
      "SELECT id, level, message, created_at FROM crawl_logs WHERE job_id = ? ORDER BY id DESC LIMIT 200", jobId);
    return ApiResponse.ok(list);
  }

  // 4. 查询指定 Wiki 条目的原始数据（JSON字符串）。POST /api/admin/crawler/wiki/entryDetail
  @PostMapping("/wiki/entryDetail")
  public ApiResponse<Map<String, Object>> wikiEntryDetail(@RequestParam String entryId) throws Exception {
    String raw = crawlerService.fetchWikiEntryDetailRaw(entryId);
    Map<String, Object> data = new HashMap<>();
    data.put("entryId", entryId);
    data.put("raw", raw);
    return ApiResponse.ok(data);
  }

  // 5. 导入 Wiki 条目到数据库，可指定slug（唯一标识）。POST /api/admin/crawler/wiki/import
  @PostMapping("/wiki/import")
  public ApiResponse<Map<String, Object>> wikiImport(@RequestParam String entryId,
                                                     @RequestParam(required = false) String slug) throws Exception {
    return ApiResponse.ok(crawlerService.importWikiEntry(entryId, slug));
  }
}

