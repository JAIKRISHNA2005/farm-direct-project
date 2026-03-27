package com.example.Ai.Service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class MSPResponse {
    private String cropName;
    private double mspPerQuintal;
    private double mspPerKg;
    private String demandTag;
    private double seasonalFactor;
    private int currentMonth;
}