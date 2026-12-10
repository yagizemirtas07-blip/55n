#!/usr/bin/env bash
# gradle.properties icindeki Fabric Loader, Yarn ve Fabric API surumlerini
# maven.fabricmc.net'ten bulup Minecraft surumune uygun en yenisiyle degistirir.
set -euo pipefail
cd "$(dirname "$0")/.."

MC=$(grep '^minecraft_version=' gradle.properties | cut -d= -f2)
MCRE=${MC//./\\.}
M=https://maven.fabricmc.net

FAPI=$(curl -fsSL "$M/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml" \
  | grep -oP "(?<=<version>)[^<]*\+${MCRE}(?=</version>)" | sort -V | tail -1)
YARN=$(curl -fsSL "$M/net/fabricmc/yarn/maven-metadata.xml" \
  | grep -oP "(?<=<version>)${MCRE}\+build\.[0-9]+(?=</version>)" | sort -V | tail -1)
LOADER=$(curl -fsSL "$M/net/fabricmc/fabric-loader/maven-metadata.xml" \
  | grep -oP '(?<=<release>)[^<]*(?=</release>)')

if [ -z "$FAPI" ] || [ -z "$YARN" ] || [ -z "$LOADER" ]; then
  echo "Surum bulunamadi (fabric_api='$FAPI' yarn='$YARN' loader='$LOADER')" >&2
  exit 1
fi

sed -i "s|^fabric_version=.*|fabric_version=$FAPI|" gradle.properties
sed -i "s|^yarn_mappings=.*|yarn_mappings=$YARN|" gradle.properties
sed -i "s|^loader_version=.*|loader_version=$LOADER|" gradle.properties

echo "Fabric API : $FAPI"
echo "Yarn       : $YARN"
echo "Loader     : $LOADER"
