package com.example.stats;

import com.example.common.config.RabbitMQConfig;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Stats Consumer tự khai báo stats_queue và bind vào Fanout Exchange "course_registration"
 * mà hoàn toàn không cần chỉnh sửa Registration Service hay RabbitMQConfig dùng chung.
 */
@SpringBootApplication
public class StatsConsumerApplication {

    public static final String STATS_QUEUE = "stats_queue";

    public static void main(String[] args) {
        SpringApplication.run(StatsConsumerApplication.class, args);
    }

    @Bean
    public FanoutExchange courseExchange() {
        return new FanoutExchange(RabbitMQConfig.EXCHANGE, true, false);
    }

    @Bean
    public Queue statsQueue() {
        return new Queue(STATS_QUEUE, true);
    }

    @Bean
    public Binding statsBinding(Queue statsQueue, FanoutExchange courseExchange) {
        return BindingBuilder.bind(statsQueue).to(courseExchange);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}

