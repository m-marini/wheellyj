# Load configuration variables into the current script scope (dot-sourcing)
. "$PSScriptRoot\setConfig.ps1"

# Run MatrixMonitor forwarding all script arguments
& "$PSScriptRoot\runnit.ps1" org.mmarini.wheelly.apps.MatrixMonitor @args
