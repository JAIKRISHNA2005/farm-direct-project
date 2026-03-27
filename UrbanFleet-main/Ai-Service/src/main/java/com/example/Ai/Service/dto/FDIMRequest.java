package com.example.Ai.Service.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDate;

@Data
public class FDIMRequest {
    private Long productId;
    private String productName;
    private double farmerPrice;
    private Double marketPrice;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate harvestDate;
}