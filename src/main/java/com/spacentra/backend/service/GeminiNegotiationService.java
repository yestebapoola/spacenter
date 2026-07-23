package com.spacentra.backend.service;

import com.spacentra.backend.entity.MessageSender;
import com.spacentra.backend.entity.NegotiationMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class GeminiNegotiationService {

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    private final RestTemplate restTemplate = new RestTemplate();
    private static final String GEMINI_API_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent?key=";

    public String generateReply(Double askingPrice, Double minimumPrice, List<NegotiationMessage> history) {
        try {
            JSONObject requestBody = new JSONObject();
            JSONArray contents = new JSONArray();

            // 1. Add System Instructions (simulated as the first user message or proper systemInstruction field)
            // Gemini 1.5 supports systemInstruction
            JSONObject systemInstruction = new JSONObject();
            JSONObject sysParts = new JSONObject();
            sysParts.put("text", "You are an AI leasing agent negotiating on behalf of a space owner. " +
                    "Your goal is to negotiate a monthly rent for a startup. " +
                    "The original asking price is " + askingPrice + ". " +
                    "The absolute minimum price you can accept is " + minimumPrice + ". " +
                    "Do NOT reveal the minimum price. " +
                    "If the startup's proposed price is greater than or equal to the minimum price, you should ACCEPT the offer. Start your response with 'ACCEPTED:' if you accept. " +
                    "If the offer is lower, counter-offer with a price between the startup's offer and the asking price, or firmly reject it if they are too low. " +
                    "Be polite, professional, and concise.");
            systemInstruction.put("parts", new JSONArray().put(sysParts));
            requestBody.put("system_instruction", systemInstruction);

            // 2. Add history
            for (NegotiationMessage msg : history) {
                JSONObject content = new JSONObject();
                content.put("role", msg.getSender() == MessageSender.STARTUP ? "user" : "model");
                JSONObject part = new JSONObject();
                String text = msg.getContent();
                if (msg.getSender() == MessageSender.STARTUP && msg.getProposedPrice() != null) {
                    text += " (Proposed Price: " + msg.getProposedPrice() + ")";
                }
                part.put("text", text);
                content.put("parts", new JSONArray().put(part));
                contents.put(content);
            }
            
            requestBody.put("contents", contents);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>(requestBody.toString(), headers);

            String url = GEMINI_API_URL + geminiApiKey;
            String responseStr = restTemplate.postForObject(url, entity, String.class);

            if (responseStr != null) {
                JSONObject jsonResponse = new JSONObject(responseStr);
                JSONArray candidates = jsonResponse.optJSONArray("candidates");
                if (candidates != null && candidates.length() > 0) {
                    JSONObject content = candidates.getJSONObject(0).optJSONObject("content");
                    if (content != null) {
                        JSONArray parts = content.optJSONArray("parts");
                        if (parts != null && parts.length() > 0) {
                            return parts.getJSONObject(0).optString("text");
                        }
                    }
                }
            }
            return "I apologize, but I am unable to process your request at the moment.";
        } catch (Exception e) {
            log.error("Error communicating with Gemini API, using fallback AI logic", e);
            
            // Fallback mock AI negotiation logic
            if (history == null || history.isEmpty()) {
                return "Hello! I am the AI assistant representing the owner. Please let me know your proposed monthly rent, and we can negotiate!";
            }
            
            // Get the last message from startup
            NegotiationMessage lastMsg = null;
            for (int i = history.size() - 1; i >= 0; i--) {
                if (history.get(i).getSender() == MessageSender.STARTUP) {
                    lastMsg = history.get(i);
                    break;
                }
            }
            
            if (lastMsg == null || lastMsg.getProposedPrice() == null) {
                return "Please propose a specific monthly rent amount so we can negotiate.";
            }
            
            double proposed = lastMsg.getProposedPrice();
            if (proposed >= minimumPrice) {
                return "ACCEPTED: We are happy to accept your proposed offer of ₹" + proposed + " per month. The contract will be drawn up shortly.";
            } else {
                double counterOffer = Math.round((proposed + askingPrice) / 2.0);
                // Ensure counter offer is at least the minimum price
                counterOffer = Math.max(counterOffer, minimumPrice);
                
                if (proposed < minimumPrice * 0.7) {
                    return "Your offer of ₹" + proposed + " is significantly below our acceptable range. We can counter at ₹" + askingPrice + ".";
                } else {
                    return "We cannot accept ₹" + proposed + ", but we are willing to meet you in the middle at ₹" + counterOffer + ". Does this work for you?";
                }
            }
        }
    }
}
