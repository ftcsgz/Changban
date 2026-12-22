package com.changban.common.service;

import com.changban.common.config.AppProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 代理 Open-Meteo 当前天气（无需密钥），坐标来自配置。
 */
@Service
public class WeatherService {

    @Autowired
    private AppProperties appProperties;

    @Autowired
    private RestTemplate restTemplate;

    public Map<String, Object> getCurrentWeather() {
        Map<String, Object> err = new LinkedHashMap<>();
        try {
            double lat = appProperties.getWeatherLatitude();
            double lon = appProperties.getWeatherLongitude();
            String url = String.format(
                    "https://api.open-meteo.com/v1/forecast?latitude=%s&longitude=%s&current_weather=true",
                    lat, lon);
            @SuppressWarnings("unchecked")
            Map<String, Object> body = restTemplate.getForObject(url, Map.class);
            if (body == null || !body.containsKey("current_weather")) {
                err.put("ok", false);
                err.put("message", "天气数据为空");
                return err;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> cw = (Map<String, Object>) body.get("current_weather");
            double temp = ((Number) cw.get("temperature")).doubleValue();
            int code = ((Number) cw.get("weathercode")).intValue();
            Map<String, Object> ok = new LinkedHashMap<>();
            ok.put("ok", true);
            ok.put("temperature", Math.round(temp * 10) / 10.0);
            ok.put("weatherCode", code);
            ok.put("description", wmoToZh(code));
            ok.put("latitude", lat);
            ok.put("longitude", lon);
            return ok;
        } catch (Exception e) {
            err.put("ok", false);
            err.put("message", "暂时无法获取天气");
            return err;
        }
    }

    private static String wmoToZh(int code) {
        if (code == 0) return "晴";
        if (code <= 3) return "多云";
        if (code <= 48) return "雾";
        if (code <= 67) return "雨";
        if (code <= 77) return "降雪";
        if (code <= 82) return "阵雨";
        if (code <= 86) return "降雪";
        if (code <= 99) return "雷暴";
        return "其他";
    }
}
