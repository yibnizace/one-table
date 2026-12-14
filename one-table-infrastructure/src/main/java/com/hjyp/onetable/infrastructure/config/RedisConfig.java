package com.hjyp.onetable.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

/**
 * Redis 序列化配置。
 * <p>
 * 默认 RedisTemplate 用 JDK 序列化，值存进去是乱码、不可读、也不跨语言，所以这里改掉：
 * Key 用 String，Value 用 JSON。
 * <p>
 * 注意 Boot 4 的差异：JSON 序列化已切到 Jackson 3（{@code tools.jackson.*}），
 * 对应的序列化器是 {@link GenericJacksonJsonRedisSerializer}
 * （不是 Boot 3 时代的 GenericJackson2JsonRedisSerializer）。
 */
@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        // Key 序列化：String，这样 redis-cli 里能直接看懂 key
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);

        // Value 序列化：JSON + 类型信息
        // enableDefaultTyping 默认是关闭的，不显式开启的话，取出来会退化成 LinkedHashMap，
        // 强转业务对象时会抛 ClassCastException —— 这是最容易被忽略的一个坑。
        // 这里用白名单校验器而不是 enableUnsafeDefaultTyping()，避免任意类型反序列化风险。
        PolymorphicTypeValidator typeValidator = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("com.hjyp.onetable.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.lang.")
                .allowIfSubType("java.time.")
                .allowIfSubType("java.math.")
                .build();

        GenericJacksonJsonRedisSerializer jsonSerializer = GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(typeValidator)
                .build();

        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);

        template.afterPropertiesSet();
        return template;
    }

    // StringRedisTemplate 已由 Spring Boot 自动配置，做纯字符串操作时直接注入即可
}
