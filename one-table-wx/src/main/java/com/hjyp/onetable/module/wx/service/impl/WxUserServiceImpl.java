package com.hjyp.onetable.module.wx.service.impl;

import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.bean.WxMaJscode2SessionResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hjyp.onetable.common.exception.BizException;
import com.hjyp.onetable.infrastructure.util.WxStpUtil;
import com.hjyp.onetable.module.wx.dto.WxLoginVO;
import com.hjyp.onetable.module.wx.dto.WxSessionDTO;
import com.hjyp.onetable.module.wx.entity.WxUser;
import com.hjyp.onetable.module.wx.mapper.WxUserMapper;
import com.hjyp.onetable.module.wx.service.WxUserService;
import lombok.RequiredArgsConstructor;
import me.chanjar.weixin.common.error.WxErrorException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class WxUserServiceImpl implements WxUserService {

    private final WxUserMapper wxUserMapper;
    private final WxMaService wxMaService;

    @Override
    public WxLoginVO login(String code) {
        // 1. 换 openid（code 只能用一次，失败直接抛业务异常）
        WxSessionDTO session = code2Session(code);
        String openid = session.getOpenid();

        // 2. 查用户，查不到就自动注册
        WxUser user = wxUserMapper.selectOne(
                new LambdaQueryWrapper<WxUser>().eq(WxUser::getOpenid, openid));

        if (user == null) {
            user = new WxUser();
            user.setOpenid(openid);
            user.setUnionid(session.getUnionid());
            user.setStatus(1);
            user.setLastLoginTime(LocalDateTime.now());
            try {
                wxUserMapper.insert(user);        // id 由雪花算法生成
            } catch (DuplicateKeyException e) {
                // 并发首次登录：uk_openid 兜底，别人已插入 → 重查
                user = wxUserMapper.selectOne(
                        new LambdaQueryWrapper<WxUser>().eq(WxUser::getOpenid, openid));
            }
        } else {
            user.setLastLoginTime(LocalDateTime.now());
            wxUserMapper.updateById(user);
        }

        // 3. 签 token（token 值写进 Sa-Token，session_key 这里直接丢弃，见 §6.1）
        WxStpUtil.login(user.getId());

        // 4. 组装返回
        return new WxLoginVO(WxStpUtil.getTokenValue(), user);
    }

    private WxSessionDTO code2Session(String code) {
        try {
            WxMaJscode2SessionResult result = wxMaService.getUserService().getSessionInfo(code);
            WxSessionDTO dto = new WxSessionDTO();
            dto.setOpenid(result.getOpenid());
            dto.setSessionKey(result.getSessionKey());
            dto.setUnionid(result.getUnionid());
            return dto;
        } catch (WxErrorException e) {
            throw new BizException("微信登录失败：" + e.getMessage());
        }
    }
}
