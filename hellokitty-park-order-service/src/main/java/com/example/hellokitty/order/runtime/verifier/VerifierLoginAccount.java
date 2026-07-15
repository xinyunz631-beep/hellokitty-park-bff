package com.example.hellokitty.order.runtime.verifier;

/**
 * 核销应用登录账号凭据。
 */
public record VerifierLoginAccount(
        String accountNo,
        String username,
        String displayName,
        String passwordHash,
        String status
) {
}
