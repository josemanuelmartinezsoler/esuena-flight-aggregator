package com.esuena.search.testsupport;

import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.testcontainers.containers.GenericContainer;

import java.time.Duration;

public final class RedisTestConnections {

    public static final int REDIS_PORT = 6379;

    public static final int PORT_WITH_NOTHING_LISTENING = 1;

    private RedisTestConnections() {
    }

    public static GenericContainer<?> newRedisContainer() {
        return new GenericContainer<>("redis:7-alpine").withExposedPorts(REDIS_PORT);
    }

    public static LettuceConnectionFactory connectTo(GenericContainer<?> redis) {
        return startedConnectionFactory(redis.getHost(), redis.getMappedPort(REDIS_PORT));
    }

    public static LettuceConnectionFactory connectToARedisThatIsDown() {
        return startedConnectionFactory("localhost", PORT_WITH_NOTHING_LISTENING);
    }

    private static LettuceConnectionFactory startedConnectionFactory(String host, int port) {
        return startedConnectionFactory(new RedisStandaloneConfiguration(host, port));
    }

    private static LettuceConnectionFactory startedConnectionFactory(RedisStandaloneConfiguration redisAddress) {
        LettuceClientConfiguration shortTimeouts = LettuceClientConfiguration.builder()
                .commandTimeout(Duration.ofMillis(500))
                .build();
        LettuceConnectionFactory connectionFactory = new LettuceConnectionFactory(redisAddress, shortTimeouts);
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        return connectionFactory;
    }
}
