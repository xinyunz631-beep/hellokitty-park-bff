package com.example.hellokitty.thirdparty.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.Charset;
import java.util.Map;

/**
 * 按旧 POS 使用的 GB18030 编码输出 JSON，避免中文业务提示在终端侧乱码。
 */
@Component
public class PosLegacyResponseEncoder {

    static final Charset POS_CHARSET = Charset.forName("GB18030");

    private static final MediaType POS_JSON = MediaType.parseMediaType("application/json;charset=GB18030");

    private final ObjectMapper objectMapper;

    public PosLegacyResponseEncoder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ResponseEntity<byte[]> encode(Map<String, Object> payload) {
        byte[] body = objectMapper.writeValueAsString(payload).getBytes(POS_CHARSET);
        return ResponseEntity.ok()
                .contentType(POS_JSON)
                .body(body);
    }
}
