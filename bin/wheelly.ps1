# Load configuration variables into the current script scope (dot-sourcing)
. "$PSScriptRoot\setConfig.ps1"

# Remove the temporary and KPIs directories recursively if they exist
if (Test-Path -Path $env:TEMP) {
    Remove-Item -Path $env:TEMP -Recurse -Force
}

if (Test-Path -Path $env:KPIS) {
    Remove-Item -Path $env:KPIS -Recurse -Force
}

# Run the application
& "$PSScriptRoot\runnit.ps1" org.mmarini.wheelly.apps.Wheelly -k $env:KPIS -w -i $env:INFERENCE @args
