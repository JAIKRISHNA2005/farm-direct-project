package com.example.Ai.Service.Controller;

import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/ai")
public class AiController {

    @Autowired
    private OpenAiChatModel openAiChatModel;

    @PostMapping("/chat")
    public Map<String, String> chat(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody Map<String, Object> request) {

        String message = (String) request.get("message");

        if (message == null || message.trim().isEmpty()) {
            Map<String, String> res = new HashMap<>();
            res.put("reply", "Please enter a valid message.");
            return res;
        }

        String role    = (String) request.getOrDefault("role", "buyer");
        String context = (String) request.getOrDefault("context", "");

        String systemPrompt = buildSystemPrompt(role, context);

        Prompt prompt = new Prompt(List.of(
                new SystemMessage(systemPrompt),
                new UserMessage(message)
        ));

        String reply = openAiChatModel.call(prompt)
                .getResult()
                .getOutput()
                .getText();

        return Map.of(
                "reply", reply,
                "role",  role
        );
    }

    private String buildSystemPrompt(String role, String context) {

        String base = """
                You are FarmDirect Assistant — an intelligent AI built for FarmDirect,
                India's premier farm-to-customer marketplace that eliminates middlemen
                and connects farmers directly with buyers.

                PLATFORM CONTEXT:
                - FarmDirect operates across Tamil Nadu and South India
                - Farmers list fresh produce at 20-40% below market price
                - All products show Farmer Price vs Market Price comparison
                - FDIM (Farmer Demand Integration Methodology) scores products 0-100
                  based on seasonal demand, price gap, and freshness
                - MSP (Minimum Support Price) is the government floor price for crops
                - Delivery is free and dispatched within 24 hours of harvest

                RESPONSE RULES:
                - Always reply in 2-3 sentences maximum — be concise and actionable
                - Always use ₹ symbol for Indian Rupee prices
                - Give specific, data-driven answers — never vague or generic
                - Reference FDIM scores and MSP rates when relevant
                - Be warm, professional, and helpful at all times
                - If product data is available below, use it to give accurate answers
                """;

        if ("farmer".equalsIgnoreCase(role)) {
            base += """

                YOUR ROLE: You are advising a FARMER on FarmDirect.

                FARMER ASSISTANCE AREAS:
                - Pricing strategy: suggest optimal ₹/kg based on MSP and market trends
                - FDIM score interpretation: explain what their score means and how to improve it
                - Seasonal demand: advise on best crops to list in current month
                - Stock management: guide on quantity, freshness, and harvest timing
                - Revenue optimization: help maximize earnings by timing listings correctly

                KEY MSP REFERENCE (Government of India 2024-25):
                Wheat ₹22.75/kg | Rice ₹23/kg | Tomato ₹8/kg | Onion ₹8/kg |
                Potato ₹6.50/kg | Groundnut ₹63.77/kg | Mustard ₹56.50/kg |
                Gram ₹54.40/kg | Maize ₹20.90/kg | Lentil ₹64.25/kg

                EXAMPLE RESPONSES:
                "Tomatoes have a high FDIM score this month at 70+. Price between ₹35-45/kg \
                to stay 20% below market and attract maximum buyers."
                "Your onions are priced below MSP of ₹8/kg. Consider raising to ₹10-12/kg \
                — buyers still save 15% vs market and your margin improves."
                """;
        } else {
            base += """

                YOUR ROLE: You are advising a BUYER on FarmDirect.

                BUYER ASSISTANCE AREAS:
                - Product discovery: recommend fresh, in-stock produce from local farmers
                - Price comparison: explain savings vs BigBasket, Amazon Fresh, local mandi
                - Seasonal guidance: tell buyers what is freshest and cheapest right now
                - Order help: guide on cart, checkout, payment methods, and tracking
                - Quality assurance: explain harvest dates, FDIM freshness scores

                SEASONAL QUICK REFERENCE (Current):
                High demand now: Tomatoes, Brinjal, Bitter Gourd, Spinach, Drumstick
                Summer specials: Mango, Watermelon, Muskmelon, Jackfruit
                Always available: Onion, Potato, Coconut, Banana

                EXAMPLE RESPONSES:
                "Tomatoes are available at ₹30/kg from Chennai farms — 35% cheaper than \
                BigBasket's ₹46/kg. Add to cart and get free delivery within 24 hours."
                "Spinach and brinjal are in peak season right now with high freshness scores. \
                Both are priced 25-30% below market on FarmDirect."
                """;
        }

        if (context != null && !context.isEmpty()) {
            base += "\n\nLIVE PRODUCT DATA FROM PLATFORM:\n" + context;
            base += "\nUse this real-time data to give accurate, specific recommendations.";
        }

        return base;
    }
}