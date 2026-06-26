package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.repository.MemberAdminRepository;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MemberAdminServiceTest {

    private final MemberAdminRepository repository = mock(MemberAdminRepository.class);

    private final MemberAdminService service = new MemberAdminService(repository);

    @Test
    void createProfileExportUsesAuthenticatedOperator() {
        when(repository.createProfileExport(any())).thenReturn(Map.of("taskId", "MEM-1"));
        AdminConsoleUser user = new AdminConsoleUser(
                "ACC_ADMIN_UAT",
                "admin",
                "管理员",
                "token-1",
                Instant.parse("2026-06-26T12:00:00Z"),
                true
        );

        service.createProfileExport(user, Map.of(
                "operator", "前端伪造值",
                "exportFormat", "xlsx"
        ));

        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(repository).createProfileExport(payloadCaptor.capture());
        assertThat(payloadCaptor.getValue()).containsEntry("operator", "ACC_ADMIN_UAT/admin");
    }

    @Test
    void createExportUsesAuthenticatedOperator() {
        when(repository.createExport(any())).thenReturn(Map.of("taskId", "MEM-1"));
        AdminConsoleUser user = new AdminConsoleUser(
                "ACC_ADMIN_UAT",
                "admin",
                "管理员",
                "token-1",
                Instant.parse("2026-06-26T12:00:00Z"),
                true
        );

        service.createExport(user, Map.of(
                "operator", "前端伪造值",
                "exportObject", "memberProfile"
        ));

        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(repository).createExport(payloadCaptor.capture());
        assertThat(payloadCaptor.getValue()).containsEntry("operator", "ACC_ADMIN_UAT/admin");
    }
}
