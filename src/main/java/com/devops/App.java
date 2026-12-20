package com.devops;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class App {

    public static String getMessage() {
        return "Hello from Jenkins + Maven + Docker CI/CD Pipeline!";
    }

    public static HttpServer startServer(int port) throws IOException {

        HttpServer server = HttpServer.create(
            new InetSocketAddress("0.0.0.0", port), 0
        );

        server.createContext("/", exchange -> {
            String response = getMessage();
            byte[] data = response.getBytes(StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                "Content-Type", "text/plain; charset=UTF-8"
            );

            exchange.sendResponseHeaders(200, data.length);
            exchange.getResponseBody().write(data);
            exchange.close();
        });

        server.createContext("/health", exchange -> {
            String response =
                "{\"status\":\"UP\",\"service\":\"jenkins-maven-cicd\"}";

            byte[] data = response.getBytes(StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                "Content-Type", "application/json"
            );

            exchange.sendResponseHeaders(200, data.length);
            exchange.getResponseBody().write(data);
            exchange.close();
        });

        server.start();
        return server;
    }

    public static void main(String[] args) throws IOException {
        startServer(8081);
        System.out.println("Application running on port 8081");
    }
}
