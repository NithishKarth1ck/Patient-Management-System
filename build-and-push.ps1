
param(
    [string]$ProjectId = "pms-deployment-2026",
    [string]$Region = "asia-south1",
    [string]$Repository = "pms-services",
    [switch]$Deploy,
    [switch]$RenderOnly
)

$ErrorActionPreference = "Stop"

function Invoke-Checked {
    param(
        [string]$Command,
        [string[]]$Arguments
    )

    & $Command @Arguments

    if ($LASTEXITCODE -ne 0) {
        throw "$Command failed with exit code $LASTEXITCODE"
    }
}

# 1. Confirm project directory
if (-not (Test-Path "./cloud-run-service.yaml")) {
    throw "Run this script from the project root."
}

if (-not (Test-Path "./deployment.env")) {
    throw "deployment.env not found in the project root."
}

# 2. Load local deployment configuration
$Config = @{}

Get-Content "./deployment.env" | ForEach-Object {
    $Line = $_.Trim()

    if ($Line -and -not $Line.StartsWith("#")) {
        $Parts = $Line -split "=", 2

        if ($Parts.Count -eq 2) {
            $Config[$Parts[0].Trim()] = $Parts[1].Trim()
        }
    }
}

# 3. Validate required configuration
$Required = @(
    "NEON_JDBC_URL",
    "AUTH_DB_USERNAME",
    "AUTH_DB_PASSWORD",
    "PATIENT_DB_USERNAME",
    "PATIENT_DB_PASSWORD",
    "JWT_SECRET"
)

foreach ($Key in $Required) {
    if (-not $Config.ContainsKey($Key) -or
        [string]::IsNullOrWhiteSpace($Config[$Key])) {
        throw "Missing required configuration: $Key"
    }
}

if (-not $Config["NEON_JDBC_URL"].StartsWith("jdbc:postgresql://") -or
    $Config["NEON_JDBC_URL"] -notmatch "sslmode=require") {
    throw "NEON_JDBC_URL must be a PostgreSQL JDBC URL with sslmode=require."
}

# reCAPTCHA is optional
if (-not $Config.ContainsKey("RECAPTCHA_SECRET_KEY")) {
    $Config["RECAPTCHA_SECRET_KEY"] = ""
}
# Notification configuration
# Keep optional so deployment still works if a provider is not configured.
foreach ($Key in @(
    "MAIL_USERNAME",
    "MAIL_PASSWORD",
    "FAST2SMS_API_KEY"
)) {
    if (-not $Config.ContainsKey($Key)) {
        $Config[$Key] = ""
    }
}

# 4. Determine image tag
$Tag = (git rev-parse --short HEAD).Trim()

if ($LASTEXITCODE -ne 0 -or -not $Tag) {
    throw "Unable to determine Git commit. Run this script inside the project repository."
}

$Registry = "$Region-docker.pkg.dev/$ProjectId/$Repository"

Write-Host ""
Write-Host "Project: $ProjectId"
Write-Host "Region: $Region"
Write-Host "Image tag: $Tag"

# 5. Render deployment YAML locally
$Rendered = Get-Content "./cloud-run-service.yaml" -Raw

$Rendered = $Rendered.Replace("PROJECT_ID", $ProjectId)
$Rendered = $Rendered.Replace("IMAGE_TAG", $Tag)

