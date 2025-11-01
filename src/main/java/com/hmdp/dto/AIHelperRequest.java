package com.hmdp.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class AIHelperRequest {
    private String memoryId;
    private String shopName;
    private Map<String, Integer> scores;
    private List<String> imageList;
    private String requestType;
}
