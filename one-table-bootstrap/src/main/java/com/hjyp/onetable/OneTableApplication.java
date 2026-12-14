package com.hjyp.onetable;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 启动类。
 * <p>
 * {@code scanBasePackages} 指向包根，这样 common / infrastructure / wx / web 各模块的
 * Bean 都能被扫描到（它们都在 com.hjyp.onetable 之下）。
 */
@SpringBootApplication(scanBasePackages = "com.hjyp.onetable")
public class OneTableApplication {

    public static void main(String[] args) {
        SpringApplication.run(OneTableApplication.class, args);
    }

}
