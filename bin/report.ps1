# Load configuration variables into the current script scope (dot-sourcing)
. "$PSScriptRoot\setConfig.ps1"

# Run Report forwarding all script arguments
& "$PSScriptRoot\runnit.ps1" org.mmarini.wheelly.apps.Report @args

