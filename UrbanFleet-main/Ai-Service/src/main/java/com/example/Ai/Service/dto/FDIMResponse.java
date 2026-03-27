package com.example.Ai.Service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FDIMResponse {
    private Long productId;
    private String productName;
    private int score;
    private String demandLevel;
    private String recommendation;
    private int savingsPercent;
    private double seasonalFactor;
    private double priceFactor;
    private double freshnessFactor;
    private int currentMonth;
}
