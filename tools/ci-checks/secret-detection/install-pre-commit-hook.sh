#!/usr/bin/env bash
# =============================================================================
# pre-commit hook 安装脚本
# 安装密钥硬编码检测到 .git/hooks/pre-commit
# 运行: bash tools/ci-checks/secret-detection/install-pre-commit-hook.sh
# =============================================================================

set -euo pipefail

HOOKS_DIR="$(git rev-parse --git-dir)/hooks"
HOOK_FILE="$HOOKS_DIR/pre-commit"
SCAN_SCRIPT="tools/ci-checks/secret-detection/ci-secret-scan.sh"

cat > "$HOOK_FILE" << 'HOOK'
#!/usr/bin/env bash
# =============================================================================
# pre-commit hook — 密钥硬编码检测
# 自动由 install-pre-commit-hook.sh 生成
# =============================================================================

set -euo pipefail

RED='\033[0;31m'
NC='\033[0m'

# 允许跳过检测: git commit --no-verify 或提交信息包含 [skip-secret-scan]
if echo "$@" | grep -q "skip-secret-scan"; then
    exit 0
fi

# 执行密钥扫描（仅暂存文件）
SCRIPT="tools/ci-checks/secret-detection/ci-secret-scan.sh"
if [[ -f "$SCRIPT" ]]; then
    bash "$SCRIPT" || {
        echo -e "${RED}[SECURITY] 提交被阻拦: 检测到可能的硬编码密钥${NC}"
        echo -e "${RED}运行 bash $SCRIPT 查看详情${NC}"
        echo -e "${RED}如需跳过(不推荐): git commit --no-verify 或在提交信息加入 [skip-secret-scan]${NC}"
        exit 1
    }
fi
HOOK

chmod +x "$HOOK_FILE"
echo "✅ pre-commit hook 已安装: $HOOK_FILE"
echo "   提交时将自动检测暂存文件中的硬编码密钥"
echo "   如需跳过: git commit --no-verify"

# ---- 检测其他推荐工具 ----
if command -v detect-secrets &>/dev/null; then
    echo "✅ 检测到 detect-secrets, 可运行以下命令扫描全仓库:"
    echo "   detect-secrets scan > .secrets.baseline"
else
    echo "ℹ️  建议安装 detect-secrets 获得更深度检测:"
    echo "   pip install detect-secrets"
fi
