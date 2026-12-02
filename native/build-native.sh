#!/bin/sh
set -eu
mkdir -p /build/out
cd /build/out
jar -xf ../app.jar
mkdir -p BOOT-INF/classes/META-INF/native-image
cp -R META-INF/native-image/. BOOT-INF/classes/META-INF/native-image/
CP=BOOT-INF/classes
for j in BOOT-INF/lib/*.jar; do CP="$CP:$j"; done
# Excluir somente o SPI Byte Buddy indevidamente coletado pelo agente.
native-image -J-Xmx5g --parallelism=4 --no-fallback -march=compatibility \
  -H:ConfigurationFileDirectories=/metadata \
  '-H:ExcludeResources=META-INF/services/org\.hibernate\.bytecode\.spi\.BytecodeProvider' \
  -cp "$CP" -o alquimista com.barbearia.agendamentos.AgendamentosApplication
test -s alquimista
