param([ValidateSet('dev','review')][string]$Profile='dev')
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..\backend")
function Read-Secret([string]$Prompt) {
    $secure = Read-Host $Prompt -AsSecureString
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}
$env:SPRING_PROFILES_ACTIVE = $Profile
if ($Profile -eq 'review') {
    $env:DB_URL = "jdbc:mysql://localhost:3306/medchain_review"
    $env:DB_USER = "medchain_review_app"
} else {
    $env:DB_URL = "jdbc:mysql://localhost:3306/medchain"
    $env:DB_USER = "medchain_app"
}
try {
    $env:DB_PASSWORD = Read-Secret "MySQL password for $env:DB_USER"
    $env:MEDCHAIN_ADMIN_NAME = Read-Host "Administrator display name (first startup only)"
    $env:MEDCHAIN_ADMIN_EMAIL = Read-Host "Administrator email"
    $env:MEDCHAIN_ADMIN_PASSWORD = Read-Secret "Administrator password (12+ characters; first startup only)"
    if ($Profile -eq 'review') {
        $env:MEDCHAIN_REVIEWER_NAME = Read-Host "Reviewer name"
        $env:MEDCHAIN_REVIEWER_EMAIL = Read-Host "Reviewer email"
        $env:MEDCHAIN_REVIEWER_PASSWORD = Read-Secret "Reviewer password (12+ characters; first startup only)"
    }
    mvn spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw "Backend exited with code $LASTEXITCODE" }
} finally {
    Remove-Item Env:DB_PASSWORD,Env:MEDCHAIN_ADMIN_PASSWORD,Env:MEDCHAIN_REVIEWER_PASSWORD,Env:MEDCHAIN_REVIEWER_NAME,Env:MEDCHAIN_REVIEWER_EMAIL,Env:SPRING_PROFILES_ACTIVE -ErrorAction SilentlyContinue
}
