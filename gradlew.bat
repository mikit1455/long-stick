#!/bin/sh
set -e
curl -sSLo /tmp/g.zip https://services.gradle.org/distributions/gradle-9.9.4-bin.zip
unzip -q -o /tmp/g.zip -d /tmp
/tmp/gradle-9.9.4/bin/gradle "$@"
