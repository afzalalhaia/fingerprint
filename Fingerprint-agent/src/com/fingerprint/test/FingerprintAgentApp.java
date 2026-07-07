package com.fingerprint.test;

import com.fingerprint.test.handlers.*;
import com.sun.net.httpserver.HttpServer;
import com.zkteco.biometric.FingerprintSensorEx;

import java.net.InetSocketAddress;

public class FingerprintAgentApp {

    public static void main(String[] args) {
        FingerprintSensorEx.Init();

        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(AppConfig.SERVER_PORT), 0);
            server.createContext("/enroll-step", new StepHandler());
            server.createContext("/scan", new ScanHandler());
            server.createContext("/verify", new VerifyHandler());
            server.createContext("/identify", new IdentifyHandler());
            server.createContext("/cancel-session", new CancelHandler());

            server.setExecutor(null);
            server.start();
            System.out.println("Helper running on " + AppConfig.SERVER_PORT + ". Device is currently OFF.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}