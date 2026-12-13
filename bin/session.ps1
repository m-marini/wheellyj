# Load configuration variables into the current script scope (dot-sourcing)
. "$PSScriptRoot\setConfig.ps1"

# Resolve the project root directory (parent of bin) so relative paths work reliably
$projectRoot = Split-Path -Path $PSScriptRoot -Parent
$runningFile = Join-Path -Path $projectRoot -ChildPath ".running"
$octaveDir = Join-Path -Path $projectRoot -ChildPath "octave"

# Create the .running sentinel file (delete it manually to stop the loop gracefully)
New-Item -Path $runningFile -ItemType File -Force | Out-Null

while (Test-Path -Path $runningFile) {
    # Remove previous output directories recursively if they exist
    Write-Host "Cleaning data ..." -ForegroundColor Green
    foreach ($dir in @($env:KPIS, $env:CSVS, $env:REPORT)) {
        if (-not [string]::IsNullOrWhiteSpace($dir) -and (Test-Path -Path $dir)) {
            Remove-Item -Path $dir -Recurse -Force
        }
    }

    # Run session
    Write-Host "Running wheelly ..." -ForegroundColor Green
    & "$PSScriptRoot\runnit.ps1" org.mmarini.wheelly.apps.Wheelly -k $env:KPIS -w -s -t 21600 -i $env:INFERENCE
    # & "$PSScriptRoot\runnit.ps1" org.mmarini.wheelly.apps.Wheelly -k $env:KPIS -w -s -t 86400 -i $env:INFERENCE

    # Create report data
    Write-Host "Creating report data ..." -ForegroundColor Green
    & "$PSScriptRoot\report.ps1" -p $env:KPIS $env:CSVS

    # Create report document
    Write-Host "Creating report document ..." -ForegroundColor Green
    Push-Location -Path $octaveDir
    try {
        & "C:\Program Files\GNU Octave\Octave-7.2.0\octave-launch" --no-gui dlReport.m
    }
    finally {
        Pop-Location
    }
}
