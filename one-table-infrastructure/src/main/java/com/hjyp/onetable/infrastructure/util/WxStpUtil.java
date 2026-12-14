package com.hjyp.onetable.infrastructure.util;

import cn.dev33.satoken.stp.StpLogic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * 小程序端登录态操作工具（静态方法，便于在非 Spring 管理的类里调用）。
 * <p>
 * 对应 SaTokenConfig 中的 stpWxLogic，与后台端 {@link WebStpUtil} 完全隔离。
 */
@Component
public class WxStpUtil {

    private static StpLogic stpLogic;

    @Autowired
    public void setStpLogic(@Qualifier("stpWxLogic") StpLogic stpLogic) {
        WxStpUtil.stpLogic = stpLogic;
    }

    /** 登录：传用户主键 */
    public static void login(Object id) {
        stpLogic.login(id);
    }

    public static void logout() {
        stpLogic.logout();
    }

    public static boolean isLogin() {
        return stpLogic.isLogin();
    }

    /** 校验登录，未登录抛 NotLoginException（由全局异常处理转 401） */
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
