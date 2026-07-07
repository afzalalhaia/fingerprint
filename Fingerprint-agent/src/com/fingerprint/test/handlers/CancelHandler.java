package com.fingerprint.test.handlers;

import com.fingerprint.test.BiometricUtils;
import com.fingerprint.test.FingerprintDeviceService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;

public class CancelHandler implements HttpHandler {
    private final FingerprintDeviceService deviceService = FingerprintDeviceService.getInstance();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        BiometricUtils.setupCORS(exchange);
        deviceService.setLed(false);
        deviceService.turnDeviceOff();
        // Reset temp enrolls
        deviceService.tempEnrolls = new byte[3][com.fingerprint.test.AppConfig.BUFFER_SIZE];
        BiometricUtils.sendResponse(exchange, "{\"status\":\"CANCELLED\"}");
    }
}