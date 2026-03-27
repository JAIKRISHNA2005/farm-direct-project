package com.example.Ai.Service.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class AiChatRequest {
    private String message;
    private String role;
    private String context;
    private List<Map<String, String>> history;
}