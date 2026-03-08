package com.yuxi.common.util;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import lombok.extern.slf4j.Slf4j;

/**
 * File utilities for encoding/decoding and file operations
 */
@Slf4j
public class FileUtil {

    private static final int BUFFER_SIZE = 8192;
    
    // Common MIME types mapping
    private static final Map<String, String> MIME_TYPES = new HashMap<>();
    
    static {
        // Images
        MIME_TYPES.put("jpg", "image/jpeg");
        MIME_TYPES.put("jpeg", "image/jpeg");
        MIME_TYPES.put("png", "image/png");
        MIME_TYPES.put("gif", "image/gif");
        MIME_TYPES.put("bmp", "image/bmp");
        MIME_TYPES.put("webp", "image/webp");
        MIME_TYPES.put("svg", "image/svg+xml");
        
        // Documents
        MIME_TYPES.put("pdf", "application/pdf");
        MIME_TYPES.put("doc", "application/msword");
        MIME_TYPES.put("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        MIME_TYPES.put("xls", "application/vnd.ms-excel");
        MIME_TYPES.put("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        MIME_TYPES.put("ppt", "application/vnd.ms-powerpoint");
        MIME_TYPES.put("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation");
        MIME_TYPES.put("txt", "text/plain");
        MIME_TYPES.put("csv", "text/csv");
        
        // Archives
        MIME_TYPES.put("zip", "application/zip");
        MIME_TYPES.put("rar", "application/x-rar-compressed");
        MIME_TYPES.put("7z", "application/x-7z-compressed");
        MIME_TYPES.put("tar", "application/x-tar");
        MIME_TYPES.put("gz", "application/gzip");
        
        // Media
        MIME_TYPES.put("mp3", "audio/mpeg");
        MIME_TYPES.put("mp4", "video/mp4");
        MIME_TYPES.put("avi", "video/x-msvideo");
        MIME_TYPES.put("mov", "video/quicktime");
        MIME_TYPES.put("wav", "audio/wav");
        
        // Web
        MIME_TYPES.put("html", "text/html");
        MIME_TYPES.put("css", "text/css");
        MIME_TYPES.put("js", "application/javascript");
        MIME_TYPES.put("json", "application/json");
        MIME_TYPES.put("xml", "application/xml");
    }

    /**
     * Encode file to Base64 string
     */
    public static String encodeToBase64(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            return encodeToBase64(fis);
        }
    }

    /**
     * Encode file to Base64 string
     */
    public static String encodeToBase64(String filePath) throws IOException {
        return encodeToBase64(new File(filePath));
    }

    /**
     * Encode input stream to Base64 string
     */
    public static String encodeToBase64(InputStream inputStream) throws IOException {
        byte[] bytes = readBytes(inputStream);
        return Base64.getEncoder().encodeToString(bytes);
    }

    /**
     * Encode byte array to Base64 string
     */
    public static String encodeToBase64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    /**
     * Decode Base64 string to byte array
     */
    public static byte[] decodeFromBase64(String base64String) {
        return Base64.getDecoder().decode(base64String);
    }

    /**
     * Decode Base64 string and write to file
     */
    public static void decodeFromBase64ToFile(String base64String, String filePath) throws IOException {
        byte[] bytes = decodeFromBase64(base64String);
        writeBytes(bytes, filePath);
    }

    /**
     * Decode Base64 string and write to file
     */
    public static void decodeFromBase64ToFile(String base64String, File file) throws IOException {
        byte[] bytes = decodeFromBase64(base64String);
        writeBytes(bytes, file);
    }

    /**
     * Read file as byte array
     */
    public static byte[] readBytes(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            return readBytes(fis);
        }
    }

    /**
     * Read file as byte array
     */
    public static byte[] readBytes(String filePath) throws IOException {
        return readBytes(new File(filePath));
    }

    /**
     * Read input stream as byte array
     */
    public static byte[] readBytes(InputStream inputStream) throws IOException {
        try (BufferedInputStream bis = new BufferedInputStream(inputStream);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int bytesRead;
            while ((bytesRead = bis.read(buffer)) != -1) {
                baos.write(buffer, 0, bytesRead);
            }
            return baos.toByteArray();
        }
    }

    /**
     * Write byte array to file
     */
    public static void writeBytes(byte[] bytes, String filePath) throws IOException {
        writeBytes(bytes, new File(filePath));
    }

    /**
     * Write byte array to file
     */
    public static void writeBytes(byte[] bytes, File file) throws IOException {
        // Ensure parent directory exists
        File parentDir = file.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }
        
