package com.fingerprint.test.handlers;

import com.fingerprint.test.BiometricUtils;
import com.fingerprint.test.FingerprintDeviceService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.zkteco.biometric.FingerprintSensorEx;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Bulk identification handler — no external JSON library needed.
 *
 * Request body (JSON, manual parsing):
 * {
 *   "probeTemplate": "base64...",
 *   "candidates": [
 *     {"id":1,"profileId":123,"profileType":"STUDENT","fingerType":"RIGHT_THUMB","template":"base64..."},
 *     ...
 *   ]
 * }
 *
 * Response:
 * {"identified":true,"matchedId":1,"matchedProfileId":123,"matchedFingerType":"RIGHT_THUMB","matchedProfileType":"STUDENT","matchScore":75}
 */
public class IdentifyHandler implements HttpHandler {
    private final FingerprintDeviceService deviceService = FingerprintDeviceService.getInstance();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        BiometricUtils.setupCORS(exchange);

        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            exchange.sendResponseHeaders(405, -1);
            return;
        }

        try {
            // 1. Read request body
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            String requestBody = sb.toString();

            // 2. Extract probeTemplate (Base64 — safe to parse with string ops)
            String probeBase64 = extractStringValue(requestBody, "probeTemplate");
            if (probeBase64.isEmpty()) {
                sendErrorResponse(exchange, "probeTemplate missing");
                return;
            }
            probeBase64 = probeBase64.replaceAll("\\s+", "");
            byte[] probeBlob = Base64.getDecoder().decode(probeBase64);

            // 3. Extract candidates array
            String candidatesMarker = "\"candidates\":[";
            int candidatesStart = requestBody.indexOf(candidatesMarker);
            if (candidatesStart < 0) {
                sendResponse(exchange, false, 0, null);
                return;
            }

            // Find matching closing ] for candidates array
            int arrayStart = candidatesStart + candidatesMarker.length() - 1; // position of [
            int arrayEnd = findMatchingBracket(requestBody, arrayStart, '[', ']');
            String candidatesJson = requestBody.substring(arrayStart + 1, arrayEnd);

            // 4. Parse individual candidate objects { ... }
            List<String> candidateObjects = extractJsonObjects(candidatesJson);

            // 5. Match each candidate
            int bestScore = 0;
            CandidateData bestMatch = null;

            for (String candidateJson : candidateObjects) {
                String template = extractStringValue(candidateJson, "template");
                if (template.isEmpty()) continue;

                template = template.replaceAll("\\s+", "");
                byte[] candidateBlob = Base64.getDecoder().decode(template);
                int score = FingerprintSensorEx.DBMatch(
                        deviceService.devHandle, candidateBlob, probeBlob);

                if (score > bestScore) {
                    bestScore = score;
                    bestMatch = new CandidateData(
                            extractLongValue(candidateJson, "id"),
                            extractLongValue(candidateJson, "profileId"),
                            extractStringValue(candidateJson, "profileType"),
                            extractStringValue(candidateJson, "fingerType")
                    );
                }
            }

            // 6. Send response
            sendResponse(exchange, bestMatch != null && bestScore > 0, bestScore, bestMatch);

        } catch (Exception e) {
            e.printStackTrace();
            sendErrorResponse(exchange, e.getMessage());
        }
    }

    // ========================================================
    // Helper: Manual JSON parsing (no library)
    // ========================================================

    /**
     * Extract string value: "fieldName":"value" → value
     * Safe for Base64 (no " or \ in Base64 alphabet).
     */
    private String extractStringValue(String json, String fieldName) {
        String marker = "\"" + fieldName + "\":\"";
        int start = json.indexOf(marker);
        if (start < 0) return "";
        start += marker.length();
        int end = json.indexOf("\"", start);
        return end > start ? json.substring(start, end) : "";
    }

    /**
     * Extract long value: "fieldName":12345 → 12345
     */
    private long extractLongValue(String json, String fieldName) {
        String marker = "\"" + fieldName + "\":";
        int start = json.indexOf(marker);
        if (start < 0) return 0;
        start += marker.length();
        int end = start;
        while (end < json.length() &&
                (Character.isDigit(json.charAt(end)) || json.charAt(end) == '-')) {
            end++;
        }
        try {
            return Long.parseLong(json.substring(start, end));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Extract all top-level JSON objects { ... } from an array body.
     * Uses brace-counting state machine — handles nested objects correctly.
     */
    private List<String> extractJsonObjects(String arrayJson) {
        List<String> objects = new ArrayList<>();
        int depth = 0;
        int start = -1;
        boolean inString = false;

        for (int i = 0; i < arrayJson.length(); i++) {
            char c = arrayJson.charAt(i);

            // Track string literals to skip braces inside strings
            if (c == '"' && (i == 0 || arrayJson.charAt(i - 1) != '\\')) {
                inString = !inString;
                continue;
            }
            if (inString) continue;

            if (c == '{') {
                if (depth == 0) start = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && start >= 0) {
                    objects.add(arrayJson.substring(start, i + 1));
                    start = -1;
                }
            }
        }
        return objects;
    }

    /**
     * Find the matching closing bracket starting from a position.
     */
    private int findMatchingBracket(String text, int startPos, char open, char close) {
        int depth = 0;
        boolean inString = false;
        for (int i = startPos; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' && (i == 0 || text.charAt(i - 1) != '\\')) {
                inString = !inString;
                continue;
            }
            if (inString) continue;

            if (c == open) depth++;
            else if (c == close) {
                depth--;
                if (depth == 0) return i;
            }
        }
        return text.length() - 1; // fallback
    }

    // ========================================================
    // Response helpers
    // ========================================================

    private void sendResponse(HttpExchange exchange, boolean identified, int score,
                              CandidateData match) throws IOException {
        String response;
        if (identified && match != null) {
            response = String.format(
                    "{\"identified\":true,\"matchedId\":%d,\"matchedProfileId\":%d," +
                            "\"matchedFingerType\":\"%s\",\"matchedProfileType\":\"%s\",\"matchScore\":%d}",
                    match.id, match.profileId, match.fingerType, match.profileType, score);
        } else {
            response = String.format("{\"identified\":false,\"matchScore\":%d}", score);
        }
        BiometricUtils.sendResponse(exchange, response);
    }

    private void sendErrorResponse(HttpExchange exchange, String message) throws IOException {
        // Sanitize message (remove quotes/newlines to avoid breaking JSON)
        String safe = message == null ? "unknown" : message.replace("\"", "'").replace("\n", " ");
        String response = "{\"identified\":false,\"error\":\"" + safe + "\"}";
        BiometricUtils.sendResponse(exchange, response);
    }

    // ========================================================
    // Inner class for candidate data
    // ========================================================

    private static class CandidateData {
        final long id;
        final long profileId;
        final String profileType;
        final String fingerType;

        CandidateData(long id, long profileId, String profileType, String fingerType) {
            this.id = id;
            this.profileId = profileId;
            this.profileType = profileType;
            this.fingerType = fingerType;
        }
    }
}