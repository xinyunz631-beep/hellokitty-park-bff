FROM rabbitmq:4.2-management

ADD https://github.com/rabbitmq/rabbitmq-delayed-message-exchange/releases/download/v4.2.0/rabbitmq_delayed_message_exchange-4.2.0.ez /opt/rabbitmq/plugins/rabbitmq_delayed_message_exchange-4.2.0.ez

RUN chmod 0644 /opt/rabbitmq/plugins/rabbitmq_delayed_message_exchange-4.2.0.ez \
    && chown rabbitmq:rabbitmq /opt/rabbitmq/plugins/rabbitmq_delayed_message_exchange-4.2.0.ez \
    && rabbitmq-plugins enable --offline rabbitmq_delayed_message_exchange
