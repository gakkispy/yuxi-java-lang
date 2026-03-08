package com.yuxi.api.knowledge.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class ListFilesResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private List<FileInfo> files;
    private PaginationMeta pagination;
}
