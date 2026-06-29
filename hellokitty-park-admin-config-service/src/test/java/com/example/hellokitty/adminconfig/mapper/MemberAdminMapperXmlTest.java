package com.example.hellokitty.adminconfig.mapper;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class MemberAdminMapperXmlTest {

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
                .contains("<sql id=\"ProfileAnnualCardPurchaseProfileIdSelect\">")
                .contains("<include refid=\"ProfileAnnualCardPurchaseProfileIdSelect\"/>");
    }

    @Test
    void annualCardPurchaseFilterUsesOrderDrivenProfileIdSet() throws Exception {
        String mapperXml = Files.readString(Path.of(
                "src/main/resources/mapper/MemberAdminMapper.xml"
        ));

        assertThat(mapperXml)
                .contains("<sql id=\"ProfileAnnualCardPurchaseProfileIdSelect\">")
                .contains("WITH annual_purchase_user AS MATERIALIZED")
                .contains("CROSS JOIN LATERAL")
                .contains("p.id IN (")
                .contains("<include refid=\"ProfileAnnualCardPurchaseProfileIdSelect\"/>");
    }

    private static String section(String text, String start, String end) {
        int startIndex = text.indexOf(start);
        assertThat(startIndex).isNotNegative();
        int endIndex = text.indexOf(end, startIndex);
        assertThat(endIndex).isNotNegative();
        return text.substring(startIndex, endIndex + end.length());
    }
}
