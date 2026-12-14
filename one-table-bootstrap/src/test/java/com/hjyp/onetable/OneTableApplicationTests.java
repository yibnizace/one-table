package com.hjyp.onetable;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 上下文加载自检。
 * <p>
 * 注意：该测试会真实初始化 DataSource 与 Redis 连接，
 * 本地没有 MySQL / Redis 时请用 {@code mvn test -DskipTests} 或先启动容器。
 */
@SpringBootTest
class OneTableApplicationTests {

    @Test
    void contextLoads() {
    }

}
