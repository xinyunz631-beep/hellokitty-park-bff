package com.example.hellokitty.bff.crm;

import java.time.OffsetDateTime;

/**
 * Front-facing member code payload without internal member identifiers.
 */
public record BffCrmMemberCodeView(
        String qrContent,
        boolean legacyBound,
        OffsetDateTime updatedAt
) {
}