# JSON-encoded strings are also valid quoted YAML scalars.
# This safely escapes special characters in credentials.
$Replacements = @{
    '"__NEON_JDBC_URL__"' = (ConvertTo-Json -InputObject $Config["NEON_JDBC_URL"] -Compress)
    '"__AUTH_DB_USERNAME__"' = (ConvertTo-Json -InputObject $Config["AUTH_DB_USERNAME"] -Compress)
    '"__AUTH_DB_PASSWORD__"' = (ConvertTo-Json -InputObject $Config["AUTH_DB_PASSWORD"] -Compress)
    '"__PATIENT_DB_USERNAME__"' = (ConvertTo-Json -InputObject $Config["PATIENT_DB_USERNAME"] -Compress)
    '"__PATIENT_DB_PASSWORD__"' = (ConvertTo-Json -InputObject $Config["PATIENT_DB_PASSWORD"] -Compress)
    '"__JWT_SECRET__"' = (ConvertTo-Json -InputObject $Config["JWT_SECRET"] -Compress)
    '"__RECAPTCHA_SECRET_KEY__"' = (ConvertTo-Json -InputObject $Config["RECAPTCHA_SECRET_KEY"] -Compress)
    '"__MAIL_USERNAME__"' = (ConvertTo-Json -InputObject $Config["MAIL_USERNAME"] -Compress)
    '"__MAIL_PASSWORD__"' = (ConvertTo-Json -InputObject $Config["MAIL_PASSWORD"] -Compress)
    '"__FAST2SMS_API_KEY__"' = (ConvertTo-Json -InputObject $Config["FAST2SMS_API_KEY"] -Compress)
}

foreach ($Placeholder in $Replacements.Keys) {
    $Rendered = $Rendered.Replace(
        $Placeholder,
        $Replacements[$Placeholder]
    )
}

# 6. Check for unresolved placeholders
if ($Rendered -match "__[A-Z0-9_]+__") {
    throw "Unresolved placeholders remain in deployment YAML."
}

# 7. Write rendered YAML as UTF-8 without BOM
$OutputFile = Join-Path (Get-Location) "cloud-run-service.rendered.yaml"

$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)

[System.IO.File]::WriteAllText(
    $OutputFile,
    $Rendered,
    $Utf8NoBom
)

if (-not (Test-Path -LiteralPath $OutputFile)) {
    throw "Rendered YAML was not created at: $OutputFile"
}

$OutputInfo = Get-Item -LiteralPath $OutputFile

if ($OutputInfo.Length -eq 0) {
    throw "Rendered YAML was created but is empty."
}

Write-Host ""
Write-Host "Deployment configuration generated successfully."
Write-Host "Output file: $($OutputInfo.FullName)"
Write-Host "File size: $($OutputInfo.Length) bytes"

# 8. Render-only mode: stop before Docker operations
if ($RenderOnly) {
    Write-Host "Render-only mode: no images built, pushed, or deployed."
    return
}

# 9. Configure Docker authentication
Write-Host ""
Write-Host "Configuring Docker authentication..."

Invoke-Checked "gcloud" @(
    "auth", "configure-docker",
    "$Region-docker.pkg.dev", "--quiet"
)

# 10. Build and push images
$Images = @(
    @{ Name = "api-gateway"; Context = "./api-gateway" },
    @{ Name = "auth-service"; Context = "./auth-service" },
    @{ Name = "patient-service"; Context = "./patient-service" }
)

foreach ($Item in $Images) {
    $Image = "$Registry/$($Item.Name):$Tag"

    Write-Host ""
    Write-Host "Building $($Item.Name)..."

    Invoke-Checked "docker" @(
        "build", "--pull", "-t", $Image, $Item.Context
    )

    Write-Host "Pushing $($Item.Name)..."

    Invoke-Checked "docker" @(
        "push", $Image
    )
}

Write-Host ""
Write-Host "All images built and pushed successfully."

# 11. Deploy only when explicitly requested
if ($Deploy) {
    Write-Host ""
    Write-Host "Deploying Cloud Run service..."

    Invoke-Checked "gcloud" @(
        "run", "services", "replace",
        $OutputFile,
        "--region", $Region,
        "--project", $ProjectId
    )

    Invoke-Checked "gcloud" @(
        "run", "services", "add-iam-policy-binding",
        "pms-api",
        "--region", $Region,
        "--project", $ProjectId,
        "--member=allUsers",
        "--role=roles/run.invoker"
    )

    Write-Host ""
    Write-Host "Cloud Run deployment commands completed."

    Invoke-Checked "gcloud" @(
        "run", "services", "describe",
        "pms-api",
        "--region", $Region,
        "--project", $ProjectId,
        "--format", "value(status.url)"
    )
}
else {
    Write-Host ""
    Write-Host "Images pushed. Cloud Run deployment was not requested."
}
