#!/bin/sh
set -eu

repository_root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
application_jar="$repository_root/application/target/simubank-application-0.0.1-SNAPSHOT.jar"
agent_jar="$repository_root/application/target/newrelic/newrelic.jar"
agent_config="$repository_root/application/target/newrelic/newrelic.yml"
java_executable=java
if [ -n "${JAVA_HOME:-}" ]; then java_executable="$JAVA_HOME/bin/java"; fi

if [ ! -f "$application_jar" ]; then
    echo 'Build the application first: ./mvnw -pl application -am package -DskipTests' >&2
    exit 1
fi

if [ "${1:-}" = '--newrelic' ]; then
    shift
    if [ -z "${NEW_RELIC_LICENSE_KEY:-}" ]; then
        echo 'Set NEW_RELIC_LICENSE_KEY in the runtime environment. Do not pass it as an argument.' >&2
        exit 1
    fi
    if [ ! -f "$agent_jar" ] || [ ! -f "$agent_config" ]; then
        echo 'Build the agent first: ./mvnw -Pnewrelic -pl application -am package -DskipTests' >&2
        exit 1
    fi
    exec "$java_executable" "-javaagent:$agent_jar" "-Dnewrelic.config.file=$agent_config" -jar "$application_jar" "$@"
fi

exec "$java_executable" -jar "$application_jar" "$@"
