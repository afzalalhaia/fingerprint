package com.fingerprint.test.handlers;

import com.fingerprint.test.AppConfig;
import com.fingerprint.test.BiometricUtils;
import com.fingerprint.test.FingerprintDeviceService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.zkteco.biometric.FingerprintSensorEx;
import java.io.IOException;

public class StepHandler implements HttpHandler {
    private final FingerprintDeviceService deviceService = FingerprintDeviceService.getInstance();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        BiometricUtils.setupCORS(exchange);
        String query = exchange.getRequestURI().getQuery();
        System.out.println("query = " + query);
        int step = Integer.parseInt(query.split("=")[1]);
        System.out.println("step = " + step);

        if (!deviceService.turnDeviceOn()) {
            BiometricUtils.sendResponse(exchange, "{\"status\":\"FAILED\"}");
            return;
        }

        byte[] imgBuffer = new byte[deviceService.fpWidth * deviceService.fpHeight];
        byte[] currentTemp = new byte[AppConfig.BUFFER_SIZE];
        int[] size = new int[] { AppConfig.BUFFER_SIZE };

        try {
            try {
                Thread.sleep(300);
            } catch (Exception e) {
            }

            deviceService.setLed(true);

            while (true) {
                if (!deviceService.isDeviceActive) {
                    deviceService.setLed(false);
                    BiometricUtils.sendResponse(exchange, "{\"status\":\"DEVICE_TIMEOUT\"}");
                    return;
                }

                try {
                    if (FingerprintSensorEx.AcquireFingerprint(deviceService.devHandle, imgBuffer, currentTemp, size) == 0) {
                        deviceService.startTimeout(60);
                        deviceService.setLed(false);

                        String imageBase64 = BiometricUtils.getImageBase64(imgBuffer, deviceService.fpWidth, deviceService.fpHeight);
                        String currentTemplateBase64 = FingerprintSensorEx.BlobToBase64(currentTemp, size[0]);

                        if (step > 1) {
                            int score = FingerprintSensorEx.DBMatch(deviceService.devHandle, deviceService.tempEnrolls[step - 2], currentTemp);
                            if (score <= 30) {
                                String result = "{\"status\":\"WRONG_FINGER\", \"image\":\"" + imageBase64 + "\"}";
                                BiometricUtils.sendResponse(exchange, result);
                                return;
                            }
                        }

                        deviceService.tempEnrolls[step - 1] = currentTemp.clone();
                        String result = "";

                        if (step == 3) {
                            byte[] masterTemplate = new byte[AppConfig.BUFFER_SIZE];
                            if (FingerprintSensorEx.DBMerge(deviceService.devHandle, deviceService.tempEnrolls[0], deviceService.tempEnrolls[1], deviceService.tempEnrolls[2],
                                    masterTemplate, size) == 0) {
                                byte[] finalTemplate = new byte[size[0]];
                                System.arraycopy(masterTemplate, 0, finalTemplate, 0, size[0]);
                                String templateBase64 = FingerprintSensorEx.BlobToBase64(finalTemplate, size[0]);
                                result = "{\"status\":\"ENROLL_SUCCESS\", \"template\":\"" + templateBase64
                                        + "\", \"image\":\"" + imageBase64 + "\"}";
                                deviceService.turnDeviceOff();
                            } else {
                                result = "{\"status\":\"FAILED\"}";
                            }
                        } else {
                            result = "{\"status\":\"STEP_SUCCESS\", \"image\":\"" + imageBase64
                                    + "\", \"currentTemplate\":\"" + currentTemplateBase64 + "\"}";
                        }
                        BiometricUtils.sendResponse(exchange, result);
                        return;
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
        } catch (Exception e) {
            deviceService.setLed(false);
            e.printStackTrace();
            BiometricUtils.sendResponse(exchange, "{\"status\":\"FAILED\"}");
        }
    }
}