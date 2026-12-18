package com.jianwei.supervision.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jianwei.supervision.config.TrtcProperties;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.Deflater;

public final class TrtcUserSigGenerator {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private TrtcUserSigGenerator() {
    }

    public static String generate(String userId, TrtcProperties properties) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("TRTC userId不能为空");
        }
        if (properties == null || properties.getSdkAppId() == null || properties.getSdkSecretKey() == null || properties.getSdkSecretKey().isBlank() || "replace-me".equalsIgnoreCase(properties.getSdkSecretKey().trim())) {
            throw new IllegalStateException("TRTC 配置不完整，请在 application.yml 或环境变量中设置真实的 app.trtc.sdk-secret-key / TRTC_SDK_SECRET_KEY");
        }

        long sdkAppId = properties.getSdkAppId();
        long expire = properties.getExpireSeconds() == null || properties.getExpireSeconds() <= 0 ? 3600 : properties.getExpireSeconds();
        long currTime = System.currentTimeMillis() / 1000;

        try {
            String sigDoc = buildSigDoc(userId, sdkAppId, currTime, expire, properties.getSdkSecretKey());
            Map<String, Object> sigMap = new LinkedHashMap<>();
            sigMap.put("TLS.ver", "2.0");
            sigMap.put("TLS.identifier", userId);
            sigMap.put("TLS.sdkappid", sdkAppId);
            sigMap.put("TLS.expire", expire);
            sigMap.put("TLS.time", currTime);
            sigMap.put("TLS.sig", sigDoc);

            byte[] jsonBytes = OBJECT_MAPPER.writeValueAsBytes(sigMap);
            byte[] compressed = zlibCompress(jsonBytes);
            return Base64.getEncoder().encodeToString(compressed)
                    .replace('+', '*')
                    .replace('/', '-')
                    .replace('=', '_');
        } catch (Exception ex) {
            throw new IllegalStateException("生成 TRTC UserSig 失败", ex);
        }
    }

    private static String buildSigDoc(String userId, long sdkAppId, long currTime, long expire, String key) throws Exception {
        String contentToBeSigned = "TLS.identifier:" + userId + "\n"
                + "TLS.sdkappid:" + sdkAppId + "\n"
                + "TLS.time:" + currTime + "\n"
                + "TLS.expire:" + expire + "\n";

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] hash = mac.doFinal(contentToBeSigned.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(hash);
    }

    private static byte[] zlibCompress(byte[] data) {
        Deflater compressor = new Deflater();
        compressor.setInput(data);
        compressor.finish();
        try (ByteArrayOutputStream output = new ByteArrayOutputStream(data.length)) {
            byte[] buf = new byte[1024];
            while (!compressor.finished()) {
                int count = compressor.deflate(buf);
                output.write(buf, 0, count);
            }
            return output.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("压缩 TRTC UserSig 失败", ex);
        } finally {
            compressor.end();
        }
    }
}
