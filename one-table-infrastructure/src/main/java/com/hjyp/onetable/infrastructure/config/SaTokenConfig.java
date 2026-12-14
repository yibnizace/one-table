package com.hjyp.onetable.infrastructure.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Collections;
import java.util.List;

/**
 * Sa-Token 配置：wx（小程序）与 web（后台）两套独立账号体系。
 * <p>
 * 两个 StpLogic 各自维护 token，C 端 token 无法访问后台接口，从框架层就切开。
 * 业务代码里分别用 {@code WxStpUtil} / {@code WebStpUtil} 操作。
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    /** 免登录白名单 */
    private static final String[] EXCLUDE_PATHS = {
            "/wx/login", "/wx/ping",
            "/web/login", "/web/ping"
    };

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handle -> {

            // 小程序端：/wx/** 走 wx 账号体系
            SaRouter.match("/wx/**")
                    .notMatch(EXCLUDE_PATHS)
                    .check(r -> stpWxLogic().checkLogin());

            // 后台端：/web/** 走 web 账号体系
            SaRouter.match("/web/**")
                    .notMatch(EXCLUDE_PATHS)
                    .check(r -> stpWebLogic().checkLogin());

        })).addPathPatterns("/**");
    }

    /**
     * 权限数据来源。
     * <p>
     * 等后台 RBAC 建好后再接数据库：按 loginType 区分查 wx 用户还是 web 管理员。
     */
    @Bean
    public StpInterface stpInterface() {
        return new StpInterface() {
            @Override
            public List<String> getPermissionList(Object loginId, String loginType) {
                // TODO 接入 sys_menu / sys_role 后实现
                return Collections.emptyList();
            }

            @Override
            public List<String> getRoleList(Object loginId, String loginType) {
                // TODO 接入 sys_role 后实现
                return Collections.emptyList();
            }
        };
    }

    /** 小程序端账号体系 */
    @Bean
    public StpLogic stpWxLogic() {
        return new StpLogic("wx");
    }

    /** 后台端账号体系（@Primary：未指定 loginType 时默认走这个） */
    @Bean
    @Primary
    public StpLogic stpWebLogic() {
        return new StpLogic("web");
    }
}
