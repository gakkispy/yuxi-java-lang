package com.yuxi.common.util;

/**
 * @Date: 2026-02-05 13:44:06
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-05 13:44:18
 * @FilePath: /java/common/src/main/java/com/yuxi/common/util/CustomMultipartFile.java
 */
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import org.springframework.web.multipart.MultipartFile;

public class CustomMultipartFile implements MultipartFile {
    private final byte[] content;
    private final String name;

    public CustomMultipartFile(byte[] content, String name) {
        this.content = content;
        this.name = name;
    }

    @Override public String getName() { return "file"; }
    @Override public String getOriginalFilename() { return name; }
    @Override public String getContentType() { return "application/octet-stream"; }
    @Override public boolean isEmpty() { return content == null || content.length == 0; }
    @Override public long getSize() { return content.length; }
    @Override public byte[] getBytes() { return content; }
    @Override public InputStream getInputStream() { return new ByteArrayInputStream(content); }
    @Override public void transferTo(File dest) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(dest)) { fos.write(content); }
    }
}