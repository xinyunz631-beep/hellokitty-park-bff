package com.example.hellokitty.member.mapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CrmMemberLevelMapperTest {

    @Test
    void mapperShouldBindLatestManualLevelLookupByMember() throws Exception {
        Configuration configuration = loadMapper();
        BoundSql sql = configuration.getMappedStatement(CrmMemberLevelMapper.class.getName() + ".findLatestManualLevelCode")
                .getBoundSql(Map.of("memberNo", "MBR_HKP_LEVEL"));

        assertThat(configuration.hasMapper(CrmMemberLevelMapper.class)).isTrue();
        assertThat(sql.getParameterMappings()).extracting(ParameterMapping::getProperty).containsExactly("memberNo");
    }

    @Test
    void mapperShouldBindOptimisticLevelUpdateIncludingPreviousSnapshot() throws Exception {
        BoundSql sql = loadMapper().getMappedStatement(CrmMemberLevelMapper.class.getName() + ".updateLevelIfUnchanged")
                .getBoundSql(Map.of(
                        "memberNo", "MBR_HKP_LEVEL", "levelCode", "L3", "expectedLevelCode", "L1",
                        "expectedGrowthValue", 0L, "expectedUpdatedAt", OffsetDateTime.parse("2026-09-13T10:00:00+08:00")
                ));

        assertThat(sql.getParameterMappings()).extracting(ParameterMapping::getProperty)
                .containsExactly("levelCode", "memberNo", "expectedLevelCode", "expectedGrowthValue", "expectedUpdatedAt");
    }

    private Configuration loadMapper() throws Exception {
        String resource = "mapper/CrmMemberLevelMapper.xml";
        Configuration configuration = new Configuration();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(input).isNotNull();
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        return configuration;
    }
}
