#!/bin/sh
set -e

CONFIG_DIR_NAME=$(find /home/config -mindepth 1 -maxdepth 1 -type d -printf '%f\n' | head -n 1)
if [ -z "$CONFIG_DIR_NAME" ]; then
  echo "❌ No config directory found: mount it to /home/config/<your-directory>"
  exit 1
fi

echo "📁 Copying config files from /home/config to /home/wiremock..."
cp -r /home/config/. /home/wiremock/

CONFIG_SUBDIR="/home/wiremock/$CONFIG_DIR_NAME"
echo "⚙️ Using config subdir: $CONFIG_SUBDIR"

echo "📦 Moving mappings and __files to /home/wiremock..."
cp -r "$CONFIG_SUBDIR/mappings" /home/wiremock/
cp -r "$CONFIG_SUBDIR/__files" /home/wiremock/

echo "🛠️ Building extensions using wiremock-docker-easy-extensions..."
JAVA_HOME=/opt/jdk /opt/jdk/bin/java -jar wiremock-docker-easy-extensions.jar build "$CONFIG_SUBDIR/wdee-config.yaml"

echo "📦 Copying bundled extensions to /var/wiremock/extensions/"
cp build/extensions/wiremock-extensions-bundled.jar /var/wiremock/extensions/

echo "🚀 Starting WireMock..."
exec /docker-entrypoint.sh "$@"
