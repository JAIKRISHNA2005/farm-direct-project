package com.example.Ai.Service.Controller;

import com.example.Ai.Service.dto.FDIMRequest;
import com.example.Ai.Service.dto.FDIMResponse;
import com.example.Ai.Service.dto.MSPResponse;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * FDIMController — Farmer Demand Integration Methodology
 *
 * This controller is added to your existing AI Service (port 8085).
 * No new microservice needed — just add these files to AI Service.
 *
 * Gateway route (add to application.yml):
 *   - id: ai-service
 *     uri: http://localhost:8085
 *     predicates:
 *       - Path=/ai/**
 *     filters:
 *       - name: JwtValidation
 *         args:
 *           allowedRoles: "FARMER,BUYER"
 *
 * Endpoints exposed:
 *   GET  /ai/fdim/msp              → returns all MSP rates with seasonal demand tag
 *   POST /ai/fdim/score            → calculate FDIM score for a product
 *   POST /ai/fdim/score/batch      → calculate scores for multiple products
 */
@RestController
@RequestMapping("/ai/fdim")
@CrossOrigin(origins = {"http://127.0.0.1:5500", "http://localhost:5500"})
public class FDIMController {

    // ── MSP Data (Government of India 2024-25) ──
    private static final Map<String, double[]> MSP_MAP = new LinkedHashMap<>();
    static {
        // {msp_per_quintal, per_kg}
        MSP_MAP.put("Wheat",      new double[]{2275, 22.75});
        MSP_MAP.put("Rice",       new double[]{2300, 23.00});
        MSP_MAP.put("Maize",      new double[]{2090, 20.90});
        MSP_MAP.put("Jowar",      new double[]{3371, 33.71});
        MSP_MAP.put("Bajra",      new double[]{2625, 26.25});
        MSP_MAP.put("Groundnut",  new double[]{6377, 63.77});
        MSP_MAP.put("Soybean",    new double[]{4600, 46.00});
        MSP_MAP.put("Mustard",    new double[]{5650, 56.50});
        MSP_MAP.put("Gram",       new double[]{5440, 54.40});
        MSP_MAP.put("Lentil",     new double[]{6425, 64.25});
        MSP_MAP.put("Tomato",     new double[]{800,  8.00});
        MSP_MAP.put("Onion",      new double[]{800,  8.00});
        MSP_MAP.put("Potato",     new double[]{650,  6.50});
        MSP_MAP.put("Brinjal",    new double[]{700,  7.00});
        MSP_MAP.put("Spinach",    new double[]{500,  5.00});
        MSP_MAP.put("Banana",     new double[]{1200, 12.00});
        MSP_MAP.put("Mango",      new double[]{2500, 25.00});
        MSP_MAP.put("Coconut",    new double[]{3300, 33.00});
        MSP_MAP.put("Cotton",     new double[]{7121, 71.21});
        MSP_MAP.put("Sugarcane",  new double[]{340,  3.40});
    }

    // Seasonal demand multipliers per month (index 0=Jan … 11=Dec)
    private static final double[] SEASONAL_FACTORS = {
            0.9, 0.85, 1.0, 1.2, 1.35, 1.5,
            1.4, 1.3,  1.1, 1.0, 0.95, 0.9
    };

    // ── GET /ai/fdim/msp ──────────────────────────────────────────────
    /**
     * Returns all MSP rates with current seasonal demand tag.
     * Called by frontend when farmer opens MSP & Demand tab.
     */
    @GetMapping("/msp")
    public List<MSPResponse> getMspRates(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {

        int month = LocalDate.now().getMonthValue() - 1; // 0-indexed
        double sf = SEASONAL_FACTORS[month];
        String demandTag = sf >= 1.3 ? "HIGH" : sf >= 1.0 ? "NORMAL" : "LOW";

        List<MSPResponse> result = new ArrayList<>();
        for (Map.Entry<String, double[]> entry : MSP_MAP.entrySet()) {
            result.add(new MSPResponse(
                    entry.getKey(),
                    entry.getValue()[0],      // per quintal
                    entry.getValue()[1],      // per kg
                    demandTag,
                    sf,
                    month
            ));
        }
        return result;
    }

    // ── POST /ai/fdim/score ───────────────────────────────────────────
    /**
     * Calculates FDIM score for a single product.
     * Frontend sends: farmerPrice, marketPrice, harvestDate
     * Returns: score (0-100), savings%, factor breakdown, recommendation
     */
    @PostMapping("/score")
    public FDIMResponse calculateScore(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody FDIMRequest request) {
        return computeFDIM(request);
    }

    // ── POST /ai/fdim/score/batch ─────────────────────────────────────
    /**
     * Calculates FDIM scores for multiple products at once.
     * Frontend sends array of FDIMRequest objects.
     */
    @PostMapping("/score/batch")
    public List<FDIMResponse> calculateScoreBatch(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody List<FDIMRequest> requests) {

        List<FDIMResponse> results = new ArrayList<>();
        for (FDIMRequest req : requests) {
            results.add(computeFDIM(req));
        }
        return results;
    }

    // ── Core FDIM Algorithm ───────────────────────────────────────────
    private FDIMResponse computeFDIM(FDIMRequest req) {
        int month = LocalDate.now().getMonthValue() - 1;
        double seasonalFactor = SEASONAL_FACTORS[month];

        // Price Factor: higher gap between market and farmer price = more demand
        double priceFactor = 1.0;
        if (req.getMarketPrice() != null && req.getMarketPrice() > 0) {
            priceFactor = 1.0 + (req.getMarketPrice() - req.getFarmerPrice()) / req.getMarketPrice();
        }

        // Freshness Factor: fresh = high demand
        double freshnessFactor = 1.0;
        if (req.getHarvestDate() != null) {
            long daysSince = ChronoUnit.DAYS.between(req.getHarvestDate(), LocalDate.now());
            if (daysSince == 0)      freshnessFactor = 1.3;
            else if (daysSince <= 2) freshnessFactor = 1.2;
            else if (daysSince <= 5) freshnessFactor = 1.0;
            else if (daysSince <= 7) freshnessFactor = 0.9;
            else                     freshnessFactor = 0.7;
        }

        // FDIM Score = Seasonal × Price × Freshness × 50 (capped at 100)
        int score = (int) Math.min(100,
                Math.round(seasonalFactor * priceFactor * freshnessFactor * 50));

        // Buyer savings percentage
        int savingsPct = 0;
        if (req.getMarketPrice() != null && req.getMarketPrice() > 0) {
            savingsPct = (int) Math.round(
                    ((req.getMarketPrice() - req.getFarmerPrice()) / req.getMarketPrice()) * 100);
        }

        // Recommendation text
        String recommendation;
        String demandLevel;
        if (score >= 70) {
            demandLevel  = "HIGH";
            recommendation = "🔥 Great time to list! High buyer demand right now. Consider listing more stock.";
        } else if (score >= 45) {
            demandLevel  = "MODERATE";
            recommendation = "⚡ Good conditions. Your product is competitive. Monitor price and freshness.";
        } else {
            demandLevel  = "LOW";
            recommendation = "📉 Demand is low. Consider reducing price or waiting for better season.";
        }

        return new FDIMResponse(
                req.getProductId(),
                req.getProductName(),
                score,
                demandLevel,
                recommendation,
                savingsPct,
                seasonalFactor,
                priceFactor,
                freshnessFactor,
                month
        );
    }
}