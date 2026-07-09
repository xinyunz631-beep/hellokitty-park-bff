package com.example.hellokitty.adminconfig.security;

/**
 * 管理后台 API 权限定义。
 */
public record AdminConsoleApiPermission(String permissionCode, String apiPath) {
}
