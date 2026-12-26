param(
    [Parameter(Mandatory)] [string] $Repository,
    [Parameter(Mandatory)] [string] $Group,
    [Parameter(Mandatory)] [string] $Version
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Test-LicenseEntry([string] $Archive, [string] $EntryName, [string] $ExpectedLicense) {
    $zip = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Archive).Path)
    try {
        $entry = $zip.GetEntry($EntryName)
        if ($null -eq $entry) { throw "$Archive is missing $EntryName" }
        $reader = [System.IO.StreamReader]::new($entry.Open())
        try {
            $actualLicense = $reader.ReadToEnd().Replace("`r`n", "`n")
            if ($actualLicense -cne $ExpectedLicense) { throw "$Archive has an unexpected license" }
        } finally { $reader.Dispose() }
    } finally { $zip.Dispose() }
}

$license = (Get-Content -LiteralPath (Join-Path $PSScriptRoot '../LICENSE') -Raw).Replace("`r`n", "`n")
$groupPath = Join-Path $Repository ($Group.Replace('.', '/'))
foreach ($module in 'core-model', 'txt', 'fb2', 'compose') {
    $directory = Join-Path $groupPath "$module/$Version"
    $prefix = Join-Path $directory "$module-$Version"
    $jarLicense = "META-INF/composereader/$module/LICENSE"
    Test-LicenseEntry "$prefix-sources.jar" $jarLicense $license
    if ($module -eq 'compose') {
        Test-LicenseEntry "$prefix.aar" 'assets/composereader/LICENSE' $license
    } else {
        Test-LicenseEntry "$prefix.jar" $jarLicense $license
    }

    [xml] $pom = Get-Content -LiteralPath "$prefix.pom" -Raw
    if ($module -ne 'core-model') {
        $dependency = $pom.project.dependencies.dependency | Where-Object {
            $_.groupId -ceq $Group -and $_.artifactId -ceq 'core-model' -and $_.version -ceq $Version
        }
        if (-not $dependency) { throw "$module does not use core-model from the same publication" }
    }

    if ($module -eq 'compose') {
        $metadata = Get-Content -LiteralPath "$prefix.module" -Raw | ConvertFrom-Json
        $compileVariant = $metadata.variants | Where-Object { $_.attributes.'org.gradle.usage' -eq 'java-api' }
        $bom = $compileVariant.dependencies | Where-Object {
            $_.group -ceq 'androidx.compose' -and $_.module -ceq 'compose-bom'
        }
        if (-not $bom) { throw 'The Compose compile variant does not export the Compose BOM' }
    }
    Write-Output "Verified ${Group}:${module}:${Version}"
}
