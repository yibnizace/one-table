package com.hjyp.onetable.infrastructure.util;

import cn.dev33.satoken.stp.StpLogic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * 后台端登录态操作工具。
 * <p>
 * 对应 SaTokenConfig 中的 stpWebLogic，与小程序端 {@link WxStpUtil} 完全隔离。
 */
@Component
public class WebStpUtil {

    private static StpLogic stpLogic;

    @Autowired
    public void setStpLogic(@Qualifier("stpWebLogic") StpLogic stpLogic) {
        WebStpUtil.stpLogic = stpLogic;
    }

    /**
     * 登录：传管理员主键
     */
    public static void login(Object id) {
        stpLogic.login(id);
    }

    public static void logout() {
        stpLogic.logout();
    }

    public static boolean isLogin() {
        return stpLogic.isLogin();
    }

    /**
     * 校验登录，未登录抛 NotLoginException（由全局异常处理转 401）
     */
    public static void checkLogin() {
        stpLogic.checkLogin();
    }

    public static Object getLoginId() {
        return stpLogic.getLoginId();
    }

    public static Long getLoginIdAsLong() {
        return stpLogic.getLoginIdAsLong();
    }

    public static String getTokenValue() {
        return stpLogic.getTokenValue();
    }
}
