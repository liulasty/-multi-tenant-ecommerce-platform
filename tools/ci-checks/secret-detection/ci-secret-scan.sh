#!/usr/bin/env bash
# =============================================================================
# 多租户平台 — 密钥硬编码检测 CI 脚本
# 用途: 在 CI/CD 中检测提交代码是否包含硬编码的密码/密钥/Token
# 使用:
#   本地:   bash tools/ci-checks/secret-detection/ci-secret-scan.sh
#   CI:     bash tools/ci-checks/secret-detection/ci-secret-scan.sh --ci
#
# 依赖: git (内置), 无额外依赖
# 可选: detect-secrets (pip install detect-secrets) — 提供更深度检测
# =============================================================================

set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color
ERROR_COUNT=0
SCAN_MODE="staged"

# ---- 解析参数 ----
while [[ $# -gt 0 ]]; do
    case "$1" in
        --ci)
            SCAN_MODE="all"
            shift
            ;;
        --help)
            echo "Usage: $0 [--ci]"
            echo "  (no flag)   Scan staged changes only (pre-commit)"
            echo "  --ci        Scan entire repository (CI pipeline)"
            exit 0
            ;;
        *)
            echo "Unknown option: $1"
            exit 1
            ;;
    esac
done

# ---- 辅助: 带上下文的 grep -n 扫描 ----
scan_patterns() {
    local patterns_file="$1"
    local scan_target="$2"
    local found=0

    while IFS='|' read -r pattern description severity; do
        # 跳过注释和空行
        [[ "$pattern" =~ ^#.*$ ]] && continue
        [[ -z "$pattern" ]] && continue

        # 在扫描目标中搜索
        while IFS=: read -r file line content; do
            if [[ -n "$file" && -n "$line" ]]; then
                echo -e "${RED}[${severity}]${NC} ${description}"
                echo "       ${file}:${line}: ${content}"
                found=$((found + 1))
            fi
        done < <(grep -rnE "$pattern" "$scan_target" \
            --include='*.yml' --include='*.yaml' --include='*.properties' \
            --include='*.java' --include='*.xml' --include='*.env' \
            --include='*.conf' --include='*.sh' --include='*.bat' \
            --exclude-dir='.git' \
            --exclude-dir='node_modules' \
            --exclude-dir='target' \
            --exclude='*secret*scan*' \
            2>/dev/null || true)
    done < "$patterns_file"

    return $found
}

# ---- 获取扫描目标 ----
if [[ "$SCAN_MODE" == "staged" ]]; then
    # 只扫描暂存变更
    SCAN_TARGET=$(mktemp -d)
    git diff --cached --name-only --diff-filter=ACMR | \
        while IFS= read -r file; do
            if [[ -f "$file" ]]; then
                mkdir -p "$(dirname "$SCAN_TARGET/$file")"
                cp "$file" "$SCAN_TARGET/$file"
            fi
        done
    echo -e "${YELLOW}扫描模式: 暂存变更${NC}"
else
    SCAN_TARGET="."
    echo -e "${YELLOW}扫描模式: 全仓库 (CI 模式)${NC}"
fi

# ---- 执行扫描 ----
PATTERNS_FILE="$(dirname "$0")/secrets-patterns.txt"

if [[ ! -f "$PATTERNS_FILE" ]]; then
    echo -e "${RED}[FATAL] 未找到模式文件: $PATTERNS_FILE${NC}"
    exit 1
fi

echo "----------------------------------------"
echo "开始密钥硬编码检测..."
echo "----------------------------------------"

scan_patterns "$PATTERNS_FILE" "$SCAN_TARGET"
ERROR_COUNT=$?

# ---- 清理临时目录 ----
if [[ "$SCAN_MODE" == "staged" ]]; then
    rm -rf "$SCAN_TARGET"
fi

# ---- 输出结果 ----
echo "----------------------------------------"
if [[ $ERROR_COUNT -gt 0 ]]; then
    echo -e "${RED}[失败] 发现 ${ERROR_COUNT} 个潜在的硬编码密钥问题。${NC}"
    echo -e "${RED}请将敏感信息移至环境变量或配置中心，然后重新提交。${NC}"
    echo ""
    echo -e "${YELLOW}正确做法:${NC}"
    echo "  spring.datasource.password: \${DB_PASSWORD}"
    echo ""
    echo -e "${YELLOW}如需临时豁免（极少数情况），在提交信息中包含: [skip-secret-scan]${NC}"
    exit 1
else
    echo -e "${GREEN}[通过] 未检测到硬编码密钥。${NC}"
    exit 0
fi
