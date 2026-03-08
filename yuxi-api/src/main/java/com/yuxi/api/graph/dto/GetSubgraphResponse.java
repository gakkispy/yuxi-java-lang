package com.yuxi.api.graph.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class GetSubgraphResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private List<NodeInfo> nodes;
    private List<EdgeInfo> edges;
}
