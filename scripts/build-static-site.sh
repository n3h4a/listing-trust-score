#!/usr/bin/env bash
# Builds the static GitHub Pages demo into target/site: the demo page, the trained model and the
# market data, then checks the browser engine against the Java price model.
set -euo pipefail
cd "$(dirname "$0")/.."

./mvnw -B -q -DskipTests package
./mvnw -B -q dependency:build-classpath -Dmdep.outputFile=target/classpath.txt

rm -rf target/site
mkdir -p target/site
cp -r src/main/resources/static/. target/site/
echo 'window.TRUST_STATIC = true;' > target/site/config.js
java -cp "target/classes:$(cat target/classpath.txt)" com.n3h4a.trustscore.site.StaticDemoExporter target/site/data
node scripts/check-static-parity.mjs target/site
