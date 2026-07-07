package com.fingerprint.test.handlers;

import com.fingerprint.test.AppConfig;
import com.fingerprint.test.BiometricUtils;
import com.fingerprint.test.FingerprintDeviceService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.zkteco.biometric.FingerprintSensorEx;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class VerifyHandler implements HttpHandler {
    private final FingerprintDeviceService deviceService = FingerprintDeviceService.getInstance();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        BiometricUtils.setupCORS(exchange);
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            exchange.sendResponseHeaders(405, -1);
            return;
        }
        if (!deviceService.turnDeviceOn()) {
            exchange.sendResponseHeaders(500, -1);
            return;
        }

        InputStream is = exchange.getRequestBody();
        String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        String[] parts = body.split("\\|");
        String result = "0";

        if (parts.length == 2) {
            byte[] scannedBlob = new byte[AppConfig.BUFFER_SIZE];
            byte[] dbBlob = new byte[AppConfig.BUFFER_SIZE];
            FingerprintSensorEx.Base64ToBlob(parts[0].trim(), scannedBlob, AppConfig.BUFFER_SIZE);
            FingerprintSensorEx.Base64ToBlob(parts[1].trim(), dbBlob, AppConfig.BUFFER_SIZE);
            int score = FingerprintSensorEx.DBMatch(deviceService.devHandle, dbBlob, scannedBlob);
            System.out.println(score);
            result = String.valueOf(score);
        }
        deviceService.startTimeout(60);
        exchange.sendResponseHeaders(200, result.length());
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(result.getBytes());
        }
    }
}