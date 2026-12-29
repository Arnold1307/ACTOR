package com.actor.shared.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.DataOutputStream;
import java.io.InputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Optional ClamAV virus scan via clamd INSTREAM protocol (RFC clamd).
 * Set CLAMAV_ENABLED=true + start: docker compose --profile clamav up -d
 * Falls back gracefully (UNAVAILABLE) if clamd is not reachable.
 */
@Service
public class ClamAvService {

    private static final Logger log = LoggerFactory.getLogger(ClamAvService.class);
    private static final int CHUNK_SIZE = 4096;
    private static final int TIMEOUT_MS = 15_000;

    @Value("${actor.clamav.enabled:false}")
    private boolean enabled;

    @Value("${actor.clamav.host:localhost}")
    private String host;

    @Value("${actor.clamav.port:3310}")
    private int port;

    public enum ScanResult { CLEAN, INFECTED, UNAVAILABLE }

    /**
     * Scans the given bytes. Returns CLEAN, INFECTED, or UNAVAILABLE when clamd is not reachable.
     */
    public ScanResult scan(byte[] data) {
        if (!enabled) return ScanResult.CLEAN;

        try (Socket socket = new Socket(host, port)) {
            socket.setSoTimeout(TIMEOUT_MS);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            InputStream in = socket.getInputStream();

            out.write("nINSTREAM\n".getBytes(StandardCharsets.US_ASCII));

            for (int offset = 0; offset < data.length; offset += CHUNK_SIZE) {
                int len = Math.min(CHUNK_SIZE, data.length - offset);
                out.writeInt(len);
                out.write(data, offset, len);
            }
            out.writeInt(0);
            out.flush();

            String response = readResponse(in);
            if (response.contains("FOUND")) {
                log.warn("ClamAV: virus detected — {}", response.trim());
                return ScanResult.INFECTED;
            }
            return ScanResult.CLEAN;
        } catch (Exception e) {
            log.warn("ClamAV unavailable ({}:{}): {}", host, port, e.getMessage());
            return ScanResult.UNAVAILABLE;
        }
    }

    private String readResponse(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = in.read()) != -1 && b != '\n') {
            sb.append((char) b);
        }
        return sb.toString();
    }
}
