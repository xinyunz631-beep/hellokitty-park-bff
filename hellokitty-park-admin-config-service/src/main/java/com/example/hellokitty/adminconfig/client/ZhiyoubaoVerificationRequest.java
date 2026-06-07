package com.example.hellokitty.adminconfig.client;

/**
 * admin-config 调用 thirdparty-service 的智游宝核销请求。
 */
public record ZhiyoubaoVerificationRequest(String couponCode, String deviceNo) {
}
