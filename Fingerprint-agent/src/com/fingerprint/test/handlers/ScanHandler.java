package com.fingerprint.test.handlers;

import com.fingerprint.test.AppConfig;
import com.fingerprint.test.BiometricUtils;
import com.fingerprint.test.FingerprintDeviceService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.zkteco.biometric.FingerprintSensorEx;
import java.io.IOException;
import java.io.OutputStream;

public class ScanHandler implements HttpHandler {
    private final FingerprintDeviceService deviceService = FingerprintDeviceService.getInstance();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        BiometricUtils.setupCORS(exchange);
        String result = "NOT_FOUND";
        if (!deviceService.turnDeviceOn()) {
            exchange.sendResponseHeaders(500, -1);
            return;
        }

        try {
            Thread.sleep(300);
        } catch (Exception e) {
        }

        byte[] imgBuffer = new byte[deviceService.fpWidth * deviceService.fpHeight];
        byte[] template = new byte[AppConfig.BUFFER_SIZE];
        int[] size = new int[] { AppConfig.BUFFER_SIZE };

        deviceService.setLed(true);
        deviceService.startTimeout(60);

        try {
            while (true) {
                if (!deviceService.isDeviceActive) {
                    deviceService.setLed(false);
                    BiometricUtils.sendResponse(exchange, "{\"status\":\"DEVICE_TIMEOUT\"}");
                    return;
                }

                try {
                    if (FingerprintSensorEx.AcquireFingerprint(deviceService.devHandle, imgBuffer, template, size) == 0) {
                        deviceService.setLed(false);
                        byte[] finalTemplate = new byte[size[0]];
                        System.arraycopy(template, 0, finalTemplate, 0, size[0]);
                        result = FingerprintSensorEx.BlobToBase64(finalTemplate, size[0]);
                        break;
                    }
                } catch (Exception e) {
                    if (!deviceService.isDeviceActive) {
                        deviceService.setLed(false);
                        BiometricUtils.sendResponse(exchange, "{\"status\":\"DEVICE_TIMEOUT\"}");
                        return;
                    }
                }

                try {
                    Thread.sleep(100);
                } catch (Exception e) {
                }
            }
        } catch (IOException e) {
            System.out.println("User left the page. Closing device.");
            deviceService.setLed(false);
            deviceService.turnDeviceOff();
            return;
        }

        exchange.sendResponseHeaders(200, result.length());
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(result.getBytes());
        }
    }
}