param(
    [string]$Destination = $env:QSTASH_SCHEDULED_PAYMENTS_WEBHOOK_URL,
    [string]$QStashUrl = $(if ($env:QSTASH_URL) { $env:QSTASH_URL } else { 'https://qstash.upstash.io' })
)

$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($env:QSTASH_TOKEN)) {
    throw 'Set QSTASH_TOKEN in the environment for the selected QStash region.'
}
if ([string]::IsNullOrWhiteSpace($Destination)) {
    throw 'Set QSTASH_SCHEDULED_PAYMENTS_WEBHOOK_URL to the deployed scheduled payment webhook URL.'
}
$destinationUri = [uri]$Destination
if ($destinationUri.Scheme -ne 'https' -or $destinationUri.AbsolutePath -ne '/internal/accounts/scheduled-payments/process' -or
    $destinationUri.Query -or $destinationUri.Fragment -or $destinationUri.UserInfo) {
    throw 'Use the exact public HTTPS scheduled payment webhook URL without query parameters or credentials.'
}
$qstashUri = [uri]$QStashUrl
$validOrigins = @('https://qstash.upstash.io', 'https://qstash-eu-central-1.upstash.io', 'https://qstash-us-east-1.upstash.io')
if ($qstashUri.AbsoluteUri.TrimEnd('/') -notin $validOrigins) {
    throw 'Use an official QStash regional API URL.'
}
$headers = @{
    Authorization = "Bearer $env:QSTASH_TOKEN"
    'Upstash-Cron' = $(if ($env:QSTASH_SCHEDULED_PAYMENTS_CRON) { $env:QSTASH_SCHEDULED_PAYMENTS_CRON } else { '*/2 * * * *' })
    'Upstash-Schedule-Id' = 'simubank-scheduled-payments'
    'Upstash-Method' = 'POST'
    'Upstash-Timeout' = '120s'
    'Upstash-Retries' = '3'
}
$result = Invoke-RestMethod -Method Post -Uri "$($QStashUrl.TrimEnd('/'))/v2/schedules/$Destination" `
    -Headers $headers -ContentType 'application/json' -Body '{}'
if ($result.scheduleId -ne 'simubank-scheduled-payments') {
    throw 'QStash did not confirm the expected schedule ID.'
}
Write-Output "Configured payment schedule: $($result.scheduleId)"
