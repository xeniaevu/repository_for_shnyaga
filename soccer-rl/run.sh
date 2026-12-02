#!/bin/sh
# Сборка и запуск без Maven (нужна JDK 17+). Параметры передаются программе, например:
#   ./run.sh --only 2
#   ./run.sh --train4 10000000 --seed 7
cd "$(dirname "$0")"
rm -rf out
javac -encoding UTF-8 -d out $(find src/main/java -name '*.java') || exit 1
java -Xmx1g -cp out soccer.Main "$@"
