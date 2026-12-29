package com.actor.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "actor.upload")
public class UploadConfig {

    private String dir = "./uploads";

    public String getDir() { return dir; }
    public void setDir(String dir) { this.dir = dir; }
}
