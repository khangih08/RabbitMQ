package com.example.registration.config;

import com.example.common.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Nhập cấu hình Topology RabbitMQ dùng chung và chủ động khai báo Exchange/Queue khi khởi động.
 */
@Configuration
@Import(RabbitMQConfig.class)
public class PublisherConfig {

    private static final Logger log = LoggerFactory.getLogger(PublisherConfig.class);

    @Bean
    @ConditionalOnProperty(name = "app.rabbitmq.declare-on-startup", havingValue = "true", matchIfMissing = true)
    public ApplicationRunner declareTopologyOnStartup(AmqpAdmin amqpAdmin) {
        return args -> {
            try {
                amqpAdmin.initialize();
                log.info("Da khai bao thanh cong RabbitMQ Topology (Fanout Exchange: {})", RabbitMQConfig.EXCHANGE);
            } catch (Exception ex) {
                log.warn("Chua the ket noi RabbitMQ ngay khi khoi dong ({}). Topology se tu dong khai bao khi gui message.",
                        ex.getMessage());
            }
        };
    }
}

