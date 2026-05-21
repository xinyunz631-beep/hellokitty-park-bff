package com.example.hellokitty.xxljob.holiday;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.xxljob.config.HolidaySyncProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * timor.tech 节假日接口客户端。
 */
@Component
public class TimorHolidayProviderClient implements HolidayProviderClient {

    private static final Logger log = LoggerFactory.getLogger(TimorHolidayProviderClient.class);

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final HolidaySyncProperties properties;

    private final ObjectMapper objectMapper;

    public TimorHolidayProviderClient(HolidaySyncProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<HolidaySyncItem> fetchYear(int year) {
        String url = properties.getProviderUrl().replace("{year}", String.valueOf(year));
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(properties.getRequestTimeout())
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BizException("HOLIDAY_PROVIDER_HTTP_ERROR", "节假日接口返回异常：" + response.statusCode());
            }
            List<HolidaySyncItem> remoteItems = parse(year, response.body());
            log.info("远程节假日数据拉取完成 year={} count={}", year, remoteItems.size());
            return remoteItems;
        } catch (IOException exception) {
            throw new BizException("HOLIDAY_PROVIDER_IO_ERROR", "节假日接口网络异常");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BizException("HOLIDAY_PROVIDER_INTERRUPTED", "节假日接口调用被中断");
        }
    }

    List<HolidaySyncItem> parse(int year, String body) {
        try {
            Map<String, Object> root = objectMapper.readValue(body, MAP_TYPE);
            Map<LocalDate, HolidaySyncItem> items = new LinkedHashMap<>();
            Object holidayPayload = root.get("holiday");
            if (holidayPayload instanceof Map<?, ?> holidays) {
                for (Map.Entry<?, ?> entry : holidays.entrySet()) {
                    if (!(entry.getValue() instanceof Map<?, ?> holiday)) {
                        continue;
                    }
                    LocalDate date = LocalDate.parse(value(holiday, "date", String.valueOf(entry.getKey())));
                    boolean legalHoliday = Boolean.parseBoolean(value(holiday, "holiday", "false"));
                    String name = value(holiday, "name", legalHoliday ? "法定节假日" : "调休工作日");
                    String type = legalHoliday ? "LEGAL_HOLIDAY" : "MAKEUP_WORKDAY";
                    boolean promotionAvailable = legalHoliday
                            ? properties.isHolidayPromotionAvailable()
                            : properties.isMakeupWorkdayPromotionAvailable();
                    items.put(date, new HolidaySyncItem(
                            date,
                            name,
                            type,
                            promotionAvailable,
                            "timor:" + entry.getKey(),
                            legalHoliday ? "远程接口同步法定节假日" : "远程接口同步调休工作日"
                    ));
                }
            }
            if (properties.isIncludeWeekend()) {
                appendWeekend(year, items);
            }
            return items.values().stream()
                    .sorted(Comparator.comparing(HolidaySyncItem::holidayDate))
                    .toList();
        } catch (JacksonException exception) {
            throw new BizException("HOLIDAY_PROVIDER_PARSE_ERROR", "节假日接口响应解析失败");
        }
    }

    private void appendWeekend(int year, Map<LocalDate, HolidaySyncItem> items) {
        LocalDate cursor = LocalDate.of(year, 1, 1);
        LocalDate end = LocalDate.of(year, 12, 31);
        List<LocalDate> weekends = new ArrayList<>();
        while (!cursor.isAfter(end)) {
            DayOfWeek dayOfWeek = cursor.getDayOfWeek();
            if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
                weekends.add(cursor);
            }
            cursor = cursor.plusDays(1);
        }
        for (LocalDate weekend : weekends) {
            items.putIfAbsent(weekend, new HolidaySyncItem(
                    weekend,
                    "周末",
                    "WEEKEND",
                    properties.isWeekendPromotionAvailable(),
                    "local-weekend",
                    "本地补齐普通周末"
            ));
        }
    }

    private String value(Map<?, ?> payload, String key, String defaultValue) {
        Object value = payload.get(key);
        return value == null ? defaultValue : String.valueOf(value);
    }
}
