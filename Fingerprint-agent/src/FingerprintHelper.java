//import com.zkteco.biometric.FingerprintSensorEx;
//
//import com.sun.net.httpserver.*;
//
//import java.io.*;
//
//import java.net.InetSocketAddress;
//
//import java.nio.charset.StandardCharsets;
//
//import java.awt.image.BufferedImage;
//
//import javax.imageio.ImageIO;
//
//import java.util.Base64;
//
//import java.util.concurrent.Executors;
//
//import java.util.concurrent.ScheduledExecutorService;
//
//import java.util.concurrent.ScheduledFuture;
//
//import java.util.concurrent.TimeUnit;
//
//
//
//public class FingerprintHelper {
//
//    public static long devHandle = 0;
//
//    // ডিভাইস অফ হলে লুপ ভাঙার জন্য ফ্ল্যাগ
//    public static volatile boolean isDeviceActive = false;
//
//    private static ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
//    private static ScheduledFuture<?> timeoutTask = null;
//
//    public static byte[][] tempEnrolls = new byte[3][2048];
//
//    public static int fpWidth = 0;
//    public static int fpHeight = 0;
//
//    public static void main(String[] args) {
//        FingerprintSensorEx.Init();
//
//        try {
//            HttpServer server = HttpServer.create(new InetSocketAddress(8085), 0);
//            server.createContext("/enroll-step", new StepHandler());
//            server.createContext("/scan", new ScanHandler());
//            server.createContext("/verify", new VerifyHandler());
//
//            server.setExecutor(null);
//            server.start();
//            System.out.println("Helper running on 8085. Device is currently OFF.");
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//    }
//
//    public static boolean turnDeviceOn() {
//        if (devHandle != 0)
//            return true;
//
//        devHandle = FingerprintSensorEx.OpenDevice(0);
//        System.out.println("Device ID = " + devHandle);
//        if (devHandle == 0)
//            return false;
//
//        isDeviceActive = true; // ডিভাইস অন করার সময় ফ্ল্যাগ true
//
//        byte[] paramValue = new byte[4];
//        int[] size = new int[1];
//        size[0] = 4;
//        FingerprintSensorEx.GetParameters(devHandle, 1, paramValue, size);
//        fpWidth = byteArrayToInt(paramValue);
//        size[0] = 4;
//        FingerprintSensorEx.GetParameters(devHandle, 2, paramValue, size);
//        fpHeight = byteArrayToInt(paramValue);
//        System.out.println("Device Opened/ON.");
//        return true;
//    }
//
//    public static void turnDeviceOff() {
//        if (devHandle != 0) {
//            isDeviceActive = false; // ডিভাইস অফ করার আগে ফ্ল্যাগ false করে দিলে লুপ ভেঙে যাবে
//            FingerprintSensorEx.CloseDevice(devHandle);
//            devHandle = 0;
//            System.out.println("Device Closed/Off.");
//        }
//    }
//
//    public static void startTimeout(int seconds) {
//        if (timeoutTask != null && !timeoutTask.isDone()) {
//            timeoutTask.cancel(false);
//        }
//
//        timeoutTask = scheduler.schedule(() -> {
//            if (devHandle != 0) {
//                System.out.println("Timeout reached. Shutting down device automatically...");
//                turnDeviceOff();
//            }
//        }, seconds, TimeUnit.SECONDS);
//    }
//
//    public static void setLed(boolean isOn) {
//        if (devHandle == 0)
//            return;
//        byte[] led = new byte[4];
//        led[0] = (byte) (isOn ? 1 : 0);
//        FingerprintSensorEx.SetParameters(devHandle, 102, led, 4);
//    }
//
//    public static int byteArrayToInt(byte[] bytes) {
//        int number = bytes[0] & 0xFF;
//        number |= ((bytes[1] << 8) & 0xFF00);
//        number |= ((bytes[2] << 16) & 0xFF0000);
//        number |= ((bytes[3] << 24) & 0xFF000000);
//        return number;
//    }
//
//    static class VerifyHandler implements HttpHandler {
//        @Override
//        public void handle(HttpExchange exchange) throws IOException {
//            setupCORS(exchange);
//            if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
//                exchange.sendResponseHeaders(405, -1);
//                return;
//            }
//            if (!turnDeviceOn()) {
//                exchange.sendResponseHeaders(500, -1);
//                return;
//            }
//
//            InputStream is = exchange.getRequestBody();
//            String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
//            String[] parts = body.split("\\|");
//            String result = "0";
//
//            if (parts.length == 2) {
//                byte[] scannedBlob = new byte[2048];
//                byte[] dbBlob = new byte[2048];
//                FingerprintSensorEx.Base64ToBlob(parts[0].trim(), scannedBlob, 2048);
//                FingerprintSensorEx.Base64ToBlob(parts[1].trim(), dbBlob, 2048);
//                int score = FingerprintSensorEx.DBMatch(devHandle, dbBlob, scannedBlob);
//                result = String.valueOf(score);
//            }
//            startTimeout(60);
//            exchange.sendResponseHeaders(200, result.length());
//            try (OutputStream os = exchange.getResponseBody()) {
//                os.write(result.getBytes());
//            }
//        }
//    }
//
//    static class StepHandler implements HttpHandler {
//        @Override
//        public void handle(HttpExchange exchange) throws IOException {
//            setupCORS(exchange);
//            String query = exchange.getRequestURI().getQuery();
//            System.out.println("query = " + query);
//            int step = Integer.parseInt(query.split("=")[1]);
//            System.out.println("step = " + step);
//
//            if (!turnDeviceOn()) {
//                sendResponse(exchange, "{\"status\":\"FAILED\"}");
//                return;
//            }
//
//
//            byte[] imgBuffer = new byte[fpWidth * fpHeight];
//            byte[] currentTemp = new byte[2048];
//            int[] size = new int[] { 2048 };
//
//            try {
//                try {
//                    Thread.sleep(300);
//                } catch (Exception e) {
//                }
//
//                setLed(true);
//
//                while (true) {
//                    // চেক করবে টাইমআউটের কারণে ডিভাইস অফ হয়ে গেছে কি না
//                    if (!isDeviceActive) {
//                        setLed(false);
//                        sendResponse(exchange, "{\"status\":\"DEVICE_TIMEOUT\"}");
//                        return;
//                    }
//
//                    try {
//                        if (FingerprintSensorEx.AcquireFingerprint(devHandle, imgBuffer, currentTemp, size) == 0) {
//                            startTimeout(60);
//                            setLed(false);
//
//                            String imageBase64 = getImageBase64(imgBuffer, fpWidth, fpHeight);
//                            String currentTemplateBase64 = FingerprintSensorEx.BlobToBase64(currentTemp, size[0]);
//
//                            if (step > 1) {
//                                int score = FingerprintSensorEx.DBMatch(devHandle, tempEnrolls[step - 2], currentTemp);
//                                if (score <= 30) {
//                                    String result = "{\"status\":\"WRONG_FINGER\", \"image\":\"" + imageBase64 + "\"}";
//                                    sendResponse(exchange, result);
//                                    return;
//                                }
//                            }
//
//                            tempEnrolls[step - 1] = currentTemp.clone();
//                            String result = "";
//
//                            if (step == 3) {
//                                byte[] masterTemplate = new byte[2048];
//                                if (FingerprintSensorEx.DBMerge(devHandle, tempEnrolls[0], tempEnrolls[1], tempEnrolls[2],
//                                        masterTemplate, size) == 0) {
//                                    byte[] finalTemplate = new byte[size[0]];
//                                    System.arraycopy(masterTemplate, 0, finalTemplate, 0, size[0]);
//                                    String templateBase64 = FingerprintSensorEx.BlobToBase64(finalTemplate, size[0]);
//                                    result = "{\"status\":\"ENROLL_SUCCESS\", \"template\":\"" + templateBase64
//                                            + "\", \"image\":\"" + imageBase64 + "\"}";
//                                    turnDeviceOff();
//                                } else {
//                                    result = "{\"status\":\"FAILED\"}";
//                                }
//                            } else {
//                                result = "{\"status\":\"STEP_SUCCESS\", \"image\":\"" + imageBase64
//                                        + "\", \"currentTemplate\":\"" + currentTemplateBase64 + "\"}";
//                            }
//                            sendResponse(exchange, result);
//                            return;
//                        }
//                    } catch (Exception e) {
//                        // ডিভাইস হার্ডওয়্যার ডিসকানেক্ট বা অফ থাকলে এরর ধরবে
//                        if (!isDeviceActive) {
//                            setLed(false);
//                            sendResponse(exchange, "{\"status\":\"DEVICE_TIMEOUT\"}");
//                            return;
//                        }
//                    }
//
//                    try {
//                        Thread.sleep(100);
//                    } catch (Exception e) {
//                    }
//                }
//            } catch (IOException e) {
//                // ইউজার যদি মাঝপথে পেজ রিফ্রেশ বা বন্ধ করে দেয়
//                System.out.println("User left the page. Closing device.");
//                setLed(false);
//                turnDeviceOff();
//            } catch (Exception e) {
//                setLed(false);
//                e.printStackTrace();
//                sendResponse(exchange, "{\"status\":\"FAILED\"}");
//            }
//        }
//    }
//
//    private static String getImageBase64(byte[] imageBuf, int width, int height) {
//        try {
//            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
//            img.getRaster().setDataElements(0, 0, width, height, imageBuf);
//            ByteArrayOutputStream baos = new ByteArrayOutputStream();
//            ImageIO.write(img, "jpg", baos);
//            byte[] bytes = baos.toByteArray();
//            return Base64.getEncoder().encodeToString(bytes);
//        } catch (Exception e) {
//            return "";
//        }
//    }
//
//    private static void sendResponse(HttpExchange exchange, String response) throws IOException {
//        exchange.getResponseHeaders().set("Content-Type", "application/json");
//        exchange.sendResponseHeaders(200, response.getBytes().length);
//        try (OutputStream os = exchange.getResponseBody()) {
//            os.write(response.getBytes());
//        }
//    }
//
//    static class ScanHandler implements HttpHandler {
//        @Override
//        public void handle(HttpExchange exchange) throws IOException {
//            setupCORS(exchange);
//            String result = "NOT_FOUND";
//            if (!turnDeviceOn()) {
//                exchange.sendResponseHeaders(500, -1);
//                return;
//            }
//
//            try {
//                Thread.sleep(300);
//            } catch (Exception e) {
//            }
//
//            byte[] imgBuffer = new byte[fpWidth * fpHeight];
//            byte[] template = new byte[2048];
//            int[] size = new int[] { 2048 };
//
//            setLed(true);
//            startTimeout(60); // স্ক্যানে টাইমআউট যুক্ত করা হলো
//
//            try {
//                while (true) {
//                    if (!isDeviceActive) {
//                        setLed(false);
//                        sendResponse(exchange, "{\"status\":\"DEVICE_TIMEOUT\"}");
//                        return;
//                    }
//
//                    try {
//                        if (FingerprintSensorEx.AcquireFingerprint(devHandle, imgBuffer, template, size) == 0) {
//                            setLed(false);
//                            byte[] finalTemplate = new byte[size[0]];
//                            System.arraycopy(template, 0, finalTemplate, 0, size[0]);
//                            result = FingerprintSensorEx.BlobToBase64(finalTemplate, size[0]);
//                            break;
//                        }
//                    } catch (Exception e) {
//                        if (!isDeviceActive) {
//                            setLed(false);
//                            sendResponse(exchange, "{\"status\":\"DEVICE_TIMEOUT\"}");
//                            return;
//                        }
//                    }
//
//                    try {
//                        Thread.sleep(100);
//                    } catch (Exception e) {
//                    }
//                }
//            } catch (IOException e) {
//                System.out.println("User left the page. Closing device.");
//                setLed(false);
//                turnDeviceOff();
//                return;
//            }
//
//            exchange.sendResponseHeaders(200, result.length());
//            try (OutputStream os = exchange.getResponseBody()) {
//                os.write(result.getBytes());
//            }
//        }
//    }
//
//    private static void setupCORS(HttpExchange exchange) {
//        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
//        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
//        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
//    }
//}