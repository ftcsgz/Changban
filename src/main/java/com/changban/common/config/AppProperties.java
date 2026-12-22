package com.changban.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 统一配置跨域访问、演示数据和天气坐标。
 */
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    /**
     * 逗号分隔的前端 Origin，生产环境务必改为实际域名。
     */
    private String corsAllowedOrigins =
            "http://localhost:5173,http://localhost:5174,http://localhost:5175,http://localhost:5176,http://localhost:5177,http://localhost:8080,"
                    + "http://127.0.0.1:5173,http://127.0.0.1:5174,http://127.0.0.1:5175,http://127.0.0.1:5176,http://127.0.0.1:5177,http://127.0.0.1:8080";

    /** 是否在启动时写入演示账号与数据 */
    private boolean seedDemoData = false;

    /** Open-Meteo 纬度（默认北京） */
    private double weatherLatitude = 39.9042;

    /** Open-Meteo 经度 */
    private double weatherLongitude = 116.4074;

    public List<String> getCorsAllowedOriginsList() {
        List<String> out = new ArrayList<>();
        for (String p : corsAllowedOrigins.split(",")) {
            String t = p.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    public String getCorsAllowedOrigins() {
        return corsAllowedOrigins;
    }

    public void setCorsAllowedOrigins(String corsAllowedOrigins) {
        this.corsAllowedOrigins = corsAllowedOrigins;
    }

    public boolean isSeedDemoData() {
        return seedDemoData;
    }

    public void setSeedDemoData(boolean seedDemoData) {
        this.seedDemoData = seedDemoData;
    }

    public double getWeatherLatitude() {
        return weatherLatitude;
    }

    public void setWeatherLatitude(double weatherLatitude) {
        this.weatherLatitude = weatherLatitude;
    }

    public double getWeatherLongitude() {
        return weatherLongitude;
    }

    public void setWeatherLongitude(double weatherLongitude) {
        this.weatherLongitude = weatherLongitude;
    }
}
