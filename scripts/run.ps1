[CmdletBinding()]
param(
    [switch]$NewRelic,
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$ApplicationArguments
)

$ErrorActionPreference = 'Stop'
$repositoryRoot = Split-Path -Parent $PSScriptRoot
$applicationJar = Join-Path $repositoryRoot 'application/target/simubank-application-0.0.1-SNAPSHOT.jar'
$agentJar = Join-Path $repositoryRoot 'application/target/newrelic/newrelic.jar'
$agentConfig = Join-Path $repositoryRoot 'application/target/newrelic/newrelic.yml'

if (-not (Test-Path -LiteralPath $applicationJar)) {
    throw 'Build the application first: ./mvnw.cmd -pl application -am package -DskipTests'
}

$jvmArguments = @()
if ($NewRelic) {
    if ([string]::IsNullOrWhiteSpace($env:NEW_RELIC_LICENSE_KEY)) {
        throw 'Set NEW_RELIC_LICENSE_KEY in the runtime environment. Do not pass it as an argument.'
    }
    if (-not (Test-Path -LiteralPath $agentJar) -or -not (Test-Path -LiteralPath $agentConfig)) {
        throw 'Build the agent first: ./mvnw.cmd -Pnewrelic -pl application -am package -DskipTests'
    }
    $jvmArguments += "-javaagent:$agentJar"
    $jvmArguments += "-Dnewrelic.config.file=$agentConfig"
}

$javaExecutable = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { 'java' }
& $javaExecutable @jvmArguments -jar $applicationJar @ApplicationArguments
exit $LASTEXITCODE
