package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.auth.AdminConsoleCaptchaResponse;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * UAT 管理后台使用的轻量图形验证码服务。
 */
@Service
public class AdminConsoleCaptchaService {

    private static final int IMAGE_WIDTH = 150;

    private static final int IMAGE_HEIGHT = 48;

    private static final int CODE_LENGTH = 4;

    private static final Duration CAPTCHA_TTL = Duration.ofMinutes(5);

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final SecureRandom random = new SecureRandom();

    private final ConcurrentMap<String, CaptchaChallenge> challenges = new ConcurrentHashMap<>();

    public AdminConsoleCaptchaResponse generate() {
        purgeExpired();
        String code = randomCode();
        String captchaKey = UUID.randomUUID().toString().replace("-", "");
        challenges.put(captchaKey, new CaptchaChallenge(code, Instant.now().plus(CAPTCHA_TTL)));
        return new AdminConsoleCaptchaResponse(captchaKey, renderBase64Image(code), CAPTCHA_TTL.toSeconds());
    }

    public void verify(String captchaKey, String captchaCode) {
        if (!StringUtils.hasText(captchaKey) || !StringUtils.hasText(captchaCode)) {
            throw new BizException("ADMIN_AUTH_CAPTCHA_REQUIRED", "请输入图形验证码");
        }

        CaptchaChallenge challenge = challenges.remove(captchaKey.trim());
        if (challenge == null || !challenge.expiresAt().isAfter(Instant.now())) {
            throw new BizException("ADMIN_AUTH_CAPTCHA_EXPIRED", "图形验证码已过期，请刷新后重试");
        }
        if (!challenge.code().equals(normalizeCode(captchaCode))) {
            throw new BizException("ADMIN_AUTH_CAPTCHA_INVALID", "图形验证码错误");
        }
    }

    private String randomCode() {
        StringBuilder builder = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            builder.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
        }
        return builder.toString();
    }

    private String renderBase64Image(String code) {
        BufferedImage image = new BufferedImage(IMAGE_WIDTH, IMAGE_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(new Color(247, 248, 250));
            graphics.fillRect(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT);
            drawNoise(graphics);
            drawCode(graphics, code);
            graphics.setColor(new Color(218, 221, 226));
            graphics.setStroke(new BasicStroke(1.2f));
            graphics.drawRoundRect(0, 0, IMAGE_WIDTH - 1, IMAGE_HEIGHT - 1, 8, 8);

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(image, "png", output);
            return Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (IOException exception) {
            throw new BizException("ADMIN_AUTH_CAPTCHA_BUILD_FAILED", "生成图形验证码失败");
        } finally {
            graphics.dispose();
        }
    }

    private void drawNoise(Graphics2D graphics) {
        for (int i = 0; i < 8; i++) {
            graphics.setColor(randomLightColor());
            graphics.setStroke(new BasicStroke(1f + random.nextFloat()));
            int x1 = random.nextInt(IMAGE_WIDTH);
            int y1 = random.nextInt(IMAGE_HEIGHT);
            int x2 = random.nextInt(IMAGE_WIDTH);
            int y2 = random.nextInt(IMAGE_HEIGHT);
            graphics.drawLine(x1, y1, x2, y2);
        }
        for (int i = 0; i < 32; i++) {
            graphics.setColor(randomLightColor());
            graphics.fillOval(random.nextInt(IMAGE_WIDTH), random.nextInt(IMAGE_HEIGHT), 2, 2);
        }
    }

    private void drawCode(Graphics2D graphics, String code) {
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        int baseX = 18;
        for (int i = 0; i < code.length(); i++) {
            graphics.setColor(randomTextColor());
            int x = baseX + i * 32 + random.nextInt(5);
            int y = 33 + random.nextInt(5);
            graphics.drawString(String.valueOf(code.charAt(i)), x, y);
        }
    }

    private Color randomLightColor() {
        return new Color(175 + random.nextInt(45), 185 + random.nextInt(35), 195 + random.nextInt(25));
    }

    private Color randomTextColor() {
        return new Color(25 + random.nextInt(75), 35 + random.nextInt(70), 45 + random.nextInt(65));
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        challenges.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private record CaptchaChallenge(String code, Instant expiresAt) {
    }
}
