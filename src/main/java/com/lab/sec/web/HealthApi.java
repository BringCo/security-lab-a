package com.lab.sec.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lab.sec.util.SecurityProps;

@RestController
public class HealthApi {

    private final SecurityProps props;

    public HealthApi(SecurityProps props) {
        this.props = props;
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("module", "A-身份鉴别");
        m.put("hardened", props.isHardened());
        m.put("passwordMinLength", props.getPasswordMinLength());
        m.put("passwordMaxAgeDays", props.getPasswordMaxAgeDays());
        m.put("lockFailedTimes", props.getLockFailedTimes());
        m.put("lockSeconds", props.getLockSeconds());
        m.put("sessionTimeoutSeconds", props.getSessionTimeoutSeconds());
        return m;
    }
}
