#!/usr/bin/env bash
# A 子任务组·身份鉴别模块 自动化验收脚本
# 用法：./scripts/selftest.sh [BASE_URL]
# 前置：服务已启动（默认 http://127.0.0.1:8080），且资产为演示参数（锁定 8-10 秒、超时 4-5 秒）
set -u
BASE="${1:-http://127.0.0.1:8080}"
JAR=$(mktemp); PASS=0; FAIL=0; N=0
UA="LabselfTest/1.0"; NOW=$(date +%s)

ck() { # ck 描述 期望码 实际码 附加输出
  N=$((N+1))
  if [ "$2" = "$3" ]; then PASS=$((PASS+1)); printf '  [PASS] %-42s HTTP %s\n' "$1" "$3"
  else FAIL=$((FAIL+1)); printf '  [FAIL] %-42s 期望 %s 实际 %s | %s\n' "$1" "$2" "$3" "$4"; fi
}
post() { curl -s -o /tmp/body.$$ -w '%{http_code}' -b "$JAR" -c "$JAR" -H 'Content-Type: application/json' -d "$2" "$BASE$1"; }
get()  { curl -s -o /tmp/body.$$ -w '%{http_code}' -b "$JAR" -c "$JAR" "$BASE$1"; }

echo "== 0. 服务存活 =="
code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/health")
ck "GET /api/health" 200 "$code" ""

echo "== 必做1 身份标识唯一性 =="
U="stu${NOW}"
code=$(post /api/register "{\"username\":\"$U\",\"password\":\"Aa123456!\"}"); ck "首次注册 $U" 201 "$code" "$(cat /tmp/body.$$)"
code=$(post /api/register "{\"username\":\"$U\",\"password\":\"Bb123456!\"}"); ck "重复用户名注册（应拒绝）" 409 "$code" "$(cat /tmp/body.$$)"

echo "== 必做2 口令复杂度 =="
for pwd in "12345678" "abc12345" "ABCD1234" "Abcd1234"; do
  code=$(post /api/register "{\"username\":\"w${NOW}${RANDOM}\",\"password\":\"$pwd\"}")
  ck "弱口令被拒 [$pwd]" 400 "$code" "$(cat /tmp/body.$$)"
done
code=$(post /api/register "{\"username\":\"u${NOW}a\",\"password\":\"Zz998877!\"}"); ck "合规口令可注册" 201 "$code" "$(cat /tmp/body.$$)"

echo "== 加分4 连续 5 次失败锁定 =="
code=$(post /api/login "{\"username\":\"$U\",\"password\":\"Aa123456!\"}"); ck "正确口令登录" 200 "$code" "$(cat /tmp/body.$$)"
for i in 1 2 3 4 5; do
  code=$(post /api/login "{\"username\":\"$U\",\"password\":\"WrongPwd9!\"}")
  printf '         第 %d 次错误口令 -> HTTP %s\n' "$i" "$code"
done
code=$(post /api/login "{\"username\":\"$U\",\"password\":\"Aa123456!\"}")
ck "锁定后正确口令也被拒" 423 "$code" "$(cat /tmp/body.$$)"
echo "         等待锁定期结束（9 秒）..."
sleep 9
code=$(post /api/login "{\"username\":\"$U\",\"password\":\"Aa123456!\"}")
ck "锁定期满自动解锁，可再登录" 200 "$code" "$(cat /tmp/body.$$)"

echo "== 选做5 旧凭证重放 / 会话超时 =="
code=$(get /api/me); ck "登录态有效 /api/me" 200 "$code" "$(cat /tmp/body.$$)"
cp "$JAR" /tmp/old_cookie.$$
code=$(post /api/logout '{}'); ck "退出登录" 200 "$code" "$(cat /tmp/body.$$)"
code=$(curl -s -o /tmp/body.$$ -w '%{http_code}' -b /tmp/old_cookie.$$ "$BASE/api/me")
ck "登出后用旧凭证重放（应 401）" 401 "$code" "$(cat /tmp/body.$$)"
code=$(curl -s -o /tmp/body.$$ -w '%{http_code}' -b /tmp/old_cookie.$$ -H 'Content-Type: application/json' -d '{"content":"replay"}' "$BASE/api/messages")
ck "登出后旧凭证发留言（应 401）" 401 "$code" "$(cat /tmp/body.$$)"

rm -f "$JAR"; JAR=$(mktemp)
code=$(post /api/login "{\"username\":\"$U\",\"password\":\"Aa123456!\"}"); ck "重新登录" 200 "$code" "$(cat /tmp/body.$$)"
echo "         静置 5 秒模拟无操作（超时阈值 4 秒）..."
sleep 5
code=$(get /api/messages)
ck "无操作超时后请求（应 401）" 401 "$code" "$(cat /tmp/body.$$)"

echo
echo "== 结果：$PASS 通过 / $FAIL 失败 / 共 $N 项 =="
rm -f /tmp/body.$$ /tmp/old_cookie.$$ "$JAR"
[ "$FAIL" -eq 0 ] || exit 1
