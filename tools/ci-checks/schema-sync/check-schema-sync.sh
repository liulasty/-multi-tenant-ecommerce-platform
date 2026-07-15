#!/usr/bin/env bash
# =============================================================================
# Schema同步检查脚本
# 用途: 对比各服务 schema.sql 与 tenant-template-schema.sql 中同名表
#       的列定义是否一致，防止 DDL 变更后未同步
# 用法: bash tools/ci-checks/schema-sync/check-schema-sync.sh
# =============================================================================

set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'
ERRORS=0

ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
TEMPLATE="$ROOT/tenant-admin-service/src/main/resources/sql/tenant-template-schema.sql"
DOCS_TEMPLATE="$ROOT/docs/database/tenant-template-schema.sql"

echo "============================================"
echo " Schema 同步检查"
echo "============================================"

# ---- 1. 检查权威模板的 docs 副本是否一致 ----
echo ""
echo "[1/3] 检查 tenant-template-schema.sql (源码 vs docs)..."
if diff -q "$TEMPLATE" "$DOCS_TEMPLATE" >/dev/null 2>&1; then
    echo -e "${GREEN}  ✅ 一致${NC}"
else
    echo -e "${RED}  ❌ 不一致!${NC}"
    diff "$TEMPLATE" "$DOCS_TEMPLATE" | head -30
    ERRORS=$((ERRORS + 1))
fi

# ---- 2. 提取模板中所有 CREATE TABLE 的表名列 ----
# 从模板中提取: 表名 → 列名集合
extract_columns() {
    local file="$1"
    local table="$2"
    # 提取指定 CREATE TABLE 中 NOT NULL / DEFAULT 之前的列名
    awk -v tbl="$table" '
        /^CREATE TABLE IF NOT EXISTS `'"$table"'`/ {found=1; next}
        found && /^\) ENGINE/ {found=0; next}
        found && /^\s*`[a-z_]+`/ {
            match($0, /`([a-z_]+)`/, a)
            if (a[1] != "") print a[1]
        }
    ' "$file" | sort
}

# 定义需要检查的同名表
TABLES_TO_CHECK=("user" "product" "category" "inventory" "orders" "order_item" "cart_item")
SCHEMA_FILES=(
    "user-service/src/main/resources/sql/schema.sql"
    "product-service/src/main/resources/sql/schema.sql"
    "cart-service/src/main/resources/sql/schema.sql"
    "order-service/src/main/resources/sql/schema.sql"
)

echo ""
echo "[2/3] 检查各服务 schema.sql 与模板的列一致性..."

for schema_rel in "${SCHEMA_FILES[@]}"; do
    schema_file="$ROOT/$schema_rel"
    if [ ! -f "$schema_file" ]; then
        echo -e "${YELLOW}  ⚠ 文件不存在: $schema_rel${NC}"
        continue
    fi

    echo -e "\n  $schema_rel:"

    has_diff=0
    for table in "${TABLES_TO_CHECK[@]}"; do
        template_cols=$(extract_columns "$TEMPLATE" "$table")
        schema_cols=$(extract_columns "$schema_file" "$table")

        if [ -z "$template_cols" ] && [ -z "$schema_cols" ]; then
            continue  # 两个文件都没有这个表
        fi

        if [ -z "$schema_cols" ]; then
            continue  # schema 文件中没有这个表，跳过
        fi

        # 比较列集合
        diff_cols=$(diff <(echo "$template_cols") <(echo "$schema_cols") 2>/dev/null || true)
        if [ -n "$diff_cols" ]; then
            echo -e "    ${YELLOW}⚠ 表 \`$table\` 列定义不一致:${NC}"
            echo "$diff_cols" | sed 's/^/      /'
            has_diff=1
        fi
    done

    if [ "$has_diff" -eq 0 ]; then
        echo -e "    ${GREEN}✅ 一致${NC}"
    else
        ERRORS=$((ERRORS + 1))
    fi
done

# ---- 3. 检查 seed.sql 中 user 表的列 ----
echo ""
echo "[3/3] 检查 seed.sql 中 user 表..."
SEED_FILE="$ROOT/docs/database/seed.sql"
if [ -f "$SEED_FILE" ]; then
    template_user_cols=$(extract_columns "$TEMPLATE" "user")
    # seed.sql 中有两个 user 表定义，awk 会都提取到
    seed_user_cols=$(extract_columns "$SEED_FILE" "user" | sort -u)

    if [ -n "$seed_user_cols" ]; then
        diff_cols=$(diff <(echo "$template_user_cols") <(echo "$seed_user_cols") 2>/dev/null || true)
        if [ -n "$diff_cols" ]; then
            echo -e "  ${YELLOW}⚠ seed.sql 的 \`user\` 表与模板不一致:${NC}"
            echo "$diff_cols" | sed 's/^/    /'
            ERRORS=$((ERRORS + 1))
        else
            echo -e "  ${GREEN}✅ user 表列定义一致${NC}"
        fi
    fi
fi

# ---- 结果 ----
echo ""
echo "============================================"
if [ "$ERRORS" -eq 0 ]; then
    echo -e "${GREEN} 全部通过 — 所有 schema 文件同步一致${NC}"
    exit 0
else
    echo -e "${RED} 发现 $ERRORS 个不一致 — 请检查以上输出${NC}"
    exit 1
fi
