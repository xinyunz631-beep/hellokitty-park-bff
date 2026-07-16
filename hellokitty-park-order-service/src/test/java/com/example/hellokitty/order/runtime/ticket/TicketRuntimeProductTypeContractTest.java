package com.example.hellokitty.order.runtime.ticket;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class TicketRuntimeProductTypeContractTest {

    @Test
    void ticketRuntimeRepositoryShouldAllowSameDayAndDoubleDayProductTypes() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/com/example/hellokitty/order/runtime/ticket/TicketRuntimeRepository.java"
        ));

        assertThat(source)
                .contains("\"sameDay\"")
                .contains("\"doubleDay\"");
    }
}
