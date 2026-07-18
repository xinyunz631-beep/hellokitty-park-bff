package com.example.hellokitty.order.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 订单服务消费支付成功消息。
 */
@Configuration
public class OrderRabbitConfiguration {

    public static final String PAYMENT_PAID_QUEUE = "hellokitty.order.payment-paid.queue";

    public static final String ZHIYOUBAO_STATUS_CALLBACK_QUEUE = "hellokitty.order.zhiyoubao-status.queue";

    public static final String ZHIYOUBAO_STATUS_DEAD_LETTER_EXCHANGE =
            "hellokitty.order.zhiyoubao-status.dlx";

    public static final String ZHIYOUBAO_STATUS_DEAD_LETTER_QUEUE =
            "hellokitty.order.zhiyoubao-status.dlq";

    public static final String ZHIYOUBAO_STATUS_DEAD_LETTER_ROUTING_KEY =
            "order.zhiyoubao.status.dead";

    public static final String POS_SALE_CONFIRMED_QUEUE = "hellokitty.order.pos-sale.queue";

    public static final String POS_RETURN_CONFIRMED_QUEUE = "hellokitty.order.pos-return.queue";

    public static final String POS_SYNC_DEAD_LETTER_EXCHANGE = "hellokitty.order.pos-sync.dlx";

    public static final String POS_SALE_DEAD_LETTER_QUEUE = "hellokitty.order.pos-sale.dlq";

    public static final String POS_RETURN_DEAD_LETTER_QUEUE = "hellokitty.order.pos-return.dlq";

    public static final String POS_SALE_DEAD_LETTER_ROUTING_KEY = "order.pos.sale.dead";

    public static final String POS_RETURN_DEAD_LETTER_ROUTING_KEY = "order.pos.return.dead";

    @Bean
    public TopicExchange orderPaymentExchange(
            @Value("${hellokitty.order.mq.exchange:hellokitty.order.exchange}") String exchange
    ) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public Queue orderPaymentPaidQueue() {
        return new Queue(PAYMENT_PAID_QUEUE, true);
    }

    @Bean
    public Binding orderPaymentPaidBinding(
            Queue orderPaymentPaidQueue,
            TopicExchange orderPaymentExchange,
            @Value("${hellokitty.order.mq.payment-paid-routing-key:order.payment.paid}") String routingKey
    ) {
        return BindingBuilder.bind(orderPaymentPaidQueue).to(orderPaymentExchange).with(routingKey);
    }

    @Bean
    public Queue zhiyoubaoStatusCallbackQueue() {
        return new Queue(ZHIYOUBAO_STATUS_CALLBACK_QUEUE, true);
    }

    @Bean
    public Binding zhiyoubaoStatusCallbackBinding(
            Queue zhiyoubaoStatusCallbackQueue,
            TopicExchange orderPaymentExchange,
            @Value("${hellokitty.order.mq.zhiyoubao-status-callback-routing-key:order.zhiyoubao.status.callback}") String routingKey
    ) {
        return BindingBuilder.bind(zhiyoubaoStatusCallbackQueue).to(orderPaymentExchange).with(routingKey);
    }

    @Bean
    public DirectExchange zhiyoubaoStatusDeadLetterExchange() {
        return new DirectExchange(ZHIYOUBAO_STATUS_DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue zhiyoubaoStatusDeadLetterQueue() {
        return new Queue(ZHIYOUBAO_STATUS_DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Binding zhiyoubaoStatusDeadLetterBinding(
            Queue zhiyoubaoStatusDeadLetterQueue,
            DirectExchange zhiyoubaoStatusDeadLetterExchange
    ) {
        return BindingBuilder.bind(zhiyoubaoStatusDeadLetterQueue)
                .to(zhiyoubaoStatusDeadLetterExchange)
                .with(ZHIYOUBAO_STATUS_DEAD_LETTER_ROUTING_KEY);
    }

    /**
     * POS 销售成交同步队列；失败消息进 DLQ，避免线下单静默丢失，可人工重放。
     */
    @Bean
    public Queue posSaleConfirmedQueue() {
        return QueueBuilder.durable(POS_SALE_CONFIRMED_QUEUE)
                .withArgument("x-dead-letter-exchange", POS_SYNC_DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", POS_SALE_DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding posSaleConfirmedBinding(
            Queue posSaleConfirmedQueue,
            TopicExchange orderPaymentExchange,
            @Value("${hellokitty.order.mq.pos-sale-confirmed-routing-key:order.pos.sale.confirmed}") String routingKey
    ) {
        return BindingBuilder.bind(posSaleConfirmedQueue).to(orderPaymentExchange).with(routingKey);
    }

    /**
     * POS 退货成交同步队列；失败消息进 DLQ，可人工重放。
     */
    @Bean
    public Queue posReturnConfirmedQueue() {
        return QueueBuilder.durable(POS_RETURN_CONFIRMED_QUEUE)
                .withArgument("x-dead-letter-exchange", POS_SYNC_DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", POS_RETURN_DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding posReturnConfirmedBinding(
            Queue posReturnConfirmedQueue,
            TopicExchange orderPaymentExchange,
            @Value("${hellokitty.order.mq.pos-return-confirmed-routing-key:order.pos.return.confirmed}") String routingKey
    ) {
        return BindingBuilder.bind(posReturnConfirmedQueue).to(orderPaymentExchange).with(routingKey);
    }

    @Bean
    public DirectExchange posSyncDeadLetterExchange() {
        return new DirectExchange(POS_SYNC_DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue posSaleDeadLetterQueue() {
        return new Queue(POS_SALE_DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Queue posReturnDeadLetterQueue() {
        return new Queue(POS_RETURN_DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Binding posSaleDeadLetterBinding(
            Queue posSaleDeadLetterQueue,
            DirectExchange posSyncDeadLetterExchange
    ) {
        return BindingBuilder.bind(posSaleDeadLetterQueue)
                .to(posSyncDeadLetterExchange)
                .with(POS_SALE_DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public Binding posReturnDeadLetterBinding(
            Queue posReturnDeadLetterQueue,
            DirectExchange posSyncDeadLetterExchange
    ) {
        return BindingBuilder.bind(posReturnDeadLetterQueue)
                .to(posSyncDeadLetterExchange)
                .with(POS_RETURN_DEAD_LETTER_ROUTING_KEY);
    }
}
