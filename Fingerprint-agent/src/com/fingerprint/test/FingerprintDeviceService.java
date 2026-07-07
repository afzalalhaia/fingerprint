package com.fingerprint.test;

import com.zkteco.biometric.FingerprintSensorEx;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class FingerprintDeviceService {
    private static FingerprintDeviceService instance;

    public long devHandle = 0;
    public volatile boolean isDeviceActive = false;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> timeoutTask = null;

    public byte[][] tempEnrolls = new byte[3][AppConfig.BUFFER_SIZE];
    public int fpWidth = 0;
    public int fpHeight = 0;

    private FingerprintDeviceService() {}

    public static synchronized FingerprintDeviceService getInstance() {
        if (instance == null) {
            instance = new FingerprintDeviceService();
        }
        return instance;
    }

    public boolean turnDeviceOn() {
        if (devHandle != 0)
            return true;

        devHandle = FingerprintSensorEx.OpenDevice(0);
        System.out.println("Device ID = " + devHandle);
        if (devHandle == 0)
            return false;

        isDeviceActive = true;

        byte[] paramValue = new byte[4];
        int[] size = new int[1];
        size[0] = 4;
        FingerprintSensorEx.GetParameters(devHandle, AppConfig.PARAM_WIDTH, paramValue, size);
        fpWidth = byteArrayToInt(paramValue);
        size[0] = 4;
        FingerprintSensorEx.GetParameters(devHandle, AppConfig.PARAM_HEIGHT, paramValue, size);
        fpHeight = byteArrayToInt(paramValue);
        System.out.println("Device Opened/ON.");
        return true;
    }

    public void turnDeviceOff() {
        if (devHandle != 0) {
            isDeviceActive = false;
            FingerprintSensorEx.CloseDevice(devHandle);
            devHandle = 0;
            System.out.println("Device Closed/Off.");
        }
    }

    public void startTimeout(int seconds) {
        if (timeoutTask != null && !timeoutTask.isDone()) {
            timeoutTask.cancel(false);
        }

        timeoutTask = scheduler.schedule(() -> {
            if (devHandle != 0) {
                System.out.println("Timeout reached. Shutting down device automatically...");
                turnDeviceOff();
            }
        }, seconds, TimeUnit.SECONDS);
    }

    public void setLed(boolean isOn) {
        if (devHandle == 0)
            return;
        byte[] led = new byte[4];
        led[0] = (byte) (isOn ? 1 : 0);
        FingerprintSensorEx.SetParameters(devHandle, AppConfig.PARAM_LED, led, 4);
    }

    public int byteArrayToInt(byte[] bytes) {
        int number = bytes[0] & 0xFF;
        number |= ((bytes[1] << 8) & 0xFF00);
        number |= ((bytes[2] << 16) & 0xFF0000);
        number |= ((bytes[3] << 24) & 0xFF000000);
        return number;
    }
}

