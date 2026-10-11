#!/usr/bin/env bash
# 压测结果分析：统计指定 sampler 的成功/失败数与耗时分布
# 用法：bash analyze.sh result.jtl [sampler名称，默认"4-秒杀"]
set -e
JTL=${1:?用法: bash analyze.sh result.jtl [sampler名称]}
LABEL=${2:-4-秒杀}

awk -F, -v label="$LABEL" '
NR>1 && $3==label {
  n++
  sum+=$2
  if ($4==200 || $4==201) ok++; else { fail++; if (fail<=5) print "  失败样本: code="$4" msg="$5 }
  if ($2>max) max=$2
  if (min==0 || $2<min) min=$2
  # 耗时分布
  if ($2<50) d50++; else if ($2<100) d100++; else if ($2<500) d500++; else if ($2<1000) d1000++; else dmore++
}
END {
  if (n==0) { print "未找到 sampler: " label; exit 1 }
  printf "===== %s =====\n", label
  printf "样本数: %d\n", n
  printf "成功: %d (%.1f%%)\n", ok, ok*100/n
  printf "失败: %d (%.1f%%)\n", fail, fail*100/n
  printf "耗时: 平均 %.0f ms | 最小 %d ms | 最大 %d ms\n", sum/n, min, max
  printf "分布: <50ms:%d  <100ms:%d  <500ms:%d  <1000ms:%d  >=1000ms:%d\n", d50, d100, d500, d1000, dmore
}' "$JTL"
