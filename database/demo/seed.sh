#!/bin/sh
set -eu
cd "$(dirname "$0")"
cp=.
for jar in ../../backend/.tools/repository/com/h2database/h2/*/h2-*.jar \
           ../../backend/.tools/repository/com/mysql/mysql-connector-j/*/mysql-connector-j-*.jar \
           "$HOME"/.m2/repository/com/h2database/h2/*/h2-*.jar \
           "$HOME"/.m2/repository/com/mysql/mysql-connector-j/*/mysql-connector-j-*.jar; do
  if [ -f "$jar" ]; then cp="$cp:$jar"; fi
done
src=../../backend/src/main
out=$(mktemp -d)
trap 'rm -f "$out"/cn/actiful/*.class; rmdir "$out"/cn/actiful "$out"/cn "$out"' EXIT
javac -encoding UTF-8 -d "$out" "$src/java/cn/actiful/Seed.java" "$src/java/cn/actiful/DemoData.java"
java -Duser.timezone=Asia/Shanghai -cp "$out:$src/resources:$cp" cn.actiful.Seed "$@"
