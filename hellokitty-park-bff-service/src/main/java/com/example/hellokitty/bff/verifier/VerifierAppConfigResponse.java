package com.example.hellokitty.bff.verifier;

public record VerifierAppConfigResponse(
        String apiBaseUrl,
        int latestVersionCode,
        String latestVersionName,
        String apkUrl,
        boolean forceUpdate,
        String releaseNotes
) {
}
