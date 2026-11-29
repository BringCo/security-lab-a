package com.lab.sec.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 口令复杂度策略（必做项 2）：
 *   长度 >= 8，且同时包含 大写字母 / 小写字母 / 数字 / 特殊符号 四类。
 * 另对常见弱口令做黑名单兜底（即使凑够四类也拒绝，如 "Abcdef1!" 之外的通用弱口令不在此列，
 * 只拦经典弱口令，避免误伤正常用户）。
 */
public final class PasswordPolicy {

    private static final Set<String> BLACKLIST = Set.of(
            "12345678", "123456789", "11111111", "88888888",
            "password", "password1", "qwerty123", "abc12345",
            "admin123", "a1234567", "abcd1234", "1qaz2wsx",
            "P@ssw0rd", "Aa123456"
    );

    private PasswordPolicy() {}

    /** 返回违规原因列表，空列表 = 通过 */
    public static List<String> check(String password, int minLength) {
        List<String> errors = new ArrayList<>();
        if (password == null || password.isEmpty()) {
            errors.add("口令不能为空");
            return errors;
        }
        if (password.length() < minLength) {
            errors.add("口令长度不得少于 " + minLength + " 位");
        }
        boolean upper = false, lower = false, digit = false, special = false;
        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c)) upper = true;
            else if (Character.isLowerCase(c)) lower = true;
            else if (Character.isDigit(c)) digit = true;
            else if (isAsciiSpecial(c)) special = true;
        }
        if (!upper) errors.add("必须包含大写字母");
        if (!lower) errors.add("必须包含小写字母");
        if (!digit) errors.add("必须包含数字");
        if (!special) errors.add("必须包含特殊符号（如 !@#$%^&*_+-=）");
        if (BLACKLIST.contains(password)) errors.add("该口令在常见弱口令黑名单中");
        return errors;
    }

    private static boolean isAsciiSpecial(char c) {
        return (c >= 33 && c <= 47) || (c >= 58 && c <= 64) || (c >= 91 && c <= 96) || (c >= 123 && c <= 126);
    }
}
