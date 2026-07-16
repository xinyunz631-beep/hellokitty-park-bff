package com.example.hellokitty.order.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;

import static org.assertj.core.api.Assertions.assertThat;

class OrderRabbitConfigurationTest {

    @Test
    void zhiyoubaoDeadLetterTopologyShouldBeDurable() {
        OrderRabbitConfiguration configuration = new OrderRabbitConfiguration();
        DirectExchange exchange = configuration.zhiyoubaoStatusDeadLetterExchange();
        Queue queue = configuration.zhiyoubaoStatusDeadLetterQueue();
        Binding binding = configuration.zhiyoubaoStatusDeadLetterBinding(queue, exchange);

        assertThat(exchange.getName())
                .isEqualTo(OrderRabbitConfiguration.ZHIYOUBAO_STATUS_DEAD_LETTER_EXCHANGE);
        assertThat(exchange.isDurable()).isTrue();
        assertThat(queue.getName())
                .isEqualTo(OrderRabbitConfiguration.ZHIYOUBAO_STATUS_DEAD_LETTER_QUEUE);
        assertThat(queue.isDurable()).isTrue();
        assertThat(binding.getExchange())
                .isEqualTo(OrderRabbitConfiguration.ZHIYOUBAO_STATUS_DEAD_LETTER_EXCHANGE);
        assertThat(binding.getDestination())
                .isEqualTo(OrderRabbitConfiguration.ZHIYOUBAO_STATUS_DEAD_LETTER_QUEUE);
        assertThat(binding.getRoutingKey())
                .isEqualTo(OrderRabbitConfiguration.ZHIYOUBAO_STATUS_DEAD_LETTER_ROUTING_KEY);
    }
}
