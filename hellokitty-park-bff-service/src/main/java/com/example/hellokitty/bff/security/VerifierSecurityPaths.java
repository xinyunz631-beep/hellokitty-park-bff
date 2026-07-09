package com.example.hellokitty.bff.security;

import java.util.List;

/**
 * 商米核销应用受 JWT 保护的 BFF 路径。
 */
public final class VerifierSecurityPaths {

    public static final List<String> PROTECTED_PATHS = List.of(
            "/api/bff/verifier/ticket-verifications/**",
            "/api/bff/verifier/coupon-verifications/**"
    );

    private VerifierSecurityPaths() {
    }
}
