import com.zkteco.biometric.FingerprintSensorEx;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.Base64;

public class FingerprintHelper {
    public static long devHandle = 0;
    public static byte[][] tempEnrolls = new byte[3][2048];

    public static int fpWidth = 0;
    public static int fpHeight = 0;

    public static void main(String[] args) {
        FingerprintSensorEx.Init();

        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(8085), 0);
            server.createContext("/enroll-step", new StepHandler());
            server.createContext("/scan", new ScanHandler());
            server.createContext("/verify", new VerifyHandler());

            server.setExecutor(null);
            server.start();
            System.out.println("Helper running on 8085. Device is currently OFF.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // স্মার্ট ডিভাইস অন
    public static boolean turnDeviceOn() {
        if (devHandle != 0)
            return true;

        devHandle = FingerprintSensorEx.OpenDevice(0);
        if (devHandle == 0)
            return false;

        byte[] paramValue = new byte[4];
        int[] size = new int[1];
        size[0] = 4;
        FingerprintSensorEx.GetParameters(devHandle, 1, paramValue, size);
        fpWidth = byteArrayToInt(paramValue);
        size[0] = 4;
        FingerprintSensorEx.GetParameters(devHandle, 2, paramValue, size);
        fpHeight = byteArrayToInt(paramValue);
        System.out.println("Device Opened/ON.");
        return true;
    }

    // ডিভাইস অফ
    public static void turnDeviceOff() {
        if (devHandle != 0) {
            FingerprintSensorEx.CloseDevice(devHandle);
            devHandle = 0;
            System.out.println("Device Closed/Off.");
        }
    }

    // LED কন্ট্রোল
    public static void setLed(boolean isOn) {
        if (devHandle == 0)
            return;
        byte[] led = new byte[4];
        led[0] = (byte) (isOn ? 1 : 0);
        FingerprintSensorEx.SetParameters(devHandle, 102, led, 4);
    }

    public static int byteArrayToInt(byte[] bytes) {
        int number = bytes[0] & 0xFF;
        number |= ((bytes[1] << 8) & 0xFF00);
        number |= ((bytes[2] << 16) & 0xFF0000);
        number |= ((bytes[3] << 24) & 0xFF000000);
        return number;
    }

    static class VerifyHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            setupCORS(exchange);
            if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            if (!turnDeviceOn()) {
                exchange.sendResponseHeaders(500, -1);
                return;
            }

            InputStream is = exchange.getRequestBody();
            String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            String[] parts = body.split("\\|");
            String result = "0";

            if (parts.length == 2) {
                byte[] scannedBlob = new byte[2048];
                byte[] dbBlob = new byte[2048];
                FingerprintSensorEx.Base64ToBlob(parts[0].trim(), scannedBlob, 2048);
                FingerprintSensorEx.Base64ToBlob(parts[1].trim(), dbBlob, 2048);
                int score = FingerprintSensorEx.DBMatch(devHandle, dbBlob, scannedBlob);
                result = String.valueOf(score);
            }
            turnDeviceOff();
            exchange.sendResponseHeaders(200, result.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(result.getBytes());
            }
        }
    }

    static class StepHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            setupCORS(exchange);
            String query = exchange.getRequestURI().getQuery();
            int step = Integer.parseInt(query.split("=")[1]);

            if (!turnDeviceOn()) {
                sendResponse(exchange, "{\"status\":\"FAILED\"}");
                return;
            }

            byte[] imgBuffer = new byte[fpWidth * fpHeight];
            byte[] currentTemp = new byte[2048];
            int[] size = new int[] { 2048 };

            try {
                // =========================================================
                // হ্যাং সমাধানের ট্রিক: নতুন স্ক্যান শুরু করার আগে ৩০০ মিলিসেকেন্ড সেন্সরকে
                // রেস্ট দেওয়া হচ্ছে
                // এতে ভুল আঙুল তুলে নিলে সেন্সর আটকে যাবে না
                // =========================================================
                try {
                    Thread.sleep(300);
                } catch (Exception e) {
                }

                // স্ক্যানের জন্য প্রস্তুত -> LED ON
                setLed(true);

                while (true) {
                    if (FingerprintSensorEx.AcquireFingerprint(devHandle, imgBuffer, currentTemp, size) == 0) {

                        // আঙুল পড়ামাত্রই LED OFF
                        setLed(false);

                        String imageBase64 = getImageBase64(imgBuffer, fpWidth, fpHeight);
                        String currentTemplateBase64 = FingerprintSensorEx.BlobToBase64(currentTemp, size[0]);

                        if (step > 1) {
                            int score = FingerprintSensorEx.DBMatch(devHandle, tempEnrolls[step - 2], currentTemp);
                            if (score <= 30) {
                                String result = "{\"status\":\"WRONG_FINGER\", \"image\":\"" + imageBase64 + "\"}";
                                sendResponse(exchange, result);
                                return;
                            }
                        }

                        tempEnrolls[step - 1] = currentTemp.clone();
                        String result = "";

                        if (step == 3) {
                            byte[] masterTemplate = new byte[2048];
                            if (FingerprintSensorEx.DBMerge(devHandle, tempEnrolls[0], tempEnrolls[1], tempEnrolls[2],
                                    masterTemplate, size) == 0) {
                                byte[] finalTemplate = new byte[size[0]];
                                System.arraycopy(masterTemplate, 0, finalTemplate, 0, size[0]);
                                String templateBase64 = FingerprintSensorEx.BlobToBase64(finalTemplate, size[0]);
                                result = "{\"status\":\"ENROLL_SUCCESS\", \"template\":\"" + templateBase64
                                        + "\", \"image\":\"" + imageBase64 + "\"}";
                                turnDeviceOff(); // ৩য় ধাপ সফল হলে ডিভাইস অফ
                            } else {
                                result = "{\"status\":\"FAILED\"}";
                            }
                        } else {
                            result = "{\"status\":\"STEP_SUCCESS\", \"image\":\"" + imageBase64
                                    + "\", \"currentTemplate\":\"" + currentTemplateBase64 + "\"}";
                        }
                        sendResponse(exchange, result);
                        return;
                    }
                    try {
                        Thread.sleep(100);
                    } catch (Exception e) {
                    }
                }
            } catch (Exception e) {
                // =========================================================
                // সেফটি নেট: যদি কোনো কারণে কোড ক্র্যাশ করে, তবুও LED বা ডিভাইস আটকে থাকবে না
                // =========================================================
                setLed(false);
                e.printStackTrace();
                sendResponse(exchange, "{\"status\":\"FAILED\"}");
            }
        }
    }

    private static String getImageBase64(byte[] imageBuf, int width, int height) {
        try {
            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
            img.getRaster().setDataElements(0, 0, width, height, imageBuf);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(img, "jpg", baos);
            byte[] bytes = baos.toByteArray();
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            return "";
        }
    }

    private static void sendResponse(HttpExchange exchange, String response) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, response.getBytes().length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response.getBytes());
        }
    }

    static class ScanHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            setupCORS(exchange);
            String result = "NOT_FOUND";
            if (!turnDeviceOn()) {
                exchange.sendResponseHeaders(500, -1);
                return;
            }

            try {
                Thread.sleep(300);
            } catch (Exception e) {
            } // হ্যাং প্রতিরোধ

            byte[] imgBuffer = new byte[fpWidth * fpHeight];
            byte[] template = new byte[2048];
            int[] size = new int[] { 2048 };

            setLed(true);
            while (true) {
                if (FingerprintSensorEx.AcquireFingerprint(devHandle, imgBuffer, template, size) == 0) {
                    setLed(false);
                    byte[] finalTemplate = new byte[size[0]];
                    System.arraycopy(template, 0, finalTemplate, 0, size[0]);
                    result = FingerprintSensorEx.BlobToBase64(finalTemplate, size[0]);
                    break;
                }
                try {
                    Thread.sleep(100);
                } catch (Exception e) {
                }
            }
            turnDeviceOff();
            exchange.sendResponseHeaders(200, result.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(result.getBytes());
            }
        }
    }

    private static void setupCORS(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
    }
}