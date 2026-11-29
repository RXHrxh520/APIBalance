#!/usr/bin/env sh
# 生成依赖校验元数据与锁文件（只需在作者机器上跑一次，之后随仓库提交）。
#
# 产物：
#   gradle/verification-metadata.xml   每个依赖坐标 + SHA-256，构建时自动比对
#   app/gradle.lockfile                Gradle 9 单文件锁，锁定各 configuration 解析结果
#
# 说明：仓库地址仍保持阿里云优先、官方源兜底；校验元数据只校验内容，
# 不改变依赖来源。
set -eu
cd "$(dirname "$0")/.."

./gradlew --write-verification-metadata sha256 --write-locks \
  assembleDebug :app:dependencies --configuration releaseRuntimeClasspath

echo
echo "已生成："
echo "  gradle/verification-metadata.xml"
echo "  app/gradle.lockfile"
echo "请把这两个产物一起提交；之后任何依赖内容变化都会在构建时失败。"
