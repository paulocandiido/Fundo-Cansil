param(
    [string]$Relatorio = (Join-Path $PSScriptRoot '../target/site/jacoco/jacoco.xml'),
    [switch]$Lacunas
)

$ErrorActionPreference = 'Stop'
$taskSettings = [System.Xml.XmlReaderSettings]::new()
$taskSettings.DtdProcessing = [System.Xml.DtdProcessing]::Ignore
$taskSettings.XmlResolver = $null
$taskReader = [System.Xml.XmlReader]::Create([IO.Path]::GetFullPath($Relatorio), $taskSettings)
try {
    $taskDocument = [System.Xml.XmlDocument]::new()
    $taskDocument.Load($taskReader)
} finally { $taskReader.Dispose() }

foreach ($taskCounter in $taskDocument.SelectNodes('/report/counter')) {
    $taskCovered = [int]$taskCounter.covered
    $taskTotal = $taskCovered + [int]$taskCounter.missed
    [pscustomobject]@{
        Metrica = $taskCounter.type
        Coberto = $taskCovered
        Total = $taskTotal
        Percentual = if ($taskTotal) { [math]::Round(100 * $taskCovered / $taskTotal, 2) } else { 100 }
    }
}

if ($Lacunas) {
    $taskDocument.SelectNodes('/report/package/class') | ForEach-Object {
        $taskBranch = $_.SelectSingleNode('counter[@type="BRANCH"]')
        $taskLine = $_.SelectSingleNode('counter[@type="LINE"]')
        [pscustomobject]@{
            Classe = $_.name
            RamosAusentes = [int]$taskBranch.missed
            LinhasAusentes = [int]$taskLine.missed
        }
    } | Where-Object { $_.RamosAusentes -gt 0 -or $_.LinhasAusentes -gt 0 } |
        Sort-Object RamosAusentes, LinhasAusentes -Descending | Format-Table -AutoSize
}
