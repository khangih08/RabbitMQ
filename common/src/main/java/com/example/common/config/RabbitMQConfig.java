package com.example.common.config;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Cấu hình Topology RabbitMQ dùng chung cho mô hình Publish/Subscribe (Fanout Exchange).
 */
@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "course_registration";

    public static final String EMAIL_QUEUE = "email_queue";
    public static final String TUITION_QUEUE = "tuition_queue";
    public static final String SCHEDULE_QUEUE = "schedule_queue";

    // Queue dùng chung chỉ phục vụ kiểm thử Câu 2 (Competing Consumers)
    public static final String SHARED_QUEUE = "shared_queue";

    @Bean
    public FanoutExchange courseExchange() {
        return new FanoutExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue emailQueue() {
        return new Queue(EMAIL_QUEUE, true);
    }

    @Bean
    public Queue tuitionQueue() {
        return new Queue(TUITION_QUEUE, true);
    }

    @Bean
    public Queue scheduleQueue() {
        return new Queue(SCHEDULE_QUEUE, true);
    }

    @Bean
    public Declarables bindings(
            FanoutExchange courseExchange,
            Queue emailQueue,
            Queue tuitionQueue,
            Queue scheduleQueue) {
        return new Declarables(
                BindingBuilder.bind(emailQueue).to(courseExchange),
                BindingBuilder.bind(tuitionQueue).to(courseExchange),
                BindingBuilder.bind(scheduleQueue).to(courseExchange)
        );
    }

    /**
     * Khai báo thêm shared_queue khi kích hoạt profile "competing" (kiểm thử Câu 2).
     */
    @Bean
    @Profile("competing")
    public Declarables sharedQueueDeclarables(FanoutExchange courseExchange) {
        Queue sharedQueue = new Queue(SHARED_QUEUE, true);
        return new Declarables(
                sharedQueue,
                BindingBuilder.bind(sharedQueue).to(courseExchange)
        );
    }

    /**
     * Sử dụng Jackson để chuyển đổi đối tượng Java <-> JSON (mặc định DeliveryMode = PERSISTENT).
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}

