package com.yuxi.docprocessing.ocr;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.yuxi.docprocessing.domain.OCRResult;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * 修复后的 Tesseract OCR 服务实现
 * 主要改进：线程安全处理、资源自动释放、初始化逻辑优化
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "document.ocr.engine", havingValue = "tesseract", matchIfMissing = true)
public class TesseractOCRService implements OCRService {

    @Value("${document.ocr.tesseract.data-path:./tessdata}")
    private String dataPath;

    @Value("${document.ocr.tesseract.language:eng+chi_sim}")
    private String defaultLanguage;

    @Value("${document.ocr.tesseract.dpi:300}")
    private int dpi;

    private boolean available = false;

    /**
     * 使用 PostConstruct 确保在 Spring 注入所有 @Value 之后再执行初始化校验
     */
    @PostConstruct
    public void init() {
        try {
            Path tessDataPath = Path.of(dataPath);
            if (!Files.exists(tessDataPath)) {
                log.warn("Tessdata 目录未找到: {}。正在尝试创建该目录。", dataPath);
                Files.createDirectories(tessDataPath);
            }
            
            // 可以在此处检查目录下是否有 .traineddata 文件
            available = true;
            log.info("Tesseract OCR 服务初始化成功。数据路径: {}, 默认语言: {}", dataPath, defaultLanguage);
        } catch (Exception e) {
            log.error("Tesseract OCR 初始化失败: {}", e.getMessage());
            available = false;
        }
    }

    @Override
    public Mono<OCRResult> performOCR(InputStream inputStream, String fileName) {
        return performOCR(inputStream, fileName, defaultLanguage);
    }

    @Override
    public Mono<OCRResult> performOCR(InputStream inputStream, String fileName, String language) {
        if (!available) {
            return Mono.error(new RuntimeException("Tesseract OCR 服务当前不可用，请检查 tessdata 配置"));
        }

        // 使用 boundedElastic 调度器处理阻塞式 IO 和 CPU 密集型 OCR 任务
        return Mono.fromCallable(() -> {
            // 重要：每次请求创建一个局部 Tesseract 实例，解决线程安全问题
            // Tess4J 的 Tesseract 对象是非线程安全的，不能作为单例类的成员变量共享
            Tesseract tesseractInstance = createTesseractInstance(language);

            // 使用 try-with-resources 确保 InputStream 最终被关闭，防止内存泄漏
            try (inputStream) {
                BufferedImage image = ImageIO.read(inputStream);
                if (image == null) {
                    throw new RuntimeException("无法读取图片文件: " + fileName);
                }

                log.debug("开始识别文件: {}, 语言: {}", fileName, language);
                
                // 执行 OCR 识别
                long startTime = System.currentTimeMillis();
                String text = tesseractInstance.doOCR(image);
                long duration = System.currentTimeMillis() - startTime;

                double confidence = calculateConfidence(text);

                // 构建元数据
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("engine", "Tesseract 4/5 (Tess4J)");
                metadata.put("processingTimeMs", duration);
                metadata.put("imageWidth", image.getWidth());
                metadata.put("imageHeight", image.getHeight());

                log.info("OCR 完成: {}, 耗时: {}ms, 字符数: {}", fileName, duration, text.length());

                return OCRResult.builder()
                        .text(text)
                        .confidence(confidence)
                        .language(language)
                        .metadata(metadata)
                        .build();

            } catch (TesseractException e) {
                log.error("Tesseract 引擎识别失败 {}: {}", fileName, e.getMessage());
                throw new RuntimeException("OCR 引擎异常: " + e.getMessage(), e);
            } catch (Exception e) {
                log.error("OCR 处理过程出错 {}: {}", fileName, e.getMessage());
                throw new RuntimeException("OCR 处理失败", e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 创建并配置 Tesseract 实例
     */
    private Tesseract createTesseractInstance(String language) {
        Tesseract instance = new Tesseract();
        instance.setDatapath(dataPath);
        instance.setLanguage(language != null ? language : defaultLanguage);
        
        // 设置页面分割模式 (1: 自动分割 + OSD)
        instance.setPageSegMode(1);
        // 设置引擎模式 (1: 仅使用 LSTM 神经网络引擎)
        instance.setOcrEngineMode(1);
        
        // 解决 DPI 警告问题
        instance.setVariable("user_defined_dpi", String.valueOf(dpi));
        
        return instance;
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    @Override
    public String getName() {
        return "Tesseract OCR";
    }

    /**
     * 基于文本特征的简单置信度启发式计算
     */
    private double calculateConfidence(String text) {
        if (text == null || text.isBlank()) {
            return 0.0;
        }

        long alphanumericCount = text.chars()
                .filter(Character::isLetterOrDigit)
                .count();

        long totalChars = text.chars()
                .filter(c -> !Character.isWhitespace(c))
                .count();

        if (totalChars == 0) return 0.0;

        double ratio = (double) alphanumericCount / totalChars;
        return Math.min(ratio / 0.8, 1.0); // 假设 80% 以上为字母数字即为高置信度
    }
}