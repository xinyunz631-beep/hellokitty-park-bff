package com.example.hellokitty.xxljob.inventory;

import com.example.hellokitty.xxljob.config.InventoryReplenishmentProperties;
import com.example.hellokitty.xxljob.mapper.InventoryReplenishmentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 门票和酒店库存每日补足业务。
 */
@Service
public class InventoryReplenishmentService {

    private static final int MIN_TARGET_STOCK = 1;

    private static final int MAX_WINDOW_DAYS = 366;

    private static final DateTimeFormatter BATCH_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final InventoryReplenishmentProperties properties;

    private final InventoryReplenishmentMapper mapper;

    private final Clock clock;

    @Autowired
    public InventoryReplenishmentService(
            InventoryReplenishmentProperties properties,
            InventoryReplenishmentMapper mapper
    ) {
        this(properties, mapper, Clock.systemDefaultZone());
    }

    InventoryReplenishmentService(
            InventoryReplenishmentProperties properties,
            InventoryReplenishmentMapper mapper,
            Clock clock
    ) {
        this.properties = properties;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public InventoryReplenishmentResult replenishByJobParam(String jobParam) {
        JobParam param = resolveJobParam(jobParam);
        String batchNo = batchNo();

        int ticketUpdatedCount = mapper.replenishTicketInventoryDays(
                param.startDate(),
                param.ticketEndDate(),
                param.targetStock(),
                param.operator()
        );
        int ticketInsertedCount = mapper.insertMissingTicketInventoryDays(
                param.startDate(),
                param.ticketEndDate(),
                param.targetStock(),
                param.operator()
        );
        int hotelRatePlanUpdatedCount = 0;
        int hotelInventoryUpdatedCount = 0;
        int hotelInventoryInsertedCount = 0;
        if (!param.hotelEndDate().isBefore(param.startDate())) {
            hotelRatePlanUpdatedCount = mapper.replenishHotelRatePlans(
                    param.targetStock(),
                    param.hotelPriceCent(),
                    param.operator()
            );
            hotelInventoryUpdatedCount = mapper.replenishHotelInventoryDays(
                    param.startDate(),
                    param.hotelEndDate(),
                    param.targetStock(),
                    param.hotelPriceCent(),
                    param.operator(),
                    batchNo
            );
            hotelInventoryInsertedCount = mapper.insertMissingHotelInventoryDays(
                    param.startDate(),
                    param.hotelEndDate(),
                    param.targetStock(),
                    param.hotelPriceCent(),
                    param.operator(),
                    batchNo
            );
        }

        return new InventoryReplenishmentResult(
                param.startDate(),
                param.ticketEndDate(),
                param.startDate(),
                param.hotelEndDate(),
                param.targetStock(),
                param.hotelPriceCent(),
                ticketUpdatedCount,
                ticketInsertedCount,
                hotelRatePlanUpdatedCount,
                hotelInventoryUpdatedCount,
                hotelInventoryInsertedCount,
                batchNo
        );
    }

    JobParam resolveJobParam(String jobParam) {
        LocalDate startDate = LocalDate.now(clock);
        Integer targetStock = null;
        Integer ticketDays = null;
        Integer hotelDays = null;
        Long hotelPriceCent = null;
        LocalDate ticketEndDate = null;
        LocalDate hotelEndDate = null;
        String operator = null;

        if (StringUtils.hasText(jobParam)) {
            for (String token : jobParam.split("[,;\\n]")) {
                String item = token.trim();
                int index = item.indexOf('=');
                if (index <= 0) {
                    continue;
                }
                String key = item.substring(0, index).trim();
                String value = item.substring(index + 1).trim();
                if ("startDate".equalsIgnoreCase(key) || "date".equalsIgnoreCase(key)) {
                    startDate = parseDate(value, key);
                } else if ("targetStock".equalsIgnoreCase(key) || "stock".equalsIgnoreCase(key)) {
                    targetStock = parsePositiveInt(value, key);
                } else if ("ticketDays".equalsIgnoreCase(key) || "ticketWindowDays".equalsIgnoreCase(key)) {
                    ticketDays = parsePositiveInt(value, key);
                } else if ("hotelDays".equalsIgnoreCase(key) || "hotelWindowDays".equalsIgnoreCase(key)) {
                    hotelDays = parsePositiveInt(value, key);
                } else if ("hotelPriceCent".equalsIgnoreCase(key) || "hotelPrice".equalsIgnoreCase(key)) {
                    hotelPriceCent = parsePositiveLong(value, key);
                } else if ("ticketEndDate".equalsIgnoreCase(key)) {
                    ticketEndDate = parseDate(value, key);
                } else if ("hotelEndDate".equalsIgnoreCase(key)) {
                    hotelEndDate = parseDate(value, key);
                } else if ("operator".equalsIgnoreCase(key)) {
                    operator = value;
                }
            }
        }

        int resolvedTargetStock = Math.max(MIN_TARGET_STOCK, valueOrDefault(targetStock, properties.getTargetStock()));
        long resolvedHotelPriceCent = valueOrDefault(hotelPriceCent, properties.getHotelPriceCent());
        int resolvedTicketDays = clampDays(valueOrDefault(ticketDays, properties.getTicketWindowDays()));
        int resolvedHotelDays = clampDays(valueOrDefault(hotelDays, properties.getHotelWindowDays()));
        LocalDate resolvedTicketEndDate = ticketEndDate == null
                ? startDate.plusDays(resolvedTicketDays - 1L)
                : ticketEndDate;
        LocalDate resolvedHotelEndDate = hotelEndDate == null
                ? startDate.plusDays(resolvedHotelDays - 1L)
                : hotelEndDate;
        if (resolvedTicketEndDate.isBefore(startDate)) {
            throw new IllegalArgumentException("ticketEndDate 不能早于 startDate");
        }
        return new JobParam(
                startDate,
                resolvedTicketEndDate,
                resolvedHotelEndDate,
                resolvedTargetStock,
                resolvedHotelPriceCent,
                firstText(operator, properties.getOperator(), "xxl-job-inventory-replenishment")
        );
    }

    private int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private long valueOrDefault(Long value, long defaultValue) {
        return value == null ? defaultValue : value;
    }

    private int clampDays(int value) {
        return Math.max(1, Math.min(value, MAX_WINDOW_DAYS));
    }

    private LocalDate parseDate(String value, String key) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(key + " 必须使用 yyyy-MM-dd 格式");
        }
    }

    private int parsePositiveInt(String value, String key) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed <= 0) {
                throw new IllegalArgumentException(key + " 必须大于 0");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(key + " 必须是整数");
        }
    }

    private long parsePositiveLong(String value, String key) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        try {
            long parsed = Long.parseLong(value.trim());
            if (parsed <= 0) {
                throw new IllegalArgumentException(key + " 必须大于 0");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(key + " 必须是整数");
        }
    }

    private String batchNo() {
        return "HINV-AUTO-" + BATCH_TIME_FORMATTER.format(OffsetDateTime.now(clock));
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    record JobParam(
            LocalDate startDate,
            LocalDate ticketEndDate,
            LocalDate hotelEndDate,
            int targetStock,
            long hotelPriceCent,
            String operator
    ) {
    }
}
