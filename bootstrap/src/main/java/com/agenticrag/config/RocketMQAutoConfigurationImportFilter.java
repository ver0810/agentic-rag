package com.agenticrag.config;

import org.springframework.boot.autoconfigure.AutoConfigurationImportFilter;
import org.springframework.boot.autoconfigure.AutoConfigurationMetadata;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;

/**
 * Conditionally exclude the RocketMQ Spring Boot auto-configuration when the
 * application-level message queue switch is disabled.
 * <p>
 * This prevents {@code RocketMQMessageListenerBeanPostProcessor} and the default
 * {@code DefaultMQProducer} from being created (and failing on startup) when
 * {@code agenticrag.mq.enabled=false} or when the property is missing.
 */
public class RocketMQAutoConfigurationImportFilter implements AutoConfigurationImportFilter, EnvironmentAware {

    private static final String ROCKETMQ_AUTO_CONFIGURATION =
            "org.apache.rocketmq.spring.autoconfigure.RocketMQAutoConfiguration";
    private static final String MQ_ENABLED_PROPERTY = "agenticrag.mq.enabled";

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public boolean[] match(String[] autoConfigurationClasses, AutoConfigurationMetadata autoConfigurationMetadata) {
        boolean mqEnabled = environment.getProperty(MQ_ENABLED_PROPERTY, Boolean.class, false);
        boolean[] result = new boolean[autoConfigurationClasses.length];
        for (int i = 0; i < autoConfigurationClasses.length; i++) {
            String candidate = autoConfigurationClasses[i];
            if (candidate == null) {
                result[i] = true;
            } else if (ROCKETMQ_AUTO_CONFIGURATION.equals(candidate)) {
                result[i] = mqEnabled;
            } else {
                result[i] = true;
            }
        }
        return result;
    }
}
