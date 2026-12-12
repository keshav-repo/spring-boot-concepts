package com.example.invoice.service;

import java.net.InetAddress;
import java.net.UnknownHostException;

import org.springframework.stereotype.Component;

/** Name of the machine answering the request; in Kubernetes this is the pod name. */
@Component
public class HostInfo {

    private final String hostname = resolve();

    public String hostname() {
        return hostname;
    }

    private static String resolve() {
        String env = System.getenv("HOSTNAME");
        if (env != null && !env.isBlank()) {
            return env;
        }
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
