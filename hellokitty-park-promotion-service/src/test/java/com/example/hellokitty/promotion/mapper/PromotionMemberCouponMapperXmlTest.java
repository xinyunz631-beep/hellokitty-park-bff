package com.example.hellokitty.promotion.mapper;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class PromotionMemberCouponMapperXmlTest {

    @Test
    void crmCouponPayloadNullTextFieldsHaveExplicitPostgresTypes() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/PromotionMemberCouponMapper.xml"
        ));

        assertThat(mapperXml)
                .contains("'sourceId', #{activityId,jdbcType=VARCHAR}::text")
                .contains("'activityId', #{activityId,jdbcType=VARCHAR}::text")
                .contains("'activityName', #{activityName,jdbcType=VARCHAR}::text")
                .contains("'claimActivityId', #{activityId,jdbcType=VARCHAR}::text")
                .contains("'claimActivityName', #{activityName,jdbcType=VARCHAR}::text")
                .contains("'operationName', #{operationName,jdbcType=VARCHAR}::text");
    }
}
