package com.example.tuition;

import com.example.common.config.RabbitMQConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(RabbitMQConfig.class)
public class TuitionConsumerApplication {

    public static void main(String[] args) {
        SpringApplication.run(TuitionConsumerApplication.class, args);
    }
}

