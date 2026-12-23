param(
    [string]$Destination = $env:QSTASH_DELETION_WEBHOOK_URL,
    [string]$QStashUrl = $(if ($env:QSTASH_URL) { $env:QSTASH_URL } else { 'https://qstash.upstash.io' })
)

$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($env:QSTASH_TOKEN)) {
    throw 'Set QSTASH_TOKEN in the environment for the selected QStash region.'
}
if ([string]::IsNullOrWhiteSpace($Destination)) {
    throw 'Set QSTASH_DELETION_WEBHOOK_URL to the deployed deletion webhook URL.'
}
$destinationUri = [uri]$Destination
if ($destinationUri.Scheme -ne 'https' -or $destinationUri.AbsolutePath -ne '/internal/users/deletions/process' -or
    $destinationUri.Query -or $destinationUri.Fragment -or $destinationUri.UserInfo) {
    throw 'Use the exact public HTTPS deletion webhook URL without query parameters or credentials.'
}
$qstashUri = [uri]$QStashUrl
$validOrigins = @('https://qstash.upstash.io', 'https://qstash-eu-central-1.upstash.io', 'https://qstash-us-east-1.upstash.io')
if ($qstashUri.AbsoluteUri.TrimEnd('/') -notin $validOrigins) {
    throw 'Use an official QStash regional API URL.'
}
$headers = @{
    Authorization = "Bearer $env:QSTASH_TOKEN"
    'Upstash-Cron' = '0 * * * *'
    'Upstash-Schedule-Id' = 'simubank-user-deletion-hourly'
    'Upstash-Method' = 'POST'
    'Upstash-Timeout' = '120s'
    'Upstash-Retries' = '3'
}
$result = Invoke-RestMethod -Method Post -Uri "$($QStashUrl.TrimEnd('/'))/v2/schedules/$Destination" `
    -Headers $headers -ContentType 'application/json' -Body '{"batchSize":500}'
if ($result.scheduleId -ne 'simubank-user-deletion-hourly') {
    throw 'QStash did not confirm the expected schedule ID.'
}
Write-Output "Configured hourly schedule: $($result.scheduleId)"
