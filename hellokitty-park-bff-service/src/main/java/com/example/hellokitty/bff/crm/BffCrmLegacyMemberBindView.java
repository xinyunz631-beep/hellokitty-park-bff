package com.example.hellokitty.bff.crm;

import java.time.OffsetDateTime;

/**
 * Front-facing legacy bind result without internal member numbers.
 */
public record BffCrmLegacyMemberBindView(
        String phone,
        boolean bound,
        String message,
        OffsetDateTime updatedAt
) {
}
