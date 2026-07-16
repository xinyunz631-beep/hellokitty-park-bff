package com.example.hellokitty.adminconfig.mapper;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class MemberAdminMapperXmlTest {

    @Test
    void profileAssetsExposeSplitKcoinAndActivityBalances() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/MemberAdminMapper.xml"
        ));
        String profileColumns = section(mapperXml, "<sql id=\"ProfileColumns\">", "</sql>");
        String profileRowMap = section(mapperXml, "<resultMap id=\"MemberProfileRowMap\"", "</resultMap>");

        assertThat(profileColumns)
                .contains("COALESCE(p.card_coin_balance_cent, 0) AS card_coin_balance_cent")
                .contains("COALESCE(p.activity_balance_cent, 0) AS activity_balance_cent");
        assertThat(profileRowMap)
                .contains("<arg column=\"card_coin_balance_cent\" javaType=\"_long\"/>")
                .contains("<arg column=\"activity_balance_cent\" javaType=\"_long\"/>");
    }

    @Test
    void findProfileRowsPaginatesBeforeLoadingExpensiveProfileStats() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/MemberAdminMapper.xml"
        ));

        assertThat(mapperXml)
                .contains("<select id=\"findProfileRows\"")
                .contains("WITH page_profile AS")
                .contains("INNER JOIN page_profile page ON page.id = p.id")
                .contains("<sql id=\"ProfileCouponCountJoin\">")
                .contains("LEFT JOIN LATERAL (")
                .contains("mc.user_id = p.external_user_id");
    }

    @Test
    void purchaseBehaviorFiltersDoNotLoadProfilePurchaseStatsBeforePagination() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/MemberAdminMapper.xml"
        ));

        String profileCountFrom = section(mapperXml, "<sql id=\"ProfileCountFrom\">", "</sql>");

        assertThat(profileCountFrom)
                .doesNotContain("hasPurchasedTicket")
                .doesNotContain("hasPurchasedFastPass")
                .doesNotContain("hasPurchasedAnnualCard");
        assertThat(mapperXml)
                .contains("<sql id=\"ProfileTicketPurchaseProfileIdSelect\">")
                .contains("<include refid=\"ProfileTicketPurchaseProfileIdSelect\"/>")
                .contains("<sql id=\"ProfileFastPassPurchaseProfileIdSelect\">")
                .contains("<include refid=\"ProfileFastPassPurchaseProfileIdSelect\"/>")
                .contains("<sql id=\"ProfileAnnualCardPurchaseProfileIdSelect\">")
                .contains("<include refid=\"ProfileAnnualCardPurchaseProfileIdSelect\"/>");
    }

    @Test
    void purchaseBehaviorFiltersUseDrivenProfileIdSets() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/MemberAdminMapper.xml"
        ));
        String ticketProfileIdSelect = section(
                mapperXml,
                "<sql id=\"ProfileTicketPurchaseProfileIdSelect\">",
                "</sql>"
        );
        String ticketPurchaseUserCtes = section(
                mapperXml,
                "<sql id=\"ProfileTicketPurchaseUserCtes\">",
                "</sql>"
        );
        String ticketPurchasedMatchedProfileCte = section(
                mapperXml,
                "<sql id=\"ProfileTicketPurchasedMatchedProfileCte\">",
                "</sql>"
        );
        String findProfileRows = section(
                mapperXml,
                "<select id=\"findProfileRows\"",
                "</select>"
        );
        String fastPassProfileIdSelect = section(
                mapperXml,
                "<sql id=\"ProfileFastPassPurchaseProfileIdSelect\">",
                "</sql>"
        );
        String annualCardProfileIdSelect = section(
                mapperXml,
                "<sql id=\"ProfileAnnualCardPurchaseProfileIdSelect\">",
                "</sql>"
        );
        String paidPurchaseBasePredicate = section(
                mapperXml,
                "<sql id=\"ProfilePaidPurchaseOrderBasePredicate\">",
                "</sql>"
        );

        assertThat(ticketPurchaseUserCtes)
                .contains("ticket_purchase_user AS MATERIALIZED")
                .contains("<include refid=\"ProfilePurchaseFulfillmentCte\"/>")
                .contains("<include refid=\"ProfileJoinedPurchaseOrderBasePredicate\"/>")
                .doesNotContain("ProfilePaidPurchaseOrderBasePredicate");
        assertThat(ticketProfileIdSelect)
                .contains("<include refid=\"ProfileTicketPurchaseUserCtes\"/>")
                .contains("p_match.member_no IN (SELECT user_key FROM ticket_purchase_user)")
                .contains("p_match.external_user_id IN (SELECT user_key FROM ticket_purchase_user)");
        assertThat(ticketPurchasedMatchedProfileCte)
                .contains("matched_profile AS MATERIALIZED")
                .contains("COALESCE(p.registered_at, p.created_at) AS sort_at")
                .contains("<include refid=\"ProfileBaseFilters\"/>")
                .contains("p.member_no IN (SELECT user_key FROM ticket_purchase_user)");
        assertThat(findProfileRows)
                .contains("<include refid=\"ProfileTicketPurchasedMatchedProfileCte\"/>")
                .contains("FROM matched_profile")
                .contains("ORDER BY sort_at DESC, id DESC")
                .contains("ORDER BY COALESCE(p.registered_at, p.created_at) DESC, p.id DESC");
        assertThat(mapperXml)
                .contains("AND COALESCE(p.registered_at, p.created_at) &gt;= #{registeredStartAt}")
                .contains("AND COALESCE(p.registered_at, p.created_at) &lt; #{registeredEndAt}")
                .contains("COALESCE(p.registered_at, p.created_at) AS registered_at");
        assertThat(fastPassProfileIdSelect)
                .contains("fast_pass_purchase_user AS MATERIALIZED")
                .contains("<include refid=\"ProfilePurchaseFulfillmentCte\"/>")
                .contains("<include refid=\"ProfileJoinedPurchaseOrderBasePredicate\"/>")
                .doesNotContain("ProfilePaidPurchaseOrderBasePredicate");

        assertThat(annualCardProfileIdSelect)
                .contains("WITH annual_card_user AS MATERIALIZED")
                .contains("FROM member_annual_card ac")
                .contains("COALESCE(o.paid_at, ac.created_at)")
                .contains("CROSS JOIN LATERAL")
                .doesNotContain("ProfilePaidPurchaseOrderBasePredicate");
        assertThat(paidPurchaseBasePredicate)
                .doesNotContain("o.order_status = 'PAID'");
        assertThat(mapperXml)
                .contains("<sql id=\"ProfileAnnualCardStatsJoin\">")
                .contains("COALESCE(acs.annual_card_purchase_count, 0) AS annual_card_purchase_count")
                .contains("p.id IN (")
                .contains("<include refid=\"ProfileAnnualCardPurchaseProfileIdSelect\"/>");
    }

    @Test
    void profileCouponHoldingsFallbackAmountAndThresholdToTemplatePayload() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/MemberAdminMapper.xml"
        ));
        String couponHoldingSelect = section(
                mapperXml,
                "<select id=\"findProfileCouponHoldingRows\"",
                "</select>"
        );

        assertThat(couponHoldingSelect)
                .contains("tpl.payload ->> 'amountText'")
                .contains("tpl.payload ->> 'discountText'")
                .contains("tpl.payload ->> 'discountAmountCent'")
                .contains("tpl.payload ->> 'amountCent'")
                .contains("tpl.payload ->> 'thresholdText'")
                .contains("tpl.payload ->> 'useThresholdText'")
                .contains("tpl.payload ->> 'thresholdAmountCent'")
                .contains("tpl.payload ->> 'minSpendCent'");
    }

    @Test
    void profileCouponPackagesUseOnlyRealPackageInstanceNo() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/MemberAdminMapper.xml"
        ));
        String couponPackageSelect = section(
                mapperXml,
                "<select id=\"findProfileCouponPackageRows\"",
                "</select>"
        );

        assertThat(couponPackageSelect)
                .contains("SELECT NULLIF(c.extra_payload ->> 'packageNo', '') AS package_no")
                .contains("NULLIF(c.extra_payload ->> 'packageNo', '') IS NOT NULL")
                .contains("package_instance_id")
                .contains("coupon_nos")
                .contains("coupon_instance_count")
                .doesNotContain("NULLIF(c.source_task_no, '')\n                       ) AS package_no")
                .doesNotContain("c.coupon_instance_no\n                       ) AS package_no");
    }

    @Test
    void memberAddressSearchIncludesRegisteredMemberPhone() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/MemberAdminMapper.xml"
        ));
        String countAddresses = section(
                mapperXml,
                "<select id=\"countAddresses\"",
                "</select>"
        );
        String findAddressRows = section(
                mapperXml,
                "<select id=\"findAddressRows\"",
                "</select>"
        );

        assertThat(countAddresses).contains("p.phone ILIKE CONCAT('%', #{keyword}, '%')");
        assertThat(findAddressRows).contains("p.phone ILIKE CONCAT('%', #{keyword}, '%')");
    }

    private static String section(String text, String start, String end) {
        int startIndex = text.indexOf(start);
        assertThat(startIndex).isNotNegative();
        int endIndex = text.indexOf(end, startIndex);
        assertThat(endIndex).isNotNegative();
        return text.substring(startIndex, endIndex + end.length());
    }
}