        try (FileOutputStream fos = new FileOutputStream(file);
             BufferedOutputStream bos = new BufferedOutputStream(fos)) {
            bos.write(bytes);
        }
    }

    /**
     * Read file as string with UTF-8 encoding
     */
    public static String readString(File file) throws IOException {
        return new String(readBytes(file), StandardCharsets.UTF_8);
    }

    /**
     * Read file as string with UTF-8 encoding
     */
    public static String readString(String filePath) throws IOException {
        return readString(new File(filePath));
    }

    /**
     * Write string to file with UTF-8 encoding
     */
    public static void writeString(String content, String filePath) throws IOException {
        writeBytes(content.getBytes(StandardCharsets.UTF_8), filePath);
    }

    /**
     * Write string to file with UTF-8 encoding
     */
    public static void writeString(String content, File file) throws IOException {
        writeBytes(content.getBytes(StandardCharsets.UTF_8), file);
    }

    /**
     * Copy file
     */
    public static void copyFile(String sourcePath, String destPath) throws IOException {
        copyFile(new File(sourcePath), new File(destPath));
    }

    /**
     * Copy file
     */
    public static void copyFile(File source, File dest) throws IOException {
        // Ensure parent directory exists
        File parentDir = dest.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }
        
        try (FileInputStream fis = new FileInputStream(source);
             FileOutputStream fos = new FileOutputStream(dest)) {
            copyStream(fis, fos);
        }
    }

    /**
     * Copy input stream to output stream
     */
    public static void copyStream(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        int bytesRead;
        while ((bytesRead = input.read(buffer)) != -1) {
            output.write(buffer, 0, bytesRead);
        }
    }

    /**
     * Get file extension (without dot)
     */
    public static String getExtension(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "";
        }
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot == -1 || lastDot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(lastDot + 1).toLowerCase();
    }

    /**
     * Get file extension from file
     */
    public static String getExtension(File file) {
        return getExtension(file.getName());
    }

    /**
     * Get MIME type by file extension
     */
    public static String getMimeType(String fileName) {
        String extension = getExtension(fileName);
        return MIME_TYPES.getOrDefault(extension, "application/octet-stream");
    }

    /**
     * Get MIME type by file
     */
    public static String getMimeType(File file) {
        return getMimeType(file.getName());
    }

    /**
     * Format file size to human-readable string
     */
    public static String formatFileSize(long size) {
        if (size < 1024) {
            return size + " B";
        }
        int exp = (int) (Math.log(size) / Math.log(1024));
        char unit = "KMGTPE".charAt(exp - 1);
        return String.format("%.2f %sB", size / Math.pow(1024, exp), unit);
    }

    /**
     * Get file size
     */
    public static long getFileSize(String filePath) {
        return new File(filePath).length();
    }

    /**
     * Get file size
     */
    public static long getFileSize(File file) {
        return file.length();
    }

    /**
     * Check if file exists
     */
    public static boolean exists(String filePath) {
        return new File(filePath).exists();
    }

    /**
     * Check if file exists
     */
    public static boolean exists(File file) {
        return file.exists();
    }

    /**
     * Delete file
     */
    public static boolean deleteFile(String filePath) {
        return deleteFile(new File(filePath));
    }

    /**
     * Delete file
     */
    public static boolean deleteFile(File file) {
        if (file.exists()) {
            return file.delete();
        }
        return false;
    }

    /**
     * Create directory if not exists
     */
    public static boolean createDirectory(String dirPath) {
        File dir = new File(dirPath);
        if (!dir.exists()) {
            return dir.mkdirs();
        }
        return true;
    }

    /**
     * Get file name without extension
     */
    public static String getFileNameWithoutExtension(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "";
        }
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot == -1) {
            return fileName;
        }
        return fileName.substring(0, lastDot);
    }

    /**
     * Get file name without extension
     */
    public static String getFileNameWithoutExtension(File file) {
        return getFileNameWithoutExtension(file.getName());
    }

    /**
     * Check if file is image
     */
    public static boolean isImage(String fileName) {
        String extension = getExtension(fileName);
        return extension.matches("jpg|jpeg|png|gif|bmp|webp|svg");
    }

    /**
     * Check if file is image
     */
    public static boolean isImage(File file) {
        return isImage(file.getName());
    }

    /**
     * Check if file is document
     */
    public static boolean isDocument(String fileName) {
        String extension = getExtension(fileName);
        return extension.matches("pdf|doc|docx|xls|xlsx|ppt|pptx|txt|csv");
    }

    /**
     * Check if file is document
     */
    public static boolean isDocument(File file) {
        return isDocument(file.getName());
    }

    /**
     * Sanitize file name (remove illegal characters)
     */
    public static String sanitizeFileName(String fileName) {
        if (fileName == null) {
            return "";
        }
        // Remove illegal characters for file names
        return fileName.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    /**
     * Get temp directory path
     */
    public static String getTempDir() {
        return System.getProperty("java.io.tmpdir");
    }

    /**
     * Create temp file
     */
    public static File createTempFile(String prefix, String suffix) throws IOException {
        return File.createTempFile(prefix, suffix);
    }

    /**
     * Move/rename file
     */
    public static boolean moveFile(String sourcePath, String destPath) throws IOException {
        return moveFile(new File(sourcePath), new File(destPath));
    }

    /**
     * Move/rename file
     */
    public static boolean moveFile(File source, File dest) throws IOException {
        if (!source.exists()) {
            throw new IOException("Source file does not exist: " + source.getAbsolutePath());
        }
        
        // Ensure parent directory exists
        File parentDir = dest.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }
        
        // Try simple rename first
        if (source.renameTo(dest)) {
            return true;
        }
        
        // If rename fails, copy and delete
        copyFile(source, dest);
        return source.delete();
    }

    /**
     * Read lines from file
     */
    public static java.util.List<String> readLines(String filePath) throws IOException {
        return Files.readAllLines(Paths.get(filePath), StandardCharsets.UTF_8);
    }

    /**
     * Read lines from file
     */
    public static java.util.List<String> readLines(File file) throws IOException {
        return readLines(file.getAbsolutePath());
    }

    /**
     * Write lines to file
     */
    public static void writeLines(java.util.List<String> lines, String filePath) throws IOException {
        Path path = Paths.get(filePath);
        // Ensure parent directory exists
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Files.write(path, lines, StandardCharsets.UTF_8);
    }

    /**
     * Append string to file
     */
    public static void appendString(String content, String filePath) throws IOException {
        Path path = Paths.get(filePath);
        // Ensure parent directory exists
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Files.write(path, content.getBytes(StandardCharsets.UTF_8), 
                    java.nio.file.StandardOpenOption.CREATE, 
                    java.nio.file.StandardOpenOption.APPEND);
    }
}
