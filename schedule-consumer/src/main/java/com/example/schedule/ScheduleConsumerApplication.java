package com.example.schedule;

import com.example.common.config.RabbitMQConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(RabbitMQConfig.class)
public class ScheduleConsumerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScheduleConsumerApplication.class, args);
    }
}

