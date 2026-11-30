package com.community.repair.service;

import com.community.repair.common.BusinessException;
import com.community.repair.common.ErrorCode;
import com.community.repair.dto.QrPoint;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 二维码批量生成：内容为扫码报修 URL，一次打包 ZIP（PNG + index.csv）。
 */
@Slf4j
@Service
public class QrCodeService {

    private static final int SIZE = 480;

    private final String baseUrl;

    public QrCodeService(@Value("${app.qr.base-url:http://127.0.0.1:5180}") String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public String reportUrl(String pointCode) {
        return baseUrl + "/m/report?point=" + URLEncoder.encode(pointCode, StandardCharsets.UTF_8);
    }

    public byte[] png(QrPoint point) {
        try {
            String content = reportUrl(point.getCode());
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 1);

            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, SIZE, SIZE, hints);
            BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < SIZE; x++) {
                for (int y = 0; y < SIZE; y++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception ex) {
            log.error("生成二维码失败 point={}", point.getCode(), ex);
            throw new BusinessException("二维码生成失败，请检查点位编码");
        }
    }

    public byte[] zip(List<QrPoint> points) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
                StringBuilder index = new StringBuilder("\uFEFF点位,二维码内容,文件名\n");
                for (int i = 0; i < points.size(); i++) {
                    QrPoint point = points.get(i);
                    String code = point.getCode().trim();
                    String label = StringUtils.hasText(point.getLabel()) ? point.getLabel().trim() : code;
                    String filename = String.format("%03d-%s.png", i + 1, sanitize(label + "-" + code));
                    byte[] png = png(point);

                    zip.putNextEntry(new ZipEntry(filename));
                    zip.write(png);
                    zip.closeEntry();

                    index.append(csv(label)).append(',')
                            .append(csv(reportUrl(code))).append(',')
                            .append(csv(filename)).append('\n');
                }
                zip.putNextEntry(new ZipEntry("index.csv"));
                zip.write(index.toString().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            return out.toByteArray();
        } catch (IOException ex) {
            log.error("二维码打包失败", ex);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "二维码打包失败");
        }
    }

    private String sanitize(String value) {
        String cleaned = value.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        return cleaned.length() <= 40 ? cleaned : cleaned.substring(0, 40);
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
