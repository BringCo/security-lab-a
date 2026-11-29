package com.lab.sec.web;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lab.sec.dao.UserDao;
import com.lab.sec.util.Audit;
import com.lab.sec.util.PasswordHasher;
import com.lab.sec.util.PasswordPolicy;
import com.lab.sec.util.SecurityProps;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 身份鉴别模块核心接口。
 * 必做 1 身份标识唯一性 / 必做 2 口令复杂度 / 必做 3 90 天强制改密
 * 加分 4 连续失败锁定 / 选做 5 会话超时 + 旧凭证重放 401
 */
@RestController
@RequestMapping("/api")
public class AuthApi {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,32}$");

    private final UserDao userDao;
    private final SecurityProps props;
    private final Audit audit;

    public AuthApi(UserDao userDao, SecurityProps props, Audit audit) {
        this.userDao = userDao;
        this.props = props;
        this.audit = audit;
    }

    // ---------------- 注册 ----------------
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> body, HttpServletRequest req) {
        String username = trim(body.get("username"));
        String password = body.get("password");

        if (username == null || !USERNAME.matcher(username).matches()) {
            return bad("用户名须为 3-32 位字母、数字或下划线");
        }
        if (props.isHardened()) {
            List<String> errs = PasswordPolicy.check(password, props.getPasswordMinLength());
            if (!errs.isEmpty()) {
                audit.log(req, "REGISTER_REJECT_WEAK_PWD", username, String.join("；", errs));
                return bad("口令不符合复杂度要求：" + String.join("；", errs));
            }
        }

        // 业务层先查一次，给友好提示；真正的兜底是数据库唯一约束（DuplicateKeyException）
        if (userDao.findByUsername(username) != null) {
            audit.log(req, "REGISTER_REJECT_DUP", username, "用户名已存在（业务层）");
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("ok", false, "error", "用户名已存在"));
        }
        boolean inserted = userDao.insert(username, PasswordHasher.hash(password));
        if (!inserted) {
            audit.log(req, "REGISTER_REJECT_DUP", username, "用户名已存在（数据库唯一约束）");
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("ok", false, "error", "用户名已存在"));
        }
        audit.log(req, "REGISTER_OK", username, "注册成功");
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("ok", true, "username", username));
    }

    // ---------------- 登录 ----------------
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body, HttpServletRequest req) {
        String username = trim(body.get("username"));
        String password = body.get("password");
        if (username == null || password == null) {
            return bad("用户名和口令不能为空");
        }

        UserDao.User user = userDao.findByUsername(username);
        if (user == null) {
            audit.log(req, "LOGIN_FAIL", username, "用户不存在");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("ok", false, "error", "用户名或口令错误"));
        }

        // ① 先判锁定：锁定期内即使口令正确也拒绝，且不再累加失败次数
        if (props.isHardened() && user.isLocked()) {
            long remain = java.time.Duration.between(LocalDateTime.now(), user.lockedUntil()).getSeconds();
            audit.log(req, "LOGIN_LOCKED", username, "锁定期内尝试登录，剩余 " + Math.max(remain, 0) + " 秒");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ok", false);
            m.put("error", "账号已锁定，请稍后再试");
            m.put("lockedRemainingSeconds", Math.max(remain, 0));
            return ResponseEntity.status(HttpStatus.LOCKED).body(m);
        }

        if (!PasswordHasher.verify(password, user.passwordHash())) {
            if (props.isHardened()) {
                int failed = user.failedCount() + 1;
                LocalDateTime lockUntil = null;
                if (failed >= props.getLockFailedTimes()) {
                    lockUntil = LocalDateTime.now().plusSeconds(props.getLockSeconds());
                    failed = 0; // 锁定后计数归零，解锁重新计
                    audit.log(req, "ACCOUNT_LOCKED", username,
                            "连续失败 " + props.getLockFailedTimes() + " 次，锁定 " + props.getLockSeconds() + " 秒");
                } else {
                    audit.log(req, "LOGIN_FAIL", username, "口令错误（第 " + failed + " 次）");
                }
                userDao.updateFailedCount(user.id(), failed, lockUntil);
                if (lockUntil != null) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("ok", false);
                    m.put("error", "连续 " + props.getLockFailedTimes() + " 次口令错误，账号已锁定");
                    m.put("lockedRemainingSeconds", props.getLockSeconds());
                    return ResponseEntity.status(HttpStatus.LOCKED).body(m);
                }
            } else {
                audit.log(req, "LOGIN_FAIL", username, "口令错误");
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("ok", false, "error", "用户名或口令错误"));
        }

        // ② 登录成功：清失败计数、换新会话 ID（防会话固定）
        userDao.updateFailedCount(user.id(), 0, null);
        HttpSession session = req.getSession(true);   // 必须先生成会话，才能更换会话 ID
        req.changeSessionId();
        session.setAttribute("uid", user.id());
        session.setAttribute("uname", user.username());
        session.setAttribute("lastAccess", System.currentTimeMillis());
        session.setMaxInactiveInterval(props.getSessionTimeoutSeconds());

        boolean mustChange = props.isHardened() && isPasswordExpired(user);
        session.setAttribute("mustChange", mustChange);

        audit.log(req, "LOGIN_OK", username, mustChange ? "登录成功，口令已过期需强制修改" : "登录成功");

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("username", user.username());
        m.put("mustChangePassword", mustChange);
        m.put("sessionTimeoutSeconds", props.getSessionTimeoutSeconds());
        return ResponseEntity.ok(m);
    }

    // ---------------- 登出：旧凭证立即失效 ----------------
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        String uname = session == null ? null : (String) session.getAttribute("uname");
        if (session != null) {
            session.invalidate();   // 旧 JSESSIONID 就此失效，重放直接 401
        }
        audit.log(req, "LOGOUT", uname, "会话已注销");
        return ResponseEntity.ok(Map.of("ok", true, "message", "已退出登录"));
    }

    // ---------------- 修改口令（过期后唯一可用接口） ----------------
    @PostMapping("/password/change")
    public ResponseEntity<?> changePassword(@RequestBody Map<String, String> body, HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("uid") == null) {
            return unauthorized("未登录或会话已失效");
        }
        long uid = (Long) session.getAttribute("uid");
        String uname = (String) session.getAttribute("uname");
        UserDao.User user = userDao.findById(uid);
        if (user == null) return unauthorized("用户不存在");

        String oldPwd = body.get("oldPassword");
        String newPwd = body.get("newPassword");
        if (!PasswordHasher.verify(oldPwd == null ? "" : oldPwd, user.passwordHash())) {
            audit.log(req, "PWD_CHANGE_FAIL", uname, "原口令错误");
            return bad("原口令错误");
        }
        if (props.isHardened()) {
            List<String> errs = PasswordPolicy.check(newPwd, props.getPasswordMinLength());
            if (!errs.isEmpty()) {
                audit.log(req, "PWD_CHANGE_REJECT_WEAK", uname, String.join("；", errs));
                return bad("新口令不符合复杂度要求：" + String.join("；", errs));
            }
            if (newPwd.equals(oldPwd)) {
                return bad("新口令不得与原口令相同");
            }
        }
        userDao.updatePassword(uid, PasswordHasher.hash(newPwd));
        session.setAttribute("mustChange", false);
        audit.log(req, "PWD_CHANGE_OK", uname, "口令修改成功");
        return ResponseEntity.ok(Map.of("ok", true, "message", "口令已修改"));
    }

    // ---------------- 当前登录态 ----------------
    @org.springframework.web.bind.annotation.GetMapping("/me")
    public ResponseEntity<?> me(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("uid") == null) {
            return unauthorized("未登录或会话已失效");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("username", session.getAttribute("uname"));
        m.put("mustChangePassword", Boolean.TRUE.equals(session.getAttribute("mustChange")));
        return ResponseEntity.ok(m);
    }

    // ---------------- 内部工具 ----------------
    private boolean isPasswordExpired(UserDao.User user) {
        if (props.getPasswordMaxAgeDays() <= 0) return true;
        return user.passwordUpdatedAt().plusDays(props.getPasswordMaxAgeDays()).isBefore(LocalDateTime.now());
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    private static ResponseEntity<Map<String, Object>> bad(String msg) {
        return ResponseEntity.badRequest().body(Map.of("ok", false, "error", msg));
    }

    private static ResponseEntity<Map<String, Object>> unauthorized(String msg) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("ok", false, "error", msg));
    }
}
