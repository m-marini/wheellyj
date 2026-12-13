# Load configuration variables into the current script scope (dot-sourcing)
. "$PSScriptRoot\setConfig.ps1"

# Resolve project root directory (parent of bin) so relative paths work reliably
$projectRoot = Split-Path -Path $PSScriptRoot -Parent
$runningFile = Join-Path -Path $projectRoot -ChildPath ".running"
$octaveDir = Join-Path -Path $projectRoot -ChildPath "octave"

# Convert inference into training data if the temporary directory does not exist
if (-not (Test-Path -Path $env:TEMP -PathType Container)) {
    & "$PSScriptRoot\runnit.ps1" org.mmarini.wheelly.apps.CreateDatasets -t $env:TEMP $env:INFERENCE
}

# Create the .running sentinel file (delete it manually to stop the loop gracefully)
New-Item -Path $runningFile -ItemType File -Force | Out-Null

while (Test-Path -Path $runningFile) {
    # Run batch training
    if (-not [string]::IsNullOrWhiteSpace($env:KPIS) -and (Test-Path -Path $env:KPIS)) {
        Remove-Item -Path $env:KPIS -Recurse -Force
    }
    & "$PSScriptRoot\runnit.ps1" org.mmarini.wheelly.apps.BatchTraining -u -k $env:KPIS $env:TEMP

    # Create report data
    $rewardsFile = Join-Path -Path $env:TEMP -ChildPath "rewards.bin"
    & "$PSScriptRoot\report.ps1" -p -r $rewardsFile $env:KPIS $env:CSVS

    # Create report document
    Push-Location -Path $octaveDir
    try {
        & "C:\Program Files\GNU Octave\Octave-7.2.0\octave-launch" --no-gui dlReport.m
    }
    finally {
        Pop-Location
    }
}
