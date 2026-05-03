//package com.fingerprint.test;
//
//import com.zkteco.biometric.FingerprintSensorEx;
//import jakarta.annotation.PostConstruct;
//import jakarta.annotation.PreDestroy;
//import org.springframework.stereotype.Component;
//
//@Component
//public class ZkSdkInitializer {
//
//    static {
//        try {
//            // লাইব্রেরি লোড করার প্রফেশনাল পদ্ধতি
//            System.loadLibrary("zkfp");
//            System.out.println("Native Library 'zkfp' loaded successfully.");
//        } catch (UnsatisfiedLinkError e) {
//            System.err.println("Native code library failed to load.\n" + e);
//        }
//    }
//
//    @PostConstruct
//    public void init() {
//        // ১. SDK ইনিশিয়ালাইজ করা
//        int ret = FingerprintSensorEx.Init();
//        if (ret == 0) {
//            System.out.println("ZKTeco SDK সফলভাবে সার্ভারে ইনিশিয়ালাইজ হয়েছে।");
//        } else {
//            System.err.println("ZKTeco SDK ইনিশিয়ালাইজ ব্যর্থ! কোড: " + ret);
//        }
//    }
//
//    @PreDestroy
//    public void terminate() {
//        // অ্যাপ্লিকেশন বন্ধ হওয়ার সময় SDK বন্ধ করা
//        FingerprintSensorEx.Terminate();
//        System.out.println("ZKTeco SDK বন্ধ করা হয়েছে।");
//    }
//}