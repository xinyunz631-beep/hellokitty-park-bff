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

    @Test
    void memberCouponAssetQueriesPreferCrmInstanceValidity() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/PromotionMemberCouponMapper.xml"
        ));

        assertThat(mapperXml)
                .contains("COALESCE(c.valid_start_at, ct.valid_start_at)")
                .contains("COALESCE(c.valid_start_at, mc.issued_at, ct.valid_start_at)")
                .contains("COALESCE(c.expired_at, c.valid_end_at, mc.expired_at, ct.valid_end_at)");
    }

    @Test
    void availableCouponQueriesShouldRequireTemplateAndAssetSceneMatch() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/PromotionMemberCouponMapper.xml"
        ));

        assertThat(mapperXml)
                .doesNotContain("mc.scene_type = #{sceneType} OR mc.scene_type = 'ALL' OR ct.scene_type = 'ALL'")
                .contains("AND (ct.scene_type = #{sceneType} OR ct.scene_type = 'ALL')")
                .contains("AND (mc.scene_type = #{sceneType} OR mc.scene_type = 'ALL')")
                .contains("AND (c.scene_type = #{sceneType} OR c.scene_type = 'ALL')");
    }

    @Test
    void memberCouponQueriesShouldFenceCrmAssetsToCurrentOpenIdMember() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/PromotionMemberCouponMapper.xml"
        ));

        assertThat(mapperXml)
                .contains("<sql id=\"currentMemberNoByUserId\">")
                .contains("p_current.external_user_id = #{userId}")
                .contains("AND c.member_no = (")
                .contains("<include refid=\"currentMemberNoByUserId\"/>");
    }

    @Test
    void couponLifecycleUpdatesShouldSynchronizeCrmInstanceState() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/PromotionMemberCouponMapper.xml"
        ));

        assertThat(mapperXml)
                .contains("<update id=\"syncCrmCouponState\">")
                .contains("<update id=\"syncCrmCouponStates\">")
                .contains("coupon_status = mc.coupon_status")
                .contains("lock_order_no = COALESCE(mc.lock_order_no, '')")
                .contains("used_order_no = COALESCE(mc.used_order_no, '')")
                .contains("c.lock_order_no IS DISTINCT FROM COALESCE(mc.lock_order_no, '')")
                .contains("c.used_order_no IS DISTINCT FROM COALESCE(mc.used_order_no, '')")
                .contains("c.coupon_instance_no = mc.coupon_no");
    }
}
