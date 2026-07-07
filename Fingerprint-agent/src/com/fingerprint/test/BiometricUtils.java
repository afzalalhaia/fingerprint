package com.fingerprint.test;

import com.sun.net.httpserver.HttpExchange;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Base64;
import javax.imageio.ImageIO;

public class BiometricUtils {

    public static String getImageBase64(byte[] imageBuf, int width, int height) {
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

    public static void sendResponse(HttpExchange exchange, String response) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, response.getBytes().length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response.getBytes());
        }
    }

    public static void setupCORS(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
    }
}

//
//
//    // র ফিঙ্গারপ্রিন্ট সেন্সর থেকে পাওয়া র বাইট ডেটাকে ইমেজে রূপান্তর করে Base64 স্ট্রিং হিসেবে ফেরত দেওয়ার মেথড
//    public static String getImageBase64(byte[] imageBuf, int width, int height) {
//        try {
//            // প্রস্থ (width) এবং উচ্চতা (height) দিয়ে একটি গ্রেস্কেল (Grayscale - TYPE_BYTE_GRAY) ইমেজ অবজেক্ট তৈরি করছে
//            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
//            // র বাইট অ্যারের ডেটাগুলো ইমেজের পিক্সেল (Raster) হিসেবে সেট করছে
//            img.getRaster().setDataElements(0, 0, width, height, imageBuf);
//            // ইমেজকে বাইট আকারে মেমোরিতে ধরে রাখার জন্য ByteArrayOutputStream তৈরি করছে
//            ByteArrayOutputStream baos = new ByteArrayOutputStream();
//            // ইমেজটিকে JPG ফরম্যাটে এনকোড করে baos এর ভেতর লিখছে
//            ImageIO.write(img, "jpg", baos);
//            // ইমেজের বাইট ডেটাগুলোকে একটি বাইট অ্যারেতে রূপান্তর করছে
//            byte[] bytes = baos.toByteArray();
//            // বাইট অ্যারেটিকে Base64 স্ট্রিংয়ে রূপান্তর করে ফেরত দিচ্ছে (যাতে JSON বা টেক্সট হিসেবে পাঠানো যায়)
//            return Base64.getEncoder().encodeToString(bytes);
//        } catch (Exception e) {
//            // কোনো এরর হলে ফাঁকা স্ট্রিং ফেরত দিচ্ছে
//            return "";
//        }
//    }
//
//    // HTTP রিকোয়েস্টের বিপরীতে ক্লায়েন্টকে JSON রেসপন্স পাঠানোর মেথড
//    public static void sendResponse(HttpExchange exchange, String response) throws IOException {
//        // রেসপন্স হেডারে কন্টেন্ট টাইপ JSON হিসেবে সেট করছে
//        exchange.getResponseHeaders().set("Content-Type", "application/json");
//        // HTTP স্ট্যাটাস কোড 200 (OK) এবং রেসপন্সের বাইট লেংথ সেট করে হেডার পাঠাচ্ছে
//        exchange.sendResponseHeaders(200, response.getBytes().length);
//        // রেসপন্স বডি বা আসল ডেটা লেখার জন্য আউটপুট স্ট্রিম খুলছে (try-with-resources ব্যবহার করা হয়েছে যা অটোমেটিক স্ট্রিম ক্লোজ করবে)
//        try (OutputStream os = exchange.getResponseBody()) {
//            // রেসপন্স স্ট্রিংটিকে বাইটে রূপান্তর করে আউটপুট স্ট্রিমে লিখে ক্লায়েন্টকে পাঠাচ্ছে
//            os.write(response.getBytes());
//        }
//    }
//
//    // ক্রস-অরিজিন রিসোর্স শেয়ারিং (CORS) কনফিগার করার মেথড, যাতে অন্য ডোমেইন বা পোর্ট থেকে এই সার্ভারে রিকোয়েস্ট করা যায়
//    public static void setupCORS(HttpExchange exchange) {
//        // যেকোনো অরিজিন (ওয়েবসাইট/ক্লায়েন্ট) থেকে রিকোয়েস্ট করার অনুমতি দিচ্ছে (* দিয়ে সব বোঝানো হয়েছে)
//        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
//        // কোন কোন HTTP মেথড (GET, POST, OPTIONS) ব্যবহার করা যাবে তা নির্ধারণ করছে
//        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
//        // রিকোয়েস্টে কোন কোন হেডার (যেমন- Content-Type) পাঠানো যাবে তা নির্ধারণ করছে
//        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
//    }
//}