# A 子任务组 · 身份鉴别模块（登录/注册安全加固）

对应实验：安全加固与攻防实验 · 身份鉴别与入侵防范（GB/T 28448-2019 等保测评视角）
技术栈：Spring Boot 3.3.2 + JDK 17 + H2 文件库 + 原生前端页面（无前端构建步骤）
启动即用，不依赖 MySQL / Redis / 任何外部服务。

## 一、快速启动（Windows）

1. 双击 `start.bat`（正常策略：锁 10 分钟、超时 15 分钟）
2. 浏览器打开 <http://127.0.0.1:8080>
3. 对方来测时把 `127.0.0.1` 换成你的局域网 IP（见文末「互测前必做」）

命令行方式：

```bat
java -jar target\security-lab-a.jar
```

演示参数（把 10 分钟压成 10 秒，方便对方在 40 分钟课堂内验证）：

```bat
start-demo.bat
:: 等价于 java -jar target\security-lab-a.jar --app.security.lock-seconds=10 --app.security.session-timeout-seconds=30
```

强制改密演示：

```bat
start-forced-change.bat
:: 等价于 --app.security.password-max-age-days=0，登录后除改密外全 403
```

## 二、评分项 → 实现位置（教师抽测改代码时照这张表找）

| 档位 | 测试项 | 实现位置 | 关键代码 |
|---|---|---|---|
| 前提 | 模块可运行 | 整个工程 | `start.bat`，端口 8080，`/api/health` 返回策略参数 |
| 必做1 | 注册重复用户名被拒 | `AuthApi.register()` + `schema.sql` | 业务层 `findByUsername` 友好提示 + 数据库 `CONSTRAINT uk_users_username UNIQUE` 兜底（捕获 `DuplicateKeyException`） |
| 必做2 | 口令复杂度 | `util/PasswordPolicy.java` | 长度 ≥8 且大写/小写/数字/特殊符号四类齐全 + 常见弱口令黑名单 |
| 必做3 | 90 天强制改密 | `AuthApi.isPasswordExpired()` + `AuthFilter` | 超过有效期登录打 `mustChangePassword` 标记，过滤器只放行 `/api/password/change` 与 `/api/logout`，其余 403 |
| 加分4 | 连续 5 次失败锁定 10 分钟 | `AuthApi.login()` + `users.locked_until` | `failed_count` / `locked_until` **落在数据库**，服务重启不丢（H2 文件库） |
| 选做5 | 会话超时 + 旧凭证重放 401 | `AuthFilter` + `AuthApi.logout()` | 空闲超时按秒判定后 `session.invalidate()`；退出即注销，旧 JSESSIONID 再用返回 401；登录时 `changeSessionId()` 防会话固定 |

## 三、互测时给对方看的验证命令（curl，任选系统执行）

```bash
# 0. 存活与当前策略
curl http://<IP>:8080/api/health

# 必做1 重名注册 → 期望 409
curl -i -H "Content-Type: application/json" -d '{"username":"test01","password":"Aa123456!"}' http://<IP>:8080/api/register
curl -i -H "Content-Type: application/json" -d '{"username":"test01","password":"Bb123456!"}' http://<IP>:8080/api/register

# 必做2 弱口令 → 期望 400
curl -i -H "Content-Type: application/json" -d '{"username":"test02","password":"12345678"}' http://<IP>:8080/api/register

# 加分4 连打 5 次错口令 → 第 5 次 423；锁定期间正确口令也 423
for i in 1 2 3 4 5; do curl -s -o /dev/null -w "$i:%{http_code}\n" \
  -H "Content-Type: application/json" \
  -d '{"username":"test01","password":"Wrong9!Xx"}' http://<IP>:8080/api/login; done

# 选做5 旧凭证重放 → 期望 401
curl -c ck.txt -H "Content-Type: application/json" -d '{"username":"test01","password":"Aa123456!"}' http://<IP>:8080/api/login
curl -X POST -b ck.txt http://<IP>:8080/api/logout
curl -i -b ck.txt http://<IP>:8080/api/me        # 401
```

## 四、自动化验收脚本

Linux / WSL / Git-Bash 环境：

```bash
java -jar target/security-lab-a.jar --app.security.lock-seconds=8 --app.security.session-timeout-seconds=4 &
bash scripts/selftest.sh http://127.0.0.1:8080
```

最近一次实测：**17 项全部 PASS**（含 90 天强制改密与"重启后锁状态不丢"另行验证，见 `scripts/实测记录.md`）。

## 五、互测前必做（10 秒，不做会被测穿环境而不是代码）

1. 查本机局域网 IP：`ipconfig`（找 192.168.x.x 的 IPv4）
2. 关闭或放行 Windows 防火墙对 8080 的入站：
   ```
   netsh advfirewall firewall add rule name="lab8080" dir=in action=allow protocol=TCP localport=8080
   ```
3. 让对方 `ping <你的IP>` 再访问 `http://<你的IP>:8080`

> 注意：如果你在本机 WSL 里跑（`java -jar` 在 WSL 中），对方的 Windows 机器默认**访问不到**，
> 必须用 Windows 侧的 `start.bat` 启动，或在 Windows 上做端口转发。

## 六、数据库与留痕

- 数据文件：`./data/labdb.mv.db`（与 jar 同目录，删掉即清空重来）
- 审计表 `audit_log`：注册、登录成功/失败、锁定、改密、登出，均记 IP
- 登录后访问 `GET /api/audit` 可看最近 100 条留痕

## 七、目录结构

```
A模块_身份鉴别/
├─ start.bat / start-demo.bat / start-forced-change.bat   启动脚本
├─ pom.xml
├─ scripts/selftest.sh            自动化验收（17 项）
├─ scripts/实测记录.md            实测输出存档
└─ src/main/java/com/lab/sec/
   ├─ App.java
   ├─ util/{SecurityProps,PasswordPolicy,PasswordHasher,Audit}.java
   ├─ dao/{UserDao,MessageDao}.java
   └─ web/{AuthApi,MessageApi,AuthFilter,HealthApi,AuditApi}.java
```
