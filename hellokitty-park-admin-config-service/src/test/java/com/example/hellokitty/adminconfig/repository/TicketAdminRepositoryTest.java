package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.mapper.TicketAdminMapper;
import com.example.hellokitty.adminconfig.mapper.TicketAdminMapper.TicketInstanceOperationLogRow;
import com.example.hellokitty.adminconfig.mapper.TicketAdminMapper.TicketInstanceRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketAdminRepositoryTest {

    private final TicketAdminMapper mapper = mock(TicketAdminMapper.class);

    private final TicketAdminRepository repository = new TicketAdminRepository(
            mapper,
            new ObjectMapper()
    );

    @Test
    void instancesReadsStorageAndMapsFrontendFields() {
        TicketInstanceRow row = ticketRow("unused");
        when(mapper.countTicketInstances(eq("TK"), eq("ORD"), eq("TICKET_DAY"), eq("unused"))).thenReturn(1L);
        when(mapper.findTicketInstances(eq("TK"), eq("ORD"), eq("TICKET_DAY"), eq("unused"), eq(20), eq(0)))
                .thenReturn(List.of(row));

        PageResult<Map<String, Object>> response = repository.instances(
                " TK ",
                " ORD ",
                " TICKET_DAY ",
                "unused",
                1,
                20
        );

        assertThat(response.total()).isEqualTo(1L);
        assertThat(response.list()).hasSize(1);
        Map<String, Object> item = response.list().get(0);
        assertThat(item.get("ticketNo")).isEqualTo("TK-1");
        assertThat(item.get("orderNo")).isEqualTo("ORD-1");
        assertThat(item.get("productId")).isEqualTo("TICKET_DAY");
        assertThat(item.get("productName")).isEqualTo("单日票");
        assertThat(item.get("memberNameMasked")).isEqualTo("张*");
        assertThat(item.get("holderMobileMasked")).isEqualTo("138****8000");
        assertThat(item.get("status")).isEqualTo("unused");
        assertThat(item.get("operationLogs")).isNull();
    }

    @Test
    void instanceIncludesOperationLogs() {
        when(mapper.findTicketInstanceByNo("TK-1")).thenReturn(ticketRow("partiallyUsed"));
        when(mapper.findTicketInstanceOperationLogs("TK-1"))
                .thenReturn(List.of(operationLog("verify", "unused", "partiallyUsed")));

        Map<String, Object> response = repository.instance("TK-1");

        assertThat(response.get("ticketNo")).isEqualTo("TK-1");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> logs = (List<Map<String, Object>>) response.get("operationLogs");
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).get("operationType")).isEqualTo("verify");
        assertThat(logs.get(0).get("afterStatus")).isEqualTo("partiallyUsed");
    }

    @Test
    void voidInstanceRequiresReason() {
        when(mapper.findTicketInstanceByNo("TK-1")).thenReturn(ticketRow("unused"));

        assertThatThrownBy(() -> repository.voidInstance("TK-1", Map.of()))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_PARAM_INVALID");

        verify(mapper, never()).updateTicketInstanceVoided(anyString(), anyString(), any());
    }

    @Test
    void voidInstanceRejectsNonVoidableStatus() {
        when(mapper.findTicketInstanceByNo("TK-1")).thenReturn(ticketRow("used"));

        assertThatThrownBy(() -> repository.voidInstance("TK-1", Map.of("reason", "重复入园")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ADMIN_TICKET_INSTANCE_VOID_STATUS_INVALID");

        verify(mapper, never()).updateTicketInstanceVoided(anyString(), anyString(), any());
    }

    @Test
    void voidInstancePersistsStatusAndOperationLog() {
        when(mapper.findTicketInstanceByNo("TK-1"))
                .thenReturn(ticketRow("unused"))
                .thenReturn(ticketRow("voided"));
        when(mapper.updateTicketInstanceVoided(eq("TK-1"), eq("客服A"), any())).thenReturn(1);
        when(mapper.findTicketInstanceOperationLogs("TK-1"))
                .thenReturn(List.of(operationLog("void", "unused", "voided")));

        Map<String, Object> response = repository.voidInstance("TK-1", Map.of(
                "reason", "误购作废",
                "operator", "客服A"
        ));

        verify(mapper).updateTicketInstanceVoided(eq("TK-1"), eq("客服A"), any());
        ArgumentCaptor<String> requestCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertTicketInstanceOperationLog(
                anyString(),
                eq("TK-1"),
                eq("ORD-1"),
                eq("void"),
                eq("admin"),
                eq("客服A"),
                eq("南门闸机"),
                eq("unused"),
                eq("voided"),
                eq("误购作废"),
                eq("误购作废"),
                requestCaptor.capture(),
                anyString(),
                any()
        );
        assertThat(requestCaptor.getValue()).contains("误购作废");
        assertThat(response.get("status")).isEqualTo("voided");
        assertThat(response.get("remainingUseTimes")).isEqualTo(0);
    }

    @Test
    void resendInstancePersistsCounterAndOperationLog() {
        when(mapper.findTicketInstanceByNo("TK-1"))
                .thenReturn(ticketRow("unused"))
                .thenReturn(ticketRow("unused"));
        when(mapper.updateTicketInstanceResent(eq("TK-1"), eq("当前用户"), any())).thenReturn(1);
        when(mapper.findTicketInstanceOperationLogs("TK-1"))
                .thenReturn(List.of(operationLog("resend", "unused", "unused")));

        Map<String, Object> response = repository.resendInstance("TK-1");

        verify(mapper).updateTicketInstanceResent(eq("TK-1"), eq("当前用户"), any());
        verify(mapper).insertTicketInstanceOperationLog(
                anyString(),
                eq("TK-1"),
                eq("ORD-1"),
                eq("resend"),
                eq("admin"),
                eq("当前用户"),
                eq("南门闸机"),
                eq("unused"),
                eq("unused"),
                eq("补发票码"),
                eq("补发票码"),
                anyString(),
                anyString(),
                any()
        );
        assertThat(response.get("status")).isEqualTo("unused");
    }

    private TicketInstanceRow ticketRow(String status) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-12T10:00:00+08:00");
        return new TicketInstanceRow(
                "TK-1",
                "ORD-1",
                "ITEM-1",
                "TICKET_DAY",
                "TICKET_DAY",
                "单日票",
                "adult",
                "成人票",
                "MBR-1",
                "张*",
                "张*",
                "138****8000",
                "310***********001",
                LocalDate.parse("2026-06-15"),
                now.minusDays(1),
                now.plusDays(30),
                status,
                1,
                "voided".equals(status) ? 0 : 1,
                0,
                "none",
                "miniProgram",
                "南门闸机",
                null,
                now.minusHours(1),
                "voided".equals(status) ? now : null,
                null,
                null,
                null,
                0,
                now.minusHours(2),
                now
        );
    }

    private TicketInstanceOperationLogRow operationLog(String operationType, String beforeStatus, String afterStatus) {
        return new TicketInstanceOperationLogRow(
                "LOG-1",
                "TK-1",
                "ORD-1",
                operationType,
                "success",
                "admin",
                "客服A",
                "南门闸机",
                beforeStatus,
                afterStatus,
                "操作原因",
                "操作备注",
                OffsetDateTime.parse("2026-06-12T10:10:00+08:00")
        );
    }
}
