package com.nipun.system.shared.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

import static org.assertj.core.api.Assertions.assertThat;

class RedisConfigTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(RedisAutoConfiguration.class))
            .withUserConfiguration(RedisConfig.class)
            .withPropertyValues("spring.data.redis.host=redis", "spring.data.redis.port=6379");

    @Test
    void configuresProductionRedisCredentials() {
        contextRunner.withPropertyValues("spring.data.redis.password=production-test-password")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    var configuration = context.getBean(LettuceConnectionFactory.class)
                            .getStandaloneConfiguration();
                    assertThat(configuration.getHostName()).isEqualTo("redis");
                    assertThat(configuration.getPort()).isEqualTo(6379);
                    assertThat(configuration.getPassword().get())
                            .isEqualTo("production-test-password".toCharArray());
                });
    }

    @Test
    void supportsDevelopmentRedisWithoutPassword() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            var configuration = context.getBean(LettuceConnectionFactory.class)
                    .getStandaloneConfiguration();
            assertThat(configuration.getPassword().isPresent()).isFalse();
        });
    }
}
