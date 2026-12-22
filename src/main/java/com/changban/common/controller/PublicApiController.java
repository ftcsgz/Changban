package com.changban.common.controller;

import com.changban.auth.service.RecoveryMail;
import com.changban.common.service.WeatherService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 无需认证的公共接口：健康检查、部署信息（不含敏感数据）。
 */
@RestController
@RequestMapping("/api/public")
public class PublicApiController {

    @Autowired
    private WeatherService weatherService;

    @Value("${spring.application.name:web}")
    private String applicationName;

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", "UP");
        m.put("application", applicationName);
        return m;
    }

    @Autowired
    private RecoveryMail recoveryMail;

    @GetMapping("/recovery-options")
    public Map<String, Boolean> recoveryOptions() {
        return Map.of("mailAvailable", recoveryMail.available());
    }

    @GetMapping("/info")
    public Map<String, String> info() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("name", "常伴");
        m.put("description", "面向父母和子女的家庭健康与关怀网站");
        m.put("docs", "详见仓库 README 部署与配置说明");
        return m;
    }

    /** 当前天气（后端代理 Open-Meteo，避免前端跨域） */
    @GetMapping("/weather")
    public Map<String, Object> weather() {
        return weatherService.getCurrentWeather();
    }
}
