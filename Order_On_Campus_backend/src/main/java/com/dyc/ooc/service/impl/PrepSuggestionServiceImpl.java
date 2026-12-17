package com.dyc.ooc.service.impl;

import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.domain.vo.PrepSuggestionVO;
import com.dyc.ooc.mapper.TOrderMapper;
import com.dyc.ooc.service.PrepSuggestionService;
import com.dyc.ooc.service.TWindowService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 备餐建议：取数 → 算分位 → 一次模型调用；失败即降级。
 * <p>
 * 为什么不做成 Agent：固定三步，没有分支；做成 Agent 只引入 planner 与多轮状态，收益为零。
 */
@Slf4j
@Service
public class PrepSuggestionServiceImpl implements PrepSuggestionService {

    /** 样本下限：周末/新档口数据少时不给建议 */
    private static final int MIN_SAMPLES = 8;

    @Autowired
    private TOrderMapper orderMapper;

    @Autowired
    private TWindowService windowService;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${app.llm.api-key:}")
    private String apiKey;

    @Value("${app.llm.base-url:https://api.deepseek.com}")
    private String baseUrl;

    @Value("${app.llm.model:deepseek-chat}")
    private String model;

    @Value("${app.llm.timeout-ms:4000}")
    private int timeoutMs;

    private RestClient restClient;

    @PostConstruct
    void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(timeoutMs);
        String normalized = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        restClient = RestClient.builder()
                .baseUrl(normalized)
                .requestFactory(factory)
                .build();
    }

    @Override
    public PrepSuggestionVO suggest(Long windowId, LocalDate date) {
        LocalDate day = date == null ? LocalDate.now() : date;
        // 取该日之前 28 天的数据，不含当日（当日还在卖，样本不完整）
        LocalDateTime start = day.minusDays(28).atStartOfDay();
        LocalDateTime end = day.atStartOfDay();

        List<Map<String, Object>> rows =
                orderMapper.selectDailyPrepQuantities(windowId, start, end);
        List<Integer> quantities = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Object qty = row.get("qty");
            if (qty instanceof Number) {
                quantities.add(((Number) qty).intValue());
            }
        }
        quantities.sort(Comparator.naturalOrder());

        PrepSuggestionVO vo = new PrepSuggestionVO();
        vo.setSamples(quantities.size());
        vo.setDegraded(false);

        if (quantities.size() < MIN_SAMPLES) {
            // 数据不足不是降级：不调用模型、不给建议，但 degraded 保持 false
            log.info("备餐建议样本不足, windowId={}, samples={}", windowId, quantities.size());
            return vo;
        }

        int p50 = percentile(quantities, 50);
        int p90 = percentile(quantities, 90);
        vo.setP50(p50);
        vo.setP90(p90);
        vo.setSuggestQty(p90);

        TWindow window = windowService.getById(windowId);
        String windowName = window == null ? String.valueOf(windowId) : window.getName();
        String advice = callModel(windowName, day, quantities.size(), p50, p90);
        if (advice == null) {
            vo.setDegraded(true);
        } else {
            vo.setAdvice(advice);
        }
        return vo;
    }

    /**
     * 最近秩百分位：p50/p90 对 <=28 个样本直接排序取位即可，不引第三方统计库。
     */
    private static int percentile(List<Integer> sorted, int p) {
        int idx = (int) Math.ceil(p / 100.0 * sorted.size()) - 1;
        idx = Math.max(0, Math.min(idx, sorted.size() - 1));
        return sorted.get(idx);
    }

    /**
     * 调用 DeepSeek（OpenAI 兼容 /chat/completions）。任何失败返回 null，由调用方降级。
     */
    private String callModel(String windowName, LocalDate date, int samples, int p50, int p90) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("备餐建议未配置 app.llm.api-key，降级返回数值");
            return null;
        }
        try {
            String prompt = String.format(
                    "窗口：%s；服务日期：%s。最近 28 天有 %d 天有效数据，"
                            + "每日备餐量 p50=%d 份、p90=%d 份。"
                            + "请给出 2-3 句可执行的备餐建议（按 p90 备多少、留多少余量、何时补货），"
                            + "不要解释计算过程。",
                    windowName, date, samples, p50, p90);
            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "system",
                                    "content", "你是校园食堂的备餐助手，只输出简洁、可执行的中文建议。"),
                            Map.of("role", "user", "content", prompt)),
                    "temperature", 0.3,
                    "max_tokens", 180);
            String response = restClient.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(body))
                    .retrieve()
                    .body(String.class);
            JsonNode root = objectMapper.readTree(response);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                log.warn("备餐建议模型返回空内容，降级");
                return null;
            }
            return content.trim();
        } catch (Exception e) {
            // 不打印 key；失败即降级，不重试
            log.warn("备餐建议模型调用失败，降级返回数值: {}", e.getMessage());
            return null;
        }
    }
}