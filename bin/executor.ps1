# Load configuration variables into the current script scope (dot-sourcing)
. "$PSScriptRoot\setConfig.ps1"

# Remove the temporary directory recursively if it exists
if (Test-Path -Path $env:TEMP) {
    Remove-Item -Path $env:TEMP -Recurse -Force
}

# Run the application forwarding all script arguments
& "$PSScriptRoot\runnit.ps1" org.mmarini.wheelly.apps.RobotExecutor -w @args
