package com.agenticrag;

import com.agenticrag.user.ai.config.AiProviderCatalogProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling
@EnableConfigurationProperties(AiProviderCatalogProperties.class)
public class AgenticragApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgenticragApplication.class, args);
    }

}
