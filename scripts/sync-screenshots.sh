#!/usr/bin/env bash
#
# 按当前版本号重新生成 README 用的界面截图。
#
# 做了什么:
#   1. 用 Paparazzi 在 JVM 上渲染真实布局,产出截图
#      (不��要 emulator,不需要真机)
#   2. 读 app/build.gradle 里的 versionName,建 images/v<版本>/ 目录
#   3. 把截图复制进去,文件名带序号和说明
#
# 跑法:  ./scripts/sync-screenshots.sh
#
# 注意:文件名里的中文说明和顺序要跟 README 里的引用对得上,
#      改了顺序就同步改 README。

set -euo pipefail

cd "$(dirname "$0")/.."

echo "==> 生成界面截图 (Paparazzi)"
./gradlew :app:recordPaparazziDebug --no-daemon --console=plain

VERSION=$(grep -oP 'versionName\s*=\s*"\K[^"]+' app/build.gradle)
CODE=$(grep -oP 'versionCode\s*=\s*\K[0-9]+' app/build.gradle)
DEST="images/v${VERSION}"
SNAP="app/src/test/snapshots/images"

echo "==> 当前版本 ${VERSION} (versionCode ${CODE}) -> ${DEST}"
rm -rf "$DEST"
mkdir -p "$DEST"

copy() {
    local src="$SNAP/app.violintuner_MainScreenTest_$1.png"
    if [[ ! -f "$src" ]]; then
        echo "缺少截图: $src" >&2
        exit 1
    fi
    cp "$src" "$DEST/$2"
    echo "    $2"
}

copy auto_inTune   "01-自动挡-调准.png"
copy manual_low    "02-手动挡-偏低.png"
copy practice_screen "03-音准练习-一把位.png"
copy practice_third_position "04-音准练习-三把位.png"

echo "==> 完成:${DEST}"
ls -la "$DEST"
