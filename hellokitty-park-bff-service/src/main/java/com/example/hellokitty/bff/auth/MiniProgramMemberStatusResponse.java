package com.example.hellokitty.bff.auth;

import java.util.Map;

/**
 * 当前 token 对应的会员登录状态。
 *
 * @param memberLoggedIn true 表示已查询到带手机号的会员资料
 * @param memberInfo     会员基础信息；未成为会员或未授权手机号时为 null
 */
public record MiniProgramMemberStatusResponse(
        boolean memberLoggedIn,
        MiniProgramMemberInfoView memberInfo,
        Map<String, Object> newUserGift
) {
}
