package com.example.common.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "course_registration";

    public static final String EMAIL_QUEUE = "email_queue";
    public static final String TUITION_QUEUE = "tuition_queue";
    public static final String SCHEDULE_QUEUE = "schedule_queue";

    public static final String SHARED_QUEUE = "shared_queue";

    @Bean
    public FanoutExchange courseExchange() {
        return new FanoutExchange(EXCHANGE, true, false);
    }

    // Chỉ khai báo 3 Queue riêng khi KHÔNG chạy competing
    @Bean
    @Profile("!competing")
    public Queue emailQueue() {
        return new Queue(EMAIL_QUEUE, true);
    }

    @Bean
    @Profile("!competing")
    public Queue tuitionQueue() {
        return new Queue(TUITION_QUEUE, true);
    }

    @Bean
    @Profile("!competing")
    public Queue scheduleQueue() {
        return new Queue(SCHEDULE_QUEUE, true);
    }

    // Binding riêng cho Publish/Subscribe
    @Bean
    @Profile("!competing")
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

    // Chỉ dùng shared_queue khi chạy competing
    @Bean
    @Profile("competing")
    public Declarables sharedQueueDeclarables(
            FanoutExchange courseExchange) {

        Queue sharedQueue = new Queue(SHARED_QUEUE, true);

        return new Declarables(
            sharedQueue,
            BindingBuilder.bind(sharedQueue).to(courseExchange)
        );
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
