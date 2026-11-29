package com.lab.sec.util;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 安全策略参数。全部来自配置，便于"临时改小演示"：
 *   --app.security.lock-seconds=10
 *   --app.security.session-timeout-seconds=30
 *   --app.security.password-max-age-days=0
 *   --app.security.hardened=false   （原始未加固状态，用于对比演示）
 */
@ConfigurationProperties(prefix = "app.security")
public class SecurityProps {

    /** 总开关：false = 原始系统（安全功能留空），true = 加固后 */
    private boolean hardened = true;

    /** 口令最长使用天数，超过则强制修改 */
    private int passwordMaxAgeDays = 90;

    /** 连续失败多少次锁定 */
    private int lockFailedTimes = 5;

    /** 锁定时长（秒） */
    private int lockSeconds = 600;

    /** 无操作超时（秒） */
    private int sessionTimeoutSeconds = 900;

    /** 口令最小长度 */
    private int passwordMinLength = 8;

    public boolean isHardened() { return hardened; }
    public void setHardened(boolean hardened) { this.hardened = hardened; }
    public int getPasswordMaxAgeDays() { return passwordMaxAgeDays; }
    public void setPasswordMaxAgeDays(int v) { this.passwordMaxAgeDays = v; }
    public int getLockFailedTimes() { return lockFailedTimes; }
    public void setLockFailedTimes(int v) { this.lockFailedTimes = v; }
    public int getLockSeconds() { return lockSeconds; }
    public void setLockSeconds(int v) { this.lockSeconds = v; }
    public int getSessionTimeoutSeconds() { return sessionTimeoutSeconds; }
    public void setSessionTimeoutSeconds(int v) { this.sessionTimeoutSeconds = v; }
    public int getPasswordMinLength() { return passwordMinLength; }
    public void setPasswordMinLength(int v) { this.passwordMinLength = v; }
}