//
//// প্যাকেজ ডিক্লারেশন
//package com.fingerprint.test;
//
//// ZKTeco ফিঙ্গারপ্রিন্ট সেন্সরের SDK এবং টাইমারের জন্য প্রয়োজনীয় ক্লাস ইম্পোর্ট করা হয়েছে
//import com.zkteco.biometric.FingerprintSensorEx;
//import java.util.concurrent.Executors;
//import java.util.concurrent.ScheduledExecutorService;
//import java.util.concurrent.ScheduledFuture;
//import java.util.concurrent.TimeUnit;
//
//// ফিঙ্গারপ্রিন্ট ডিভাইস পরিচালনার জন্য একটি সিঙ্গেলটন (Singleton) সার্ভিস ক্লাস
//public class FingerprintDeviceService {
//    // ক্লাসের একমাত্র ইনস্ট্যান্স রাখার জন্য ভেরিয়েবল (Singleton pattern)
//    private static FingerprintDeviceService instance;
//
//    // ডিভাইসের হ্যান্ডেল (Device Handle)। 0 মানে ডিভাইসটি এখনও খোলা হয়নি।
//    public long devHandle = 0;
//    // ডিভাইসটি বর্তমানে চালু আছে কিনা তা চেক করার জন্য ফ্ল্যাগ (Thread-safe করার জন্য volatile ব্যবহার করা হয়েছে)
//    public volatile boolean isDeviceActive = false;
//
//    // ডিভাইস অটো-অফ করার জন্য একটি ব্যাকগ্রাউন্ড টাইমার/শিডিউলার তৈরি করা হয়েছে
//    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
//    // চলমান টাইমআউট টাস্কটির রেফারেন্স রাখার জন্য (যাতে প্রয়োজনে এটিকে বাতিল করা যায়)
//    private ScheduledFuture<?> timeoutTask = null;
//
//    // ফিঙ্গারপ্রিন্ট রেজিস্ট্রেশনের সময় সাময়িকভাবে ৩টি আঙুলের ছাপ সংরক্ষণের জন্য 2D অ্যারে
//    public byte[][] tempEnrolls = new byte[3][AppConfig.BUFFER_SIZE];
//    // ফিঙ্গারপ্রিন্ট ইমেজের প্রস্থ (Width) সংরক্ষণের জন্য
//    public int fpWidth = 0;
//    // ফিঙ্গারপ্রিন্ট ইমেজের উচ্চতা (Height) সংরক্ষণের জন্য
//    public int fpHeight = 0;
//
//    // প্রাইভেট কনস্ট্রাক্টর, যাতে বাইরে থেকে নতুন করে অবজেক্ট তৈরি না করা যায় (Singleton Pattern)
//    private FingerprintDeviceService() {}
//
//    // ক্লাসের সিঙ্গেল ইনস্ট্যান্স ফেরত দেওয়ার জন্য থ্রেড-সেফ (synchronized) মেথড
//    public static synchronized FingerprintDeviceService getInstance() {
//        // যদি ইনস্ট্যান্স আগে থেকে তৈরি না থাকে, তবে নতুন তৈরি করবে
//        if (instance == null) {
//            instance = new FingerprintDeviceService();
//        }
//        // ইনস্ট্যান্সটি ফেরত দেবে
//        return instance;
//    }
//
//    // ফিঙ্গারপ্রিন্ট ডিভাইস চালু করার বা সংযোগ করার মেথড
//    public boolean turnDeviceOn() {
//        // যদি ডিভাইস আগেই চালু থাকে (devHandle 0 না হয়), তবে true রিটার্ন করবে
//        if (devHandle != 0)
//            return true;
//
//        // ডিভাইস খোলার চেষ্টা করছে (পোর্ট 0 ব্যবহার করে)
//        devHandle = FingerprintSensorEx.OpenDevice(0);
//        System.out.println("Device ID = " + devHandle);
//        // যদি ডিভাইস না খোলে (handle 0 হয়), তবে false রিটার্ন করবে
//        if (devHandle == 0)
//            return false;
//
//        // ডিভাইস চালু হয়ে গেছে এমন ফ্ল্যাগ সেট করছে
//        isDeviceActive = true;
//
//        // ডিভাইসের Width এবং Height প্যারামিটার পড়ার জন্য বাইট অ্যারে এবং সাইজ ভেরিয়েবল
//        byte[] paramValue = new byte[4];
//        int[] size = new int[1];
//        size[0] = 4;
//        // ডিভাইসের প্রস্থ (Width) প্যারামিটার নিয়ে আসছে
//        FingerprintSensorEx.GetParameters(devHandle, AppConfig.PARAM_WIDTH, paramValue, size);
//        // বাইট অ্যারেকে ইন্টিজারে রূপান্তর করে fpWidth এ সেভ করছে
//        fpWidth = byteArrayToInt(paramValue);
//        size[0] = 4;
//        // ডিভাইসের উচ্চতা (Height) প্যারামিটার নিয়ে আসছে
//        FingerprintSensorEx.GetParameters(devHandle, AppConfig.PARAM_HEIGHT, paramValue, size);
//        // বাইট অ্যারেকে ইন্টিজারে রূপান্তর করে fpHeight এ সেভ করছে
//        fpHeight = byteArrayToInt(paramValue);
//        System.out.println("Device Opened/ON.");
//        // সব ঠিক থাকলে true রিটার্ন করছে
//        return true;
//    }
//
//    // ফিঙ্গারপ্রিন্ট ডিভাইস বন্ধ করার মেথড
//    public void turnDeviceOff() {
//        // ডিভাইস চালু থাকলে (devHandle 0 না হলে) এই ব্লকে ঢুকবে
//        if (devHandle != 0) {
//            // ডিভাইস বন্ধ হয়ে গেছে এমন ফ্ল্যাগ সেট করছে
//            isDeviceActive = false;
//            // ডিভাইসের সাথে সংযোগ বিচ্ছিন্ন (Close) করছে
//            FingerprintSensorEx.CloseDevice(devHandle);
//            // হ্যান্ডেলটি 0 করে দিচ্ছে যাতে পরবর্তীতে নতুন করে চালু করা যায়
//            devHandle = 0;
//            System.out.println("Device Closed/Off.");
//        }
//    }
//
//    // নির্দিষ্ট সময় পরে ডিভাইস অটোমেটিক বন্ধ করার জন্য টাইমআউট শুরু করার মেথড
//    public void startTimeout(int seconds) {
//        // আগের কোনো টাইমআউট টাস্ক চলমান থাকলে সেটি বাতিল (cancel) করে দেবে
//        if (timeoutTask != null && !timeoutTask.isDone()) {
//            timeoutTask.cancel(false);
//        }
//
//        // নতুন একটি টাইমআউট টাস্ক শিডিউল করছে
//        timeoutTask = scheduler.schedule(() -> {
//            // নির্দিষ্ট সময় পার হয়ে গেলে ডিভাইসটি চালু থাকলে অটোমেটিক বন্ধ করে দেবে
//            if (devHandle != 0) {
//                System.out.println("Timeout reached. Shutting down device automatically...");
//                // ডিভাইস বন্ধ করার মেথড কল করছে
//                turnDeviceOff();
//            }
//        }, seconds, TimeUnit.SECONDS);
//    }
//
//    // ডিভাইসের LED লাইট অন/অফ করার মেথড
//    public void setLed(boolean isOn) {
//        // ডিভাইস বন্ধ থাকলে কিছু না করে মেথড থেকে বেরিয়ে যাবে
//        if (devHandle == 0)
//            return;
//        // LED কন্ট্রোলের জন্য ৪ বাইটের অ্যারে তৈরি করছে
//        byte[] led = new byte[4];
//        // isOn true হলে ১ এবং false হলে ০ সেট করছে
//        led[0] = (byte) (isOn ? 1 : 0);
//        // ডিভাইসে এই প্যারামিটার পাঠিয়ে LED অন/অফ করছে
//        FingerprintSensorEx.SetParameters(devHandle, AppConfig.PARAM_LED, led, 4);
//    }
//
//    // ৪ বাইটের অ্যারেকে একটি ৩২-বিট ইন্টিজারে রূপান্তর করার হেল্পার মেথড (Little-endian ফরম্যাটে)
//    public int byteArrayToInt(byte[] bytes) {
//        // প্রথম বাইট নিয়ে ০-৭ বিট সেট করছে
//        int number = bytes[0] & 0xFF;
//        // দ্বিতীয় বাইট নিয়ে ৮-১৫ বিট সেট করছে
//        number |= ((bytes[1] << 8) & 0xFF00);
//        // তৃতীয় বাইট নিয়ে ১৬-২৩ বিট সেট করছে
//        number |= ((bytes[2] << 16) & 0xFF0000);
//        // চতুর্থ বাইট নিয়ে ২৪-৩১ বিট সেট করছে
//        number |= ((bytes[3] << 24) & 0xFF000000);
//        // ফাইনাল ইন্টিজার মানটি ফেরত দিচ্ছে
//        return number;
//    }
//}