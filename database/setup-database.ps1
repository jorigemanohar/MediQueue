<#
.SYNOPSIS
    Creates the MediQueue PostgreSQL role and database (idempotent) for local development.

.DESCRIPTION
    Uses psql.exe (from PATH or the default PostgreSQL 16 install folder) to:
      1. Create or update the application role (default: mediqueue).
      2. Create the database (default: mediqueue_db) owned by that role if missing.
      3. Make the role own the public schema so JPA/Flyway-style DDL works.
      4. Apply database/schema.sql as the application role, if the file contains statements.

    Passwords are read interactively as secure strings and are never written to disk.
    For automation, set MEDIQUEUE_APP_PASSWORD and MEDIQUEUE_POSTGRES_PASSWORD in the
    environment instead of typing them at the prompts.

.EXAMPLE
    PS> .\database\setup-database.ps1
    PS> .\database\setup-database.ps1 -PostgresUser postgres -DatabaseName mediqueue_db -AppUser mediqueue
#>
[CmdletBinding()]
param(
    [string]$PostgresUser = 'postgres',
    [string]$PostgresHost = '127.0.0.1',
    [int]$PostgresPort = 5432,
    [string]$DatabaseName = 'mediqueue_db',
    [string]$AppUser = 'mediqueue',
    [string]$AppPassword,
    [switch]$ApplySchema
)

$ErrorActionPreference = 'Stop'

function Find-Psql {
    $cmd = Get-Command psql.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    $roots = @('C:\Program Files\PostgreSQL') | Where-Object { Test-Path $_ }
    foreach ($root in $roots) {
        $candidates = Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
            Sort-Object { [int]($_.Name -replace '\D', '') } -Descending
        foreach ($dir in $candidates) {
            $exe = Join-Path $dir.FullName 'bin\psql.exe'
            if (Test-Path $exe) { return $exe }
        }
    }
    throw 'psql.exe was not found. Install PostgreSQL 16 or add its bin folder to PATH.'
}

function Read-PlainSecret([string]$Prompt) {
    $secure = Read-Host $Prompt -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
}

function Invoke-Psql([string]$User, [string]$Password, [string]$Database, [string[]]$ExtraArgs) {
    $previous = $env:PGPASSWORD
    try {
        $env:PGPASSWORD = $Password
        & $script:PsqlExe -U $User -h $PostgresHost -p $PostgresPort -d $Database -v ON_ERROR_STOP=1 @ExtraArgs
        if ($LASTEXITCODE -ne 0) {
            throw "psql exited with code $LASTEXITCODE."
        }
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue }
        else { $env:PGPASSWORD = $previous }
    }
}

if ($AppUser -notmatch '^[a-z_][a-z0-9_]*$') { throw "AppUser '$AppUser' must be a lowercase SQL identifier." }
if ($DatabaseName -notmatch '^[a-z_][a-z0-9_]*$') { throw "DatabaseName '$DatabaseName' must be a lowercase SQL identifier." }

$script:PsqlExe = Find-Psql
Write-Host "Using psql: $script:PsqlExe"

if (-not $AppPassword) { $AppPassword = $env:MEDIQUEUE_APP_PASSWORD }
if (-not $AppPassword) {
    $AppPassword = Read-PlainSecret "Choose a password for the MediQueue application role '$AppUser'"
}
if (-not $AppPassword -or $AppPassword.Length -lt 8) {
    throw 'The application role password must be at least 8 characters long.'
}
$AppPasswordSql = $AppPassword.Replace("'", "''")

$superPassword = $env:MEDIQUEUE_POSTGRES_PASSWORD
if (-not $superPassword) {
    $superPassword = Read-PlainSecret "Enter the PostgreSQL superuser password for '$PostgresUser'"
}

Write-Host "1/4 Ensuring role '$AppUser' exists..."
$roleExists = (Invoke-Psql $PostgresUser $superPassword 'postgres' @('-tAc', "SELECT 1 FROM pg_roles WHERE rolname = '$AppUser';")) -join "`n"
$roleExists = $roleExists.Trim()
if ($roleExists -eq '1') {
    Invoke-Psql $PostgresUser $superPassword 'postgres' @('-c', "ALTER ROLE `"$AppUser`" WITH LOGIN PASSWORD '$AppPasswordSql';") | Out-Host
    Write-Host "    Role '$AppUser' already existed - password updated."
}
else {
    Invoke-Psql $PostgresUser $superPassword 'postgres' @('-c', "CREATE ROLE `"$AppUser`" WITH LOGIN PASSWORD '$AppPasswordSql';") | Out-Host
    Write-Host "    Role '$AppUser' created."
}

Write-Host "2/4 Ensuring database '$DatabaseName' exists..."
$dbExists = (Invoke-Psql $PostgresUser $superPassword 'postgres' @('-tAc', "SELECT 1 FROM pg_database WHERE datname = '$DatabaseName';")) -join "`n"
$dbExists = $dbExists.Trim()
if ($dbExists -eq '1') {
    Invoke-Psql $PostgresUser $superPassword 'postgres' @('-c', "ALTER DATABASE `"$DatabaseName`" OWNER TO `"$AppUser`";") | Out-Host
    Write-Host "    Database '$DatabaseName' already existed - owner ensured."
}
else {
    Invoke-Psql $PostgresUser $superPassword 'postgres' @('-c', "CREATE DATABASE `"$DatabaseName`" WITH OWNER `"$AppUser`" ENCODING 'UTF8';") | Out-Host
    Write-Host "    Database '$DatabaseName' created."
}

Write-Host '3/4 Granting schema ownership to the application role...'
Invoke-Psql $PostgresUser $superPassword $DatabaseName @('-c', "ALTER SCHEMA public OWNER TO `"$AppUser`"; GRANT ALL ON SCHEMA public TO `"$AppUser`";") | Out-Host

$schemaPath = Join-Path $PSScriptRoot 'schema.sql'
if ($ApplySchema -and (Test-Path $schemaPath)) {
    $hasStatements = (Get-Content $schemaPath | Where-Object { $_ -match '\S' -and $_ -notmatch '^\s*--' }).Count -gt 0
    if ($hasStatements) {
        Write-Host "4/4 Applying schema.sql as '$AppUser'..."
        Invoke-Psql $AppUser $AppPassword $DatabaseName @('-f', $schemaPath) | Out-Host
    }
    else {
        Write-Host '4/4 schema.sql has no statements yet - skipped.'
    }
}
else {
    Write-Host "4/4 schema.sql not applied (pass -ApplySchema once schema.sql is populated)."
}

Write-Host ''
Write-Host 'Database setup complete. Verify with:' -ForegroundColor Green
Write-Host "  `$env:PGPASSWORD='<app password>'; & '$script:PsqlExe' -U $AppUser -h $PostgresHost -p $PostgresPort -d $DatabaseName -c '\dt'"
